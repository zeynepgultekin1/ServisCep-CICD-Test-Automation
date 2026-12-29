package com.serviscep.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ServisTalebiOlusturRequest(
        @NotNull Long cihazId,
        @NotBlank @Size(max = 2000) String arizaAciklamasi
) {
}
