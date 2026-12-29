package com.serviscep.service;

import com.serviscep.dto.request.OnarimIslemiOlusturRequest;
import com.serviscep.dto.request.ServisDurumuGuncelleRequest;
import com.serviscep.dto.response.OnarimIslemiResponse;
import com.serviscep.dto.response.PersonelAtamaResponse;
import com.serviscep.dto.response.ServisTalebiResponse;
import com.serviscep.entity.Kullanici;
import com.serviscep.entity.OnarimIslemi;
import com.serviscep.entity.PersonelAtamasi;
import com.serviscep.entity.ServisDurumGecmisi;
import com.serviscep.entity.ServisTalebi;
import com.serviscep.entity.enums.RolAdi;
import com.serviscep.entity.enums.ServisDurumu;
import com.serviscep.exception.BusinessRuleException;
import com.serviscep.exception.ResourceNotFoundException;
import com.serviscep.mapper.ServisTalebiMapper;
import com.serviscep.repository.KullaniciRepository;
import com.serviscep.repository.OnarimIslemiRepository;
import com.serviscep.repository.PersonelAtamasiRepository;
import com.serviscep.repository.ServisDurumGecmisiRepository;
import com.serviscep.repository.ServisTalebiRepository;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ServisYonetimService {

    private final ServisTalebiRepository servisTalebiRepository;
    private final KullaniciRepository kullaniciRepository;
    private final PersonelAtamasiRepository personelAtamasiRepository;
    private final OnarimIslemiRepository onarimIslemiRepository;
    private final ServisDurumGecmisiRepository durumGecmisiRepository;
    private final ServisTalebiMapper servisTalebiMapper;

    public ServisYonetimService(
            ServisTalebiRepository servisTalebiRepository,
            KullaniciRepository kullaniciRepository,
            PersonelAtamasiRepository personelAtamasiRepository,
            OnarimIslemiRepository onarimIslemiRepository,
            ServisDurumGecmisiRepository durumGecmisiRepository,
            ServisTalebiMapper servisTalebiMapper) {
        this.servisTalebiRepository = servisTalebiRepository;
        this.kullaniciRepository = kullaniciRepository;
        this.personelAtamasiRepository = personelAtamasiRepository;
        this.onarimIslemiRepository = onarimIslemiRepository;
        this.durumGecmisiRepository = durumGecmisiRepository;
        this.servisTalebiMapper = servisTalebiMapper;
    }

    @Transactional(readOnly = true)
    public List<ServisTalebiResponse> tumTalepleriGetir() {
        return servisTalebiRepository.findAll().stream()
                .map(servisTalebiMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ServisTalebiResponse> personeleAtananTalepleriGetir(Long teknikPersonelId) {
        aktifRoldekiKullaniciyiGetir(teknikPersonelId, RolAdi.TEKNIK_PERSONEL);
        return servisTalebiRepository.findAllAssignedToTechnician(teknikPersonelId).stream()
                .map(servisTalebiMapper::toResponse)
                .toList();
    }

    public PersonelAtamaResponse personeleAta(Long yoneticiId, Long talepId, Long teknikPersonelId) {
        ServisTalebi talep = kilitliTalebiGetir(talepId);
        Kullanici yonetici = aktifRoldekiKullaniciyiGetir(yoneticiId, RolAdi.YONETICI);
        Kullanici teknikPersonel = aktifRoldekiKullaniciyiGetir(teknikPersonelId, RolAdi.TEKNIK_PERSONEL);

        if (talep.getDurum() == ServisDurumu.TAMAMLANDI || talep.getDurum() == ServisDurumu.IPTAL) {
            throw new BusinessRuleException("Tamamlanmış veya iptal edilmiş talep personele atanamaz.");
        }

        PersonelAtamasi aktifAtama = personelAtamasiRepository
                .findByServisTalebiIdAndAktifTrue(talepId)
                .orElse(null);
        if (aktifAtama != null && aktifAtama.getTeknikPersonel().getId().equals(teknikPersonelId)) {
            return toResponse(aktifAtama);
        }
        if (aktifAtama != null) {
            aktifAtama.setAktif(false);
            personelAtamasiRepository.save(aktifAtama);
        }

        PersonelAtamasi yeniAtama = personelAtamasiRepository.save(
                new PersonelAtamasi(talep, teknikPersonel, yonetici));
        return toResponse(yeniAtama);
    }

    @Transactional(readOnly = true)
    public ServisTalebiResponse atanmisTalebiGetir(Long teknikPersonelId, Long talepId) {
        aktifRoldekiKullaniciyiGetir(teknikPersonelId, RolAdi.TEKNIK_PERSONEL);
        ServisTalebi talep = servisTalebiRepository
                .findAssignedToTechnician(talepId, teknikPersonelId)
                .orElseThrow(() -> new ResourceNotFoundException("Personele atanmış servis talebi bulunamadı."));
        return servisTalebiMapper.toResponse(talep);
    }

    public OnarimIslemiResponse onarimIslemiKaydet(
            Long teknikPersonelId, Long talepId, OnarimIslemiOlusturRequest request) {
        Kullanici teknikPersonel = aktifRoldekiKullaniciyiGetir(teknikPersonelId, RolAdi.TEKNIK_PERSONEL);
        ServisTalebi talep = atanmisTalebiKilitliGetir(teknikPersonelId, talepId);
        if (talep.getDurum() != ServisDurumu.ONARIMDA) {
            throw new BusinessRuleException("Onarım bilgisi yalnızca ONARIMDA durumundaki talebe eklenebilir.");
        }

        OnarimIslemi islem = new OnarimIslemi(
                talep,
                teknikPersonel,
                request.arizaTespit().trim(),
                request.yapilanIslem().trim(),
                request.maliyet()
        );
        OnarimIslemi kaydedilenIslem = onarimIslemiRepository.save(islem);
        return toResponse(kaydedilenIslem);
    }

    public ServisTalebiResponse durumGuncelle(
            Long teknikPersonelId, Long talepId, ServisDurumuGuncelleRequest request) {
        Kullanici teknikPersonel = aktifRoldekiKullaniciyiGetir(teknikPersonelId, RolAdi.TEKNIK_PERSONEL);
        ServisTalebi talep = atanmisTalebiKilitliGetir(teknikPersonelId, talepId);
        ServisDurumu oncekiDurum = talep.getDurum();
        if (!gecerliGecisler(oncekiDurum).contains(request.yeniDurum())) {
            throw new BusinessRuleException(
                    "Geçersiz servis durumu geçişi: " + oncekiDurum + " -> " + request.yeniDurum());
        }

        talep.setDurum(request.yeniDurum());
        ServisTalebi kaydedilenTalep = servisTalebiRepository.save(talep);
        durumGecmisiRepository.save(new ServisDurumGecmisi(
                kaydedilenTalep,
                oncekiDurum,
                request.yeniDurum(),
                teknikPersonel,
                trimToNull(request.aciklama())
        ));
        return servisTalebiMapper.toResponse(kaydedilenTalep);
    }

    private ServisTalebi kilitliTalebiGetir(Long talepId) {
        return servisTalebiRepository.findByIdForUpdate(talepId)
                .orElseThrow(() -> new ResourceNotFoundException("Servis talebi bulunamadı."));
    }

    private ServisTalebi atanmisTalebiKilitliGetir(Long teknikPersonelId, Long talepId) {
        ServisTalebi talep = kilitliTalebiGetir(talepId);
        boolean atamaAktif = personelAtamasiRepository
                .findByServisTalebiIdAndAktifTrue(talepId)
                .filter(atama -> atama.getTeknikPersonel().getId().equals(teknikPersonelId))
                .isPresent();
        if (!atamaAktif) {
            throw new ResourceNotFoundException("Personele atanmış servis talebi bulunamadı.");
        }
        return talep;
    }

    private Kullanici aktifRoldekiKullaniciyiGetir(Long kullaniciId, RolAdi rolAdi) {
        Kullanici kullanici = kullaniciRepository.findByIdAndRolRolAdi(kullaniciId, rolAdi)
                .orElseThrow(() -> new ResourceNotFoundException("Yetkili kullanıcı bulunamadı."));
        if (!kullanici.isAktif()) {
            throw new BusinessRuleException("Pasif kullanıcı servis işlemi yapamaz.");
        }
        return kullanici;
    }

    private Set<ServisDurumu> gecerliGecisler(ServisDurumu mevcutDurum) {
        return switch (mevcutDurum) {
            case BEKLEMEDE -> Set.of(ServisDurumu.INCELEMEDE, ServisDurumu.IPTAL);
            case INCELEMEDE -> Set.of(ServisDurumu.ONARIMDA, ServisDurumu.IPTAL);
            case ONARIMDA -> Set.of(ServisDurumu.TAMAMLANDI);
            case TAMAMLANDI, IPTAL -> Set.of();
        };
    }

    private PersonelAtamaResponse toResponse(PersonelAtamasi atama) {
        return new PersonelAtamaResponse(
                atama.getId(),
                atama.getServisTalebi().getId(),
                atama.getTeknikPersonel().getId(),
                atama.getAtayanYonetici().getId(),
                atama.getAtamaTarihi(),
                atama.isAktif()
        );
    }

    private OnarimIslemiResponse toResponse(OnarimIslemi islem) {
        return new OnarimIslemiResponse(
                islem.getId(),
                islem.getServisTalebi().getId(),
                islem.getTeknikPersonel().getId(),
                islem.getArizaTespit(),
                islem.getYapilanIslem(),
                islem.getMaliyet(),
                islem.getIslemTarihi()
        );
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
