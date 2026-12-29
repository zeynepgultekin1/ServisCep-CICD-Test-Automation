package com.serviscep.dto.request;

import jakarta.validation.constraints.NotNull;

public record PersonelAtamaRequest(@NotNull Long teknikPersonelId) {
}
