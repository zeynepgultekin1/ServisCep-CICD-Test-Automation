package com.serviscep.ai;

import java.time.Instant;
import java.util.List;

public record AiTestRunReport(
        String testId,
        String testName,
        String status,
        int testsRun,
        int failures,
        int errors,
        int skipped,
        int processExitCode,
        List<String> failureDetails,
        AiAnalysisSource analysisSource,
        AiAnalysis aiAnalysis,
        String aiAnalysisError,
        Instant completedAt
) {
}
