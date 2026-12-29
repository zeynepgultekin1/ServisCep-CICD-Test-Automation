package com.serviscep.controller;

import com.serviscep.ai.AiBuildAnalysis;
import com.serviscep.ai.AiScenarioPlan;
import com.serviscep.ai.AiTestAgentService;
import com.serviscep.ai.AiTestRunReport;
import com.serviscep.dto.request.AiScenarioRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/yonetici/ai-test-agent")
public class AiTestAgentController {

    private final AiTestAgentService aiTestAgentService;

    public AiTestAgentController(AiTestAgentService aiTestAgentService) {
        this.aiTestAgentService = aiTestAgentService;
    }

    @GetMapping("/catalog")
    public java.util.List<AiTestAgentService.AllowedTestSummary> allowedTests() {
        return aiTestAgentService.allowedTests();
    }

    @PostMapping("/analyze-build-results")
    public AiBuildAnalysis analyzeBuildResults() {
        return aiTestAgentService.analyzeBuildResults();
    }

    @PostMapping("/scenarios")
    public AiScenarioPlan generateScenarios(@Valid @RequestBody AiScenarioRequest request) {
        return aiTestAgentService.generateScenarios(request.requirements());
    }

    @PostMapping("/run/{testId}")
    public AiTestRunReport runTest(@PathVariable String testId) {
        return aiTestAgentService.runAllowedTest(testId);
    }
}
