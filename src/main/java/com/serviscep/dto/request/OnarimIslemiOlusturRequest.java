package com.serviscep.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record OnarimIslemiOlusturRequest(
        @NotBlank @Size(max = 2000) String arizaTespit,
        @NotBlank @Size(max = 2000) String yapilanIslem,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal maliyet
) {
}
