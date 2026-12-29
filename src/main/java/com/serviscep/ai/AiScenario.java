package com.serviscep.ai;

public record AiScenario(
        String id,
        String name,
        String purpose,
        String testType,
        String expectedResult,
        String allowedTestId
) {
}
