package com.serviscep.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record KayitRequest(
        @NotBlank @Size(max = 100) String ad,
        @NotBlank @Size(max = 100) String soyad,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 72) String sifre,
        @Size(max = 30) String telefon
) {
}
