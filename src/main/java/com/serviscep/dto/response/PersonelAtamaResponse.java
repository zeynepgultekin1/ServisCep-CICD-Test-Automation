package com.serviscep.dto.response;

import java.time.LocalDateTime;

public record PersonelAtamaResponse(
        Long id,
        Long servisTalebiId,
        Long teknikPersonelId,
        Long atayanYoneticiId,
        LocalDateTime atamaTarihi,
        boolean aktif
) {
}
