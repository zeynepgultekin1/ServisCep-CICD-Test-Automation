package com.serviscep.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiScenarioRequest(
        @NotBlank @Size(max = 12000) String requirements
) {
}
