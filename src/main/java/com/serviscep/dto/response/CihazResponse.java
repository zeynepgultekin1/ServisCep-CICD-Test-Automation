package com.serviscep.dto.response;

import com.serviscep.entity.enums.CihazTuru;
import java.time.LocalDateTime;

public record CihazResponse(
        Long id,
        Long musteriId,
        CihazTuru cihazTuru,
        String marka,
        String model,
        String seriNumarasi,
        String aciklama,
        LocalDateTime kayitTarihi
) {
}
