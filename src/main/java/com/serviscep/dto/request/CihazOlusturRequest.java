package com.serviscep.dto.request;

import com.serviscep.entity.enums.CihazTuru;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CihazOlusturRequest(
        @NotNull CihazTuru cihazTuru,
        @NotBlank @Size(max = 100) String marka,
        @NotBlank @Size(max = 100) String model,
        @Size(max = 100) String seriNumarasi,
        @Size(max = 1000) String aciklama
) {
}
