package com.serviscep.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.serviscep.dto.request.ServisDurumuGuncelleRequest;
import com.serviscep.dto.request.ServisTalebiOlusturRequest;
import com.serviscep.entity.Cihaz;
import com.serviscep.entity.Kullanici;
import com.serviscep.entity.Rol;
import com.serviscep.entity.enums.CihazTuru;
import com.serviscep.entity.enums.RolAdi;
import com.serviscep.entity.enums.ServisDurumu;
import com.serviscep.repository.CihazRepository;
import com.serviscep.repository.KullaniciRepository;
import com.serviscep.repository.PersonelAtamasiRepository;
import com.serviscep.repository.RolRepository;
import com.serviscep.repository.ServisDurumGecmisiRepository;
import com.serviscep.repository.ServisTalebiRepository;
import com.serviscep.entity.PersonelAtamasi;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
@ActiveProfiles("test")
class ServisYonetimRollbackIntegrationTests {

    @Autowired
    private ServisYonetimService servisYonetimService;

    @Autowired
    private ServisTalebiService servisTalebiService;

    @Autowired
    private KullaniciRepository kullaniciRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private CihazRepository cihazRepository;

    @Autowired
    private ServisTalebiRepository servisTalebiRepository;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private PersonelAtamasiRepository personelAtamasiRepository;

    @MockitoSpyBean
    private PersonelAtamasiRepository personelAtamasiSpy;

    @MockitoSpyBean
    private ServisDurumGecmisiRepository durumGecmisiSpy;

    @BeforeEach
    void verifyPostgresDatabase() {
        PostgresTestDatabaseGuard.assertPostgres(dataSource);
    }

    @Test
    void yeniAtamaBasarisizOlursaEskiAktifAtamaRollbackIleKorunur() {
        Kullanici musteri = kullaniciOlustur("rollback-assignment-customer");
        Kullanici yonetici = kullaniciOlustur("rollback-assignment-manager", RolAdi.YONETICI);
        Kullanici oncekiPersonel = kullaniciOlustur("rollback-assignment-tech-1", RolAdi.TEKNIK_PERSONEL);
        Kullanici yeniPersonel = kullaniciOlustur("rollback-assignment-tech-2", RolAdi.TEKNIK_PERSONEL);
        Long talepId = talepOlustur(musteri);
        servisYonetimService.personeleAta(yonetici.getId(), talepId, oncekiPersonel.getId());

        doThrow(new DataIntegrityViolationException("Test amaçlı yeni atama hatası"))
                .when(personelAtamasiSpy)
                .save(argThat(atama -> atama != null && atama.getId() == null));

        assertThrows(
                DataIntegrityViolationException.class,
                () -> servisYonetimService.personeleAta(
                        yonetici.getId(), talepId, yeniPersonel.getId())
        );

        PersonelAtamasi aktifAtama = personelAtamasiRepository
                .findByServisTalebiIdAndAktifTrue(talepId).orElseThrow();
        assertEquals(oncekiPersonel.getId(), aktifAtama.getTeknikPersonel().getId());
        assertEquals(1, personelAtamasiRepository.findAll().stream()
                .filter(atama -> atama.getServisTalebi().getId().equals(talepId) && atama.isAktif())
                .count());
    }

    @Test
    void durumGecmisiYazilamazsaServisDurumuRollbackOlur() {
        Kullanici musteri = kullaniciOlustur("rollback-history-customer");
        Kullanici yonetici = kullaniciOlustur("rollback-history-manager", RolAdi.YONETICI);
        Kullanici personel = kullaniciOlustur("rollback-history-tech", RolAdi.TEKNIK_PERSONEL);
        Long talepId = talepOlustur(musteri);
        servisYonetimService.personeleAta(yonetici.getId(), talepId, personel.getId());
        servisYonetimService.durumGuncelle(
                personel.getId(),
                talepId,
                new ServisDurumuGuncelleRequest(ServisDurumu.INCELEMEDE, "İnceleme başlatıldı")
        );

        doThrow(new DataIntegrityViolationException("Test amaçlı geçmiş kaydı hatası"))
                .when(durumGecmisiSpy)
                .save(any());

        assertThrows(
                DataIntegrityViolationException.class,
                () -> servisYonetimService.durumGuncelle(
                        personel.getId(),
                        talepId,
                        new ServisDurumuGuncelleRequest(ServisDurumu.ONARIMDA, "Onarım başladı")
                )
        );

        assertEquals(
                ServisDurumu.INCELEMEDE,
                servisTalebiRepository.findById(talepId).orElseThrow().getDurum()
        );
    }

    private Long talepOlustur(Kullanici musteri) {
        Cihaz cihaz = cihazRepository.saveAndFlush(
                new Cihaz(musteri, CihazTuru.TELEFON, "Test marka", "Test model"));
        return servisTalebiService.olustur(
                musteri.getId(),
                new ServisTalebiOlusturRequest(cihaz.getId(), "Test arızası")
        ).id();
    }

    private Kullanici kullaniciOlustur(String emailPrefix) {
        return kullaniciOlustur(emailPrefix, RolAdi.MUSTERI);
    }

    private Kullanici kullaniciOlustur(String emailPrefix, RolAdi rolAdi) {
        Rol rol = rolRepository.findByRolAdi(rolAdi).orElseThrow();
        return kullaniciRepository.saveAndFlush(new Kullanici(
                "Test",
                "Kullanıcı",
                emailPrefix + "-" + UUID.randomUUID() + "@example.com",
                "test-password-hash",
                rol
        ));
    }
}
