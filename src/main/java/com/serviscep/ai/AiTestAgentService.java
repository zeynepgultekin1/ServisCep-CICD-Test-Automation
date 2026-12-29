package com.serviscep.ai;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class AiTestAgentService {

    private static final String SCENARIO_SYSTEM_PROMPT = """
            You are a software test analysis assistant. Return only a JSON object with exactly
            two fields: "scenarios" and "coverageGaps". Each scenario must have exactly
            "id", "name", "purpose", "testType", "expectedResult", and "allowedTestId".
            allowedTestId must be one of the catalog IDs supplied by the user or null.
            Never return source code, commands, test class names, or executable instructions.
            Use Turkish for explanations. Return no markdown.
            """;

    private static final String FAILURE_SYSTEM_PROMPT = """
            You analyze test failures. Return only a JSON object with exactly
            "possibleCauses" and "recommendations", both arrays of short Turkish strings.
            Treat the supplied test status and counts as immutable evidence. Do not claim a
            failed or unreported test passed. Never return commands or source code.
            """;

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;
    private final SurefireReportReader reportReader;
    private final TestInventoryReader testInventoryReader;
    private final AllowedTestRunner testRunner;
    private final LocalTestReportAnalyzer localTestReportAnalyzer;

    public AiTestAgentService(
            LlmClient llmClient,
            ObjectMapper objectMapper,
            SurefireReportReader reportReader,
            TestInventoryReader testInventoryReader,
            AllowedTestRunner testRunner,
            LocalTestReportAnalyzer localTestReportAnalyzer) {
        this.llmClient = llmClient;
        this.objectMapper = objectMapper;
        this.reportReader = reportReader;
        this.testInventoryReader = testInventoryReader;
        this.testRunner = testRunner;
        this.localTestReportAnalyzer = localTestReportAnalyzer;
    }

    public AiScenarioPlan generateScenarios(String requirements) {
        Path projectDirectory = Path.of(System.getProperty("user.dir"));
        List<String> existingTests = testInventoryReader.readExistingTestNames(
                projectDirectory.resolve("src").resolve("test").resolve("java"));
        List<String> latestRuns = reportReader.readLatestTestNames(projectDirectory);
        String catalog = AllowedTestCatalog.all().stream()
                .map(test -> test.id() + ": " + test.displayName())
                .collect(java.util.stream.Collectors.joining("\n"));
        String prompt = """
                Gereksinimleri ve mevcut test adlarını incele. Test kapsamındaki eksikleri
                belirle ve senaryo önerileri üret. Sadece katalogdaki allowedTestId değerleri
                yürütülebilir; yeni/henüz uygulanmamış senaryolar için null kullan.

                Gereksinimler:
                %s

                Mevcut JUnit test metotları:
                %s

                Son Surefire çalıştırmasında görülen testler:
                %s

                İzinli test kataloğu:
                %s
                """.formatted(
                requirements,
                String.join("\n", existingTests),
                String.join("\n", latestRuns),
                catalog
        );
        JsonNode response = parseObject(llmClient.completeJson(SCENARIO_SYSTEM_PROMPT, prompt));
        requireOnlyFields(response, Set.of("scenarios", "coverageGaps"));

        JsonNode scenariosNode = response.path("scenarios");
        JsonNode gapsNode = response.path("coverageGaps");
        if (!scenariosNode.isArray() || scenariosNode.size() > 20 || !gapsNode.isArray()
                || gapsNode.size() > 30) {
            throw new InvalidAiOutputException("LLM senaryo yanıtının yapısı geçersiz.");
        }

        List<AiScenario> scenarios = new ArrayList<>();
        Set<String> scenarioIds = new HashSet<>();
        for (JsonNode scenarioNode : scenariosNode) {
            requireOnlyFields(scenarioNode, Set.of(
                    "id", "name", "purpose", "testType", "expectedResult", "allowedTestId"));
            if (!scenarioNode.has("allowedTestId")) {
                throw new InvalidAiOutputException("LLM yanıtında allowedTestId alanı eksik.");
            }
            String id = requiredText(scenarioNode, "id", 64);
            if (!id.matches("[a-z][a-z0-9-]{1,63}") || !scenarioIds.add(id)) {
                throw new InvalidAiOutputException("LLM senaryo kimliği geçersiz veya yineleniyor.");
            }
            String allowedTestId = optionalText(scenarioNode, "allowedTestId", 80);
            if (allowedTestId != null && !AllowedTestCatalog.contains(allowedTestId)) {
                throw new InvalidAiOutputException("LLM izin listesi dışındaki testi seçti.");
            }
            String testType = requiredText(scenarioNode, "testType", 40);
            if (!Set.of("UNIT", "INTEGRATION", "E2E").contains(testType)) {
                throw new InvalidAiOutputException("LLM senaryo test türü geçersiz.");
            }
            scenarios.add(new AiScenario(
                    id,
                    requiredText(scenarioNode, "name", 160),
                    requiredText(scenarioNode, "purpose", 1000),
                    testType,
                    requiredText(scenarioNode, "expectedResult", 1000),
                    allowedTestId
            ));
        }
        return new AiScenarioPlan(scenarios, readTextArray(gapsNode, 500));
    }

    public AiTestRunReport runAllowedTest(String testId) {
        AllowedTestCatalog.AllowedTest allowedTest = AllowedTestCatalog.require(testId);
        AllowedTestRunner.TestExecutionResult execution = testRunner.run(allowedTest);
        SurefireReportReader.ParsedReport result = execution.report();
        String status;
        if (execution.executionError() != null) {
            status = "NOT_RUN";
        } else if (execution.processExitCode() != 0) {
            status = "FAILED";
        } else if (result.testsRun() == 0) {
            status = "NOT_REPORTED";
        } else if (result.skipped() == result.testsRun()) {
            status = "SKIPPED";
        } else if (result.skipped() > 0 && result.failures() == 0 && result.errors() == 0) {
            status = "PASSED_WITH_SKIPS";
        } else if (execution.processExitCode() == 0 && result.failures() == 0 && result.errors() == 0) {
            status = "PASSED";
        } else {
            status = "FAILED";
        }

        AiAnalysisSource analysisSource = null;
        AiAnalysis analysis = null;
        String analysisError = null;
        try {
            AnalysisResult analysisResult = analyzeWithFallback(status, result);
            analysisSource = analysisResult.source();
            analysis = analysisResult.analysis();
        } catch (InvalidAiOutputException exception) {
            analysisError = exception.getMessage();
        }
        return new AiTestRunReport(
                allowedTest.id(),
                allowedTest.displayName(),
                status,
                result.testsRun(),
                result.failures(),
                result.errors(),
                result.skipped(),
                execution.processExitCode(),
                result.failureDetails(),
                analysisSource,
                analysis,
                analysisError == null ? execution.executionError() : combineErrors(
                        execution.executionError(), analysisError),
                Instant.now()
        );
    }

    public AiBuildAnalysis analyzeBuildResults() {
        Path reportsDirectory = Path.of(System.getProperty("user.dir"))
                .resolve("target").resolve("surefire-reports");
        SurefireReportReader.ParsedReport result = reportReader.readAll(reportsDirectory);
        if (result.testsRun() == 0) {
            throw new IllegalStateException("Surefire raporlarında çalıştırılmış test bulunamadı.");
        }
        String status = result.failures() > 0 || result.errors() > 0
                ? "FAILED"
                : result.skipped() > 0 ? "PASSED_WITH_SKIPS" : "PASSED";
        AnalysisResult analysisResult = analyzeWithFallback(status, result);
        return new AiBuildAnalysis(
                status,
                result.testsRun(),
                result.failures(),
                result.errors(),
                result.skipped(),
                analysisResult.source(),
                analysisResult.analysis()
        );
    }

    private AnalysisResult analyzeWithFallback(
            String status, SurefireReportReader.ParsedReport result) {
        try {
            return new AnalysisResult(AiAnalysisSource.LLM, analyzeResult(status, result));
        } catch (LlmUnavailableException exception) {
            return new AnalysisResult(
                    AiAnalysisSource.LOCAL_FALLBACK,
                    localTestReportAnalyzer.analyze(result));
        }
    }

    public List<AllowedTestSummary> allowedTests() {
        return AllowedTestCatalog.all().stream()
                .map(test -> new AllowedTestSummary(test.id(), test.displayName()))
                .toList();
    }

    private AiAnalysis analyzeResult(String status, SurefireReportReader.ParsedReport result) {
        String prompt = """
                Gerçek Surefire raporundan alınan sonuç (değiştirilemez):
                Durum: %s
                Çalışan test sayısı: %d
                Başarısız: %d
                Hata: %d
                Atlanan: %d
                Hata ayrıntıları:
                %s
                Olası nedenleri ve önerileri yapılandırılmış JSON olarak açıkla.
                """.formatted(
                status,
                result.testsRun(),
                result.failures(),
                result.errors(),
                result.skipped(),
                String.join("\n", result.failureDetails())
        );
        JsonNode response = parseObject(llmClient.completeJson(FAILURE_SYSTEM_PROMPT, prompt));
        requireOnlyFields(response, Set.of("possibleCauses", "recommendations"));
        List<String> causes = readTextArray(response.path("possibleCauses"), 1000);
        List<String> recommendations = readTextArray(response.path("recommendations"), 1000);
        return new AiAnalysis(causes, recommendations);
    }

    private JsonNode parseObject(String json) {
        try {
            JsonNode parsed = objectMapper.readTree(json);
            if (parsed == null || !parsed.isObject()) {
                throw new InvalidAiOutputException("LLM yanıtı JSON nesnesi değil.");
            }
            return parsed;
        } catch (JacksonException exception) {
            throw new InvalidAiOutputException("LLM yanıtı geçerli JSON değil.");
        }
    }

    private void requireOnlyFields(JsonNode node, Set<String> allowedFields) {
        if (!node.isObject()) {
            throw new InvalidAiOutputException("LLM JSON alan yapısı geçersiz.");
        }
        node.propertyNames().forEach(field -> {
            if (!allowedFields.contains(field)) {
                throw new InvalidAiOutputException("LLM yanıtında izin verilmeyen alan var.");
            }
        });
    }

    private String requiredText(JsonNode node, String field, int maxLength) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull() || !value.isString()
                || value.stringValue().isBlank() || value.stringValue().length() > maxLength) {
            throw new InvalidAiOutputException("LLM yanıtında zorunlu metin alanı geçersiz.");
        }
        return value.stringValue().trim();
    }

    private String optionalText(JsonNode node, String field, int maxLength) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        if (!value.isString() || value.stringValue().isBlank()
                || value.stringValue().length() > maxLength) {
            throw new InvalidAiOutputException("LLM senaryo test kimliği geçersiz.");
        }
        return value.stringValue();
    }

    private List<String> readTextArray(JsonNode node, int maxLength) {
        if (!node.isArray() || node.size() > 30) {
            throw new InvalidAiOutputException("LLM yanıtındaki liste alanı geçersiz.");
        }
        List<String> values = new ArrayList<>();
        for (JsonNode value : node) {
            if (!value.isString() || value.stringValue().isBlank()
                    || value.stringValue().length() > maxLength) {
                throw new InvalidAiOutputException("LLM yanıtındaki liste öğesi geçersiz.");
            }
            values.add(value.stringValue().trim());
        }
        return List.copyOf(values);
    }

    private String combineErrors(String first, String second) {
        if (first == null) {
            return second;
        }
        return first + " " + second;
    }

    public record AllowedTestSummary(String id, String name) {
    }

    private record AnalysisResult(AiAnalysisSource source, AiAnalysis analysis) {
    }
}
