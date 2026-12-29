package com.serviscep.ai;

import java.util.List;

public record AiAnalysis(List<String> possibleCauses, List<String> recommendations) {
}
