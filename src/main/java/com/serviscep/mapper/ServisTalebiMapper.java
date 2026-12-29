package com.serviscep.mapper;

import com.serviscep.dto.response.ServisTalebiResponse;
import com.serviscep.entity.ServisTalebi;
import org.springframework.stereotype.Component;

@Component
public class ServisTalebiMapper {

    public ServisTalebiResponse toResponse(ServisTalebi servisTalebi) {
        return new ServisTalebiResponse(
                servisTalebi.getId(),
                servisTalebi.getTalepNo(),
                servisTalebi.getMusteri().getId(),
                servisTalebi.getCihaz().getId(),
                servisTalebi.getArizaAciklamasi(),
                servisTalebi.getDurum(),
                servisTalebi.getTalepTarihi(),
                servisTalebi.getSonGuncellemeTarihi()
        );
    }
}
