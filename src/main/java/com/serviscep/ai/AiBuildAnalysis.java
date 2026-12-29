package com.serviscep.ai;

public record AiBuildAnalysis(
        String status,
        int testsRun,
        int failures,
        int errors,
        int skipped,
        AiAnalysisSource analysisSource,
        AiAnalysis aiAnalysis
) {
}
