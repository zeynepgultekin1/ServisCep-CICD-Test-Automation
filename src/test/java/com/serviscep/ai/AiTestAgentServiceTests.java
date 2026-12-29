package com.serviscep.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.List;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AiTestAgentServiceTests {

    @Mock
    private LlmClient llmClient;

    @Mock
    private SurefireReportReader reportReader;

    @Mock
    private TestInventoryReader testInventoryReader;

    @Mock
    private AllowedTestRunner testRunner;

    private AiTestAgentService aiTestAgentService;

    @BeforeEach
    void setUp() {
        aiTestAgentService = new AiTestAgentService(
                llmClient,
                new ObjectMapper(),
                reportReader,
                testInventoryReader,
                testRunner,
                new LocalTestReportAnalyzer());
    }

    @Test
    void generateScenarios_returnsValidatedScenarioAndCoverageGaps() {
        when(reportReader.readLatestTestNames(org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of("com.serviscep.ExampleTest#validCase"));
        when(testInventoryReader.readExistingTestNames(org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of("com.serviscep.ExampleTest#validCase"));
        when(llmClient.completeJson(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()))
                .thenReturn("""
                        {
                          "scenarios":[{
                            "id":"customer-ownership",
                            "name":"Müşteri sahipliği",
                            "purpose":"Müşteri sadece kendi kaydını görmeli.",
                            "testType":"INTEGRATION",
                            "expectedResult":"Başka müşterinin kaydı 404 döner.",
                            "allowedTestId":"customer-request-ownership"
                          }],
                          "coverageGaps":["Pasif kullanıcı erişimi ayrıca test edilmeli."]
                        }
                        """);

        AiScenarioPlan plan = aiTestAgentService.generateScenarios("Sahiplik gereksinimi");

        assertEquals("customer-request-ownership", plan.scenarios().getFirst().allowedTestId());
        assertEquals(1, plan.coverageGaps().size());
    }

    @Test
    void generateScenarios_rejectsTestIdOutsideAllowList() {
        when(reportReader.readLatestTestNames(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        when(testInventoryReader.readExistingTestNames(org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of());
        when(llmClient.completeJson(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()))
                .thenReturn("""
                        {
                          "scenarios":[{
                            "id":"unsafe-test",
                            "name":"Unsafe",
                            "purpose":"Do not run arbitrary code.",
                            "testType":"UNIT",
                            "expectedResult":"Rejected",
                            "allowedTestId":"../../arbitrary"
                          }],
                          "coverageGaps":[]
                        }
                        """);

        assertThrows(InvalidAiOutputException.class,
                () -> aiTestAgentService.generateScenarios("Gereksinim"));
        verify(testRunner, org.mockito.Mockito.never())
                .run(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void runAllowedTest_usesLocalFallbackWhenLlmIsUnavailable() {
        SurefireReportReader.ParsedReport testResult = new SurefireReportReader.ParsedReport(
                1, 1, 0, 0, List.of("assertion failed"));
        when(testRunner.run(AllowedTestCatalog.require("technician-service-flow")))
                .thenReturn(new AllowedTestRunner.TestExecutionResult(1, testResult, null));
        when(llmClient.completeJson(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()))
                .thenThrow(new LlmUnavailableException("LLM yanıt vermedi."));

        AiTestRunReport report = aiTestAgentService.runAllowedTest("technician-service-flow");

        assertEquals("FAILED", report.status());
        assertEquals(1, report.failures());
        assertEquals(AiAnalysisSource.LOCAL_FALLBACK, report.analysisSource());
        assertEquals(2, report.aiAnalysis().possibleCauses().size());
        assertEquals(1, report.aiAnalysis().recommendations().size());
        assertNull(report.aiAnalysisError());
        assertEquals(List.of("assertion failed"), report.failureDetails());
    }

    @Test
    void runAllowedTest_doesNotAcceptLlmClaimThatFailurePassed() {
        SurefireReportReader.ParsedReport testResult = new SurefireReportReader.ParsedReport(
                1, 1, 0, 0, List.of("assertion failed"));
        when(testRunner.run(AllowedTestCatalog.require("technician-service-flow")))
                .thenReturn(new AllowedTestRunner.TestExecutionResult(1, testResult, null));
        when(llmClient.completeJson(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()))
                .thenReturn("""
                        {"status":"PASSED","possibleCauses":[],"recommendations":[]}
                        """);

        AiTestRunReport report = aiTestAgentService.runAllowedTest("technician-service-flow");

        assertEquals("FAILED", report.status());
        assertEquals(1, report.failures());
        assertEquals("LLM yanıtında izin verilmeyen alan var.", report.aiAnalysisError());
    }

    @Test
    void runAllowedTest_refusesUnknownTestIdBeforeStartingRunner() {
        assertThrows(InvalidAiOutputException.class,
                () -> aiTestAgentService.runAllowedTest("user-provided-command"));
        verify(testRunner, org.mockito.Mockito.never())
                .run(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void analyzeBuildResults_usesExistingReportsWithoutRunningTests() {
        when(reportReader.readAll(org.mockito.ArgumentMatchers.any(Path.class)))
                .thenReturn(new SurefireReportReader.ParsedReport(40, 0, 0, 0, List.of()));
        when(llmClient.completeJson(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()))
                .thenReturn("""
                        {"possibleCauses":[],"recommendations":["Tüm raporlar incelendi."]}
                        """);

        AiBuildAnalysis result = aiTestAgentService.analyzeBuildResults();

        assertEquals("PASSED", result.status());
        assertEquals(40, result.testsRun());
        assertEquals(AiAnalysisSource.LLM, result.analysisSource());
        verify(testRunner, org.mockito.Mockito.never())
                .run(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void analyzeBuildResults_usesLocalFallbackWhenLlmIsUnavailable() {
        when(reportReader.readAll(org.mockito.ArgumentMatchers.any(Path.class)))
                .thenReturn(new SurefireReportReader.ParsedReport(
                        8,
                        2,
                        1,
                        1,
                        List.of(
                                "java.lang.AssertionError: expected 2 but was 3",
                                "org.postgresql.SQLException: connection refused"
                        )));
        when(llmClient.completeJson(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()))
                .thenThrow(new LlmUnavailableException("LLM yanıt vermedi."));

        AiBuildAnalysis result = aiTestAgentService.analyzeBuildResults();

        assertEquals("FAILED", result.status());
        assertEquals(8, result.testsRun());
        assertEquals(2, result.failures());
        assertEquals(1, result.errors());
        assertEquals(1, result.skipped());
        assertEquals(AiAnalysisSource.LOCAL_FALLBACK, result.analysisSource());
        assertEquals(4, result.aiAnalysis().possibleCauses().size());
        assertEquals(4, result.aiAnalysis().recommendations().size());
        org.junit.jupiter.api.Assertions.assertTrue(result.aiAnalysis().recommendations().stream()
                .anyMatch(recommendation -> recommendation.contains("4 test başarıyla tamamlandı")));
        org.junit.jupiter.api.Assertions.assertTrue(result.aiAnalysis().possibleCauses().stream()
                .anyMatch(cause -> cause.contains("beklenen ve gerçekleşen değer")));
        org.junit.jupiter.api.Assertions.assertTrue(result.aiAnalysis().possibleCauses().stream()
                .anyMatch(cause -> cause.contains("veritabanı veya bağlantı")));
        verify(testRunner, org.mockito.Mockito.never())
                .run(org.mockito.ArgumentMatchers.any());
    }
}
