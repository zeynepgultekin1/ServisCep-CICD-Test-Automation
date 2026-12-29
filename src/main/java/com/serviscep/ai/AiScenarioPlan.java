package com.serviscep.ai;

import java.util.List;

public record AiScenarioPlan(List<AiScenario> scenarios, List<String> coverageGaps) {
}
