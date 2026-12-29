package com.serviscep.service;

import com.serviscep.dto.request.CihazOlusturRequest;
import com.serviscep.dto.response.CihazResponse;
import com.serviscep.entity.Cihaz;
import com.serviscep.entity.Kullanici;
import com.serviscep.entity.enums.RolAdi;
import com.serviscep.exception.BusinessRuleException;
import com.serviscep.exception.ResourceNotFoundException;
import com.serviscep.mapper.CihazMapper;
import com.serviscep.repository.CihazRepository;
import com.serviscep.repository.KullaniciRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CihazService {

    private final CihazRepository cihazRepository;
    private final KullaniciRepository kullaniciRepository;
    private final CihazMapper cihazMapper;

    public CihazService(
            CihazRepository cihazRepository,
            KullaniciRepository kullaniciRepository,
            CihazMapper cihazMapper) {
        this.cihazRepository = cihazRepository;
        this.kullaniciRepository = kullaniciRepository;
        this.cihazMapper = cihazMapper;
    }

    public CihazResponse olustur(Long musteriId, CihazOlusturRequest request) {
        Kullanici musteri = kullaniciRepository.findById(musteriId)
                .orElseThrow(() -> new ResourceNotFoundException("Müşteri bulunamadı."));
        if (!musteri.isAktif() || musteri.getRol().getRolAdi() != RolAdi.MUSTERI) {
            throw new BusinessRuleException("Cihaz yalnızca aktif bir müşteri adına kaydedilebilir.");
        }

        Cihaz cihaz = cihazMapper.toEntity(request, musteri);
        return cihazMapper.toResponse(cihazRepository.save(cihaz));
    }

    @Transactional(readOnly = true)
    public List<CihazResponse> musteriCihazlariniGetir(Long musteriId) {
        if (!kullaniciRepository.existsById(musteriId)) {
            throw new ResourceNotFoundException("Müşteri bulunamadı.");
        }
        return cihazRepository.findAllByKullaniciIdOrderByKayitTarihiDesc(musteriId).stream()
                .map(cihazMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CihazResponse getir(Long musteriId, Long cihazId) {
        Cihaz cihaz = cihazRepository.findByIdAndKullaniciId(cihazId, musteriId)
                .orElseThrow(() -> new ResourceNotFoundException("Müşteriye ait cihaz bulunamadı."));
        return cihazMapper.toResponse(cihaz);
    }
}
