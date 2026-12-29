package com.serviscep.ai;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

@Component
public class AllowedTestRunner {

    private final Environment environment;
    private final SurefireReportReader reportReader;
    private final boolean enabled;
    private final long timeoutSeconds;

    public AllowedTestRunner(
            Environment environment,
            SurefireReportReader reportReader,
            @Value("${app.ai.test-execution-enabled:false}") boolean enabled,
            @Value("${app.ai.test-timeout-seconds:180}") long timeoutSeconds) {
        this.environment = environment;
        this.reportReader = reportReader;
        this.enabled = enabled;
        this.timeoutSeconds = timeoutSeconds;
    }

    public synchronized TestExecutionResult run(AllowedTestCatalog.AllowedTest allowedTest) {
        if (!enabled || !environment.acceptsProfiles(Profiles.of("dev", "development", "test"))) {
            throw new TestExecutionDisabledException(
                    "AI test çalıştırma yalnızca açıkça etkinleştirilmiş dev/test profillerinde kullanılabilir.");
        }

        Path projectDirectory = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        Path reportPath = reportReader.reportPath(projectDirectory, allowedTest.className());
        Process process = null;
        CompletableFuture<String> output = null;
        try {
            Files.deleteIfExists(reportPath);
            ProcessBuilder processBuilder = processBuilder(allowedTest, projectDirectory);
            process = processBuilder.start();
            Process runningProcess = process;
            output = CompletableFuture.supplyAsync(
                    () -> captureOutput(runningProcess.getInputStream()));
            boolean completed = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!completed) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
                process.waitFor(Duration.ofSeconds(5).toMillis(), TimeUnit.MILLISECONDS);
                String log = awaitOutput(output);
                return new TestExecutionResult(
                        -1,
                        new SurefireReportReader.ParsedReport(0, 0, 0, 0,
                                java.util.List.of("Test çalıştırması zaman aşımına uğradı.", log)),
                        "Test çalıştırması zaman aşımına uğradı."
                );
            }
            SurefireReportReader.ParsedReport parsedReport = reportReader.read(
                    reportPath, allowedTest.selector());
            String log = awaitOutput(output);
            java.util.List<String> failureDetails = new java.util.ArrayList<>(parsedReport.failureDetails());
            if (process.exitValue() != 0 && !log.isBlank()) {
                failureDetails.add(log);
            }
            SurefireReportReader.ParsedReport report = new SurefireReportReader.ParsedReport(
                    parsedReport.testsRun(),
                    parsedReport.failures(),
                    parsedReport.errors(),
                    parsedReport.skipped(),
                    java.util.List.copyOf(failureDetails)
            );
            return new TestExecutionResult(process.exitValue(), report, null);
        } catch (IOException exception) {
            return new TestExecutionResult(
                    -1,
                    new SurefireReportReader.ParsedReport(0, 0, 0, 0, java.util.List.of()),
                    "İzinli test Maven Wrapper üzerinden başlatılamadı."
            );
        } catch (InterruptedException exception) {
            if (process != null) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
            Thread.currentThread().interrupt();
            return new TestExecutionResult(
                    -1,
                    new SurefireReportReader.ParsedReport(0, 0, 0, 0, java.util.List.of()),
                    "Test çalıştırması kesintiye uğradı."
            );
        }
    }

    private ProcessBuilder processBuilder(
            AllowedTestCatalog.AllowedTest allowedTest, Path projectDirectory) {
        String selector = "-Dtest=" + allowedTest.selector();
        ProcessBuilder builder;
        if (System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("win")) {
            builder = new ProcessBuilder("cmd.exe", "/d", "/c", "mvnw.cmd", selector, "test");
        } else {
            builder = new ProcessBuilder("./mvnw", selector, "test");
        }
        builder.directory(projectDirectory.toFile());
        builder.environment().put("AI_LLM_API_KEY", "");
        builder.environment().put("AI_TEST_EXECUTION_ENABLED", "false");
        builder.redirectErrorStream(true);
        return builder;
    }

    private String captureOutput(InputStream inputStream) {
        StringBuilder output = new StringBuilder();
        try (InputStreamReader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8)) {
            char[] buffer = new char[2048];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                output.append(buffer, 0, read);
                if (output.length() > 12_000) {
                    output.delete(0, output.length() - 12_000);
                }
            }
        } catch (IOException exception) {
            return "Maven test çıktısı okunamadı.";
        }
        return redact(output.toString());
    }

    private String redact(String value) {
        return value.replaceAll(
                        "(?i)(api[-_ ]?key|authorization|password|secret)(\\s*[:=]\\s*)[^\\s,;]+",
                        "$1$2[REDACTED]")
                .replaceAll("(?i)Bearer\\s+[^\\s]+", "Bearer [REDACTED]");
    }

    private String awaitOutput(CompletableFuture<String> output) {
        try {
            return output.get(5, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return "Maven test çıktısı alınırken işlem kesintiye uğradı.";
        } catch (ExecutionException | TimeoutException exception) {
            return "Maven test çıktısı tamamlanmadı.";
        }
    }

    public record TestExecutionResult(
            int processExitCode,
            SurefireReportReader.ParsedReport report,
            String executionError
    ) {
    }
}
