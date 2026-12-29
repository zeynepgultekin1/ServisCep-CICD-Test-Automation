package com.serviscep.service;

import com.serviscep.dto.request.ServisTalebiOlusturRequest;
import com.serviscep.dto.response.ServisTalebiResponse;
import com.serviscep.entity.Cihaz;
import com.serviscep.entity.Kullanici;
import com.serviscep.entity.ServisTalebi;
import com.serviscep.entity.ServisDurumGecmisi;
import com.serviscep.entity.enums.ServisDurumu;
import com.serviscep.entity.enums.RolAdi;
import com.serviscep.exception.BusinessRuleException;
import com.serviscep.exception.ResourceNotFoundException;
import com.serviscep.mapper.ServisTalebiMapper;
import com.serviscep.repository.CihazRepository;
import com.serviscep.repository.KullaniciRepository;
import com.serviscep.repository.ServisTalebiRepository;
import com.serviscep.repository.ServisDurumGecmisiRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ServisTalebiService {

    private final ServisTalebiRepository servisTalebiRepository;
    private final KullaniciRepository kullaniciRepository;
    private final CihazRepository cihazRepository;
    private final ServisTalebiMapper servisTalebiMapper;
    private final ServisDurumGecmisiRepository durumGecmisiRepository;

    public ServisTalebiService(
            ServisTalebiRepository servisTalebiRepository,
            KullaniciRepository kullaniciRepository,
            CihazRepository cihazRepository,
            ServisTalebiMapper servisTalebiMapper,
            ServisDurumGecmisiRepository durumGecmisiRepository) {
        this.servisTalebiRepository = servisTalebiRepository;
        this.kullaniciRepository = kullaniciRepository;
        this.cihazRepository = cihazRepository;
        this.servisTalebiMapper = servisTalebiMapper;
        this.durumGecmisiRepository = durumGecmisiRepository;
    }

    public ServisTalebiResponse olustur(Long musteriId, ServisTalebiOlusturRequest request) {
        Kullanici musteri = kullaniciRepository.findById(musteriId)
                .orElseThrow(() -> new ResourceNotFoundException("Müşteri bulunamadı."));
        if (!musteri.isAktif() || musteri.getRol().getRolAdi() != RolAdi.MUSTERI) {
            throw new BusinessRuleException("Servis talebi yalnızca aktif müşteri tarafından oluşturulabilir.");
        }

        Cihaz cihaz = cihazRepository.findByIdAndKullaniciId(request.cihazId(), musteri.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Müşteriye ait cihaz bulunamadı."));

        String talepNo = "SRV-" + UUID.randomUUID().toString().replace("-", "").toUpperCase();
        ServisTalebi servisTalebi = new ServisTalebi(
                talepNo,
                musteri,
                cihaz,
                request.arizaAciklamasi().trim()
        );
        ServisTalebi kaydedilenTalep = servisTalebiRepository.save(servisTalebi);
        durumGecmisiRepository.save(new ServisDurumGecmisi(
                kaydedilenTalep,
                null,
                ServisDurumu.BEKLEMEDE,
                musteri,
                "Servis talebi oluşturuldu."
        ));
        return servisTalebiMapper.toResponse(kaydedilenTalep);
    }

    @Transactional(readOnly = true)
    public List<ServisTalebiResponse> musteriTalepleriniGetir(Long musteriId) {
        if (!kullaniciRepository.existsById(musteriId)) {
            throw new ResourceNotFoundException("Müşteri bulunamadı.");
        }
        return servisTalebiRepository.findAllByMusteriIdOrderByTalepTarihiDesc(musteriId).stream()
                .map(servisTalebiMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ServisTalebiResponse getir(Long musteriId, Long talepId) {
        ServisTalebi servisTalebi = servisTalebiRepository.findByIdAndMusteriId(talepId, musteriId)
                .orElseThrow(() -> new ResourceNotFoundException("Müşteriye ait servis talebi bulunamadı."));
        return servisTalebiMapper.toResponse(servisTalebi);
    }
}
