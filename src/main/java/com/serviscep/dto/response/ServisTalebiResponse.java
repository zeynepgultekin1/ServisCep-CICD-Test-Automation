package com.serviscep.dto.response;

import com.serviscep.entity.enums.ServisDurumu;
import java.time.LocalDateTime;

public record ServisTalebiResponse(
        Long id,
        String talepNo,
        Long musteriId,
        Long cihazId,
        String arizaAciklamasi,
        ServisDurumu durum,
        LocalDateTime talepTarihi,
        LocalDateTime sonGuncellemeTarihi
) {
}
