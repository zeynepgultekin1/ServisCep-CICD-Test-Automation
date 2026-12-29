package com.serviscep.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OnarimIslemiResponse(
        Long id,
        Long servisTalebiId,
        Long teknikPersonelId,
        String arizaTespit,
        String yapilanIslem,
        BigDecimal maliyet,
        LocalDateTime islemTarihi
) {
}
