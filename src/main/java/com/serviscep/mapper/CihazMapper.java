package com.serviscep.mapper;

import com.serviscep.dto.request.CihazOlusturRequest;
import com.serviscep.dto.response.CihazResponse;
import com.serviscep.entity.Cihaz;
import com.serviscep.entity.Kullanici;
import org.springframework.stereotype.Component;

@Component
public class CihazMapper {

    public Cihaz toEntity(CihazOlusturRequest request, Kullanici musteri) {
        Cihaz cihaz = new Cihaz(musteri, request.cihazTuru(), request.marka().trim(), request.model().trim());
        cihaz.setSeriNumarasi(trimToNull(request.seriNumarasi()));
        cihaz.setAciklama(trimToNull(request.aciklama()));
        return cihaz;
    }

    public CihazResponse toResponse(Cihaz cihaz) {
        return new CihazResponse(
                cihaz.getId(),
                cihaz.getKullanici().getId(),
                cihaz.getCihazTuru(),
                cihaz.getMarka(),
                cihaz.getModel(),
                cihaz.getSeriNumarasi(),
                cihaz.getAciklama(),
                cihaz.getKayitTarihi()
        );
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
