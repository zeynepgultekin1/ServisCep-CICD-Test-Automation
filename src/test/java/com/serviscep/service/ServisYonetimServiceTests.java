package com.serviscep.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.serviscep.dto.request.ServisDurumuGuncelleRequest;
import com.serviscep.entity.Kullanici;
import com.serviscep.entity.PersonelAtamasi;
import com.serviscep.entity.ServisTalebi;
import com.serviscep.entity.enums.RolAdi;
import com.serviscep.entity.enums.ServisDurumu;
import com.serviscep.exception.BusinessRuleException;
import com.serviscep.mapper.ServisTalebiMapper;
import com.serviscep.repository.KullaniciRepository;
import com.serviscep.repository.OnarimIslemiRepository;
import com.serviscep.repository.PersonelAtamasiRepository;
import com.serviscep.repository.ServisDurumGecmisiRepository;
import com.serviscep.repository.ServisTalebiRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ServisYonetimServiceTests {

    @Mock
    private ServisTalebiRepository servisTalebiRepository;

    @Mock
    private KullaniciRepository kullaniciRepository;

    @Mock
    private PersonelAtamasiRepository personelAtamasiRepository;

    @Mock
    private OnarimIslemiRepository onarimIslemiRepository;

    @Mock
    private ServisDurumGecmisiRepository durumGecmisiRepository;

    @Mock
    private ServisTalebiMapper servisTalebiMapper;

    @InjectMocks
    private ServisYonetimService servisYonetimService;

    @Test
    void durumGuncelle_whenTransitionSkipsRequiredStep_rejectsWithoutSavingHistory() {
        Long technicianId = 12L;
        Long requestId = 34L;
        Kullanici technician = org.mockito.Mockito.mock(Kullanici.class);
        ServisTalebi request = org.mockito.Mockito.mock(ServisTalebi.class);
        PersonelAtamasi assignment = org.mockito.Mockito.mock(PersonelAtamasi.class);
        ServisDurumuGuncelleRequest update =
                new ServisDurumuGuncelleRequest(ServisDurumu.TAMAMLANDI, "Doğrudan tamamlandı");

        when(kullaniciRepository.findByIdAndRolRolAdi(technicianId, RolAdi.TEKNIK_PERSONEL))
                .thenReturn(Optional.of(technician));
        when(technician.isAktif()).thenReturn(true);
        when(servisTalebiRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(personelAtamasiRepository.findByServisTalebiIdAndAktifTrue(requestId))
                .thenReturn(Optional.of(assignment));
        when(assignment.getTeknikPersonel()).thenReturn(technician);
        when(technician.getId()).thenReturn(technicianId);
        when(request.getDurum()).thenReturn(ServisDurumu.INCELEMEDE);

        assertThrows(
                BusinessRuleException.class,
                () -> servisYonetimService.durumGuncelle(technicianId, requestId, update)
        );

        verify(servisTalebiRepository, never()).save(any(ServisTalebi.class));
        verify(durumGecmisiRepository, never()).save(any());
    }

    @Test
    void onarimIslemiKaydet_whenRequestIsNotInRepair_rejectsWithoutSaving() {
        Long technicianId = 12L;
        Long requestId = 34L;
        Kullanici technician = org.mockito.Mockito.mock(Kullanici.class);
        ServisTalebi request = org.mockito.Mockito.mock(ServisTalebi.class);
        PersonelAtamasi assignment = org.mockito.Mockito.mock(PersonelAtamasi.class);
        com.serviscep.dto.request.OnarimIslemiOlusturRequest repair =
                new com.serviscep.dto.request.OnarimIslemiOlusturRequest(
                        "Arıza bulundu", "Henüz onarım yapılmadı", java.math.BigDecimal.ZERO);

        when(kullaniciRepository.findByIdAndRolRolAdi(technicianId, RolAdi.TEKNIK_PERSONEL))
                .thenReturn(Optional.of(technician));
        when(technician.isAktif()).thenReturn(true);
        when(servisTalebiRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(personelAtamasiRepository.findByServisTalebiIdAndAktifTrue(requestId))
                .thenReturn(Optional.of(assignment));
        when(assignment.getTeknikPersonel()).thenReturn(technician);
        when(technician.getId()).thenReturn(technicianId);
        when(request.getDurum()).thenReturn(ServisDurumu.INCELEMEDE);

        assertThrows(
                BusinessRuleException.class,
                () -> servisYonetimService.onarimIslemiKaydet(technicianId, requestId, repair)
        );

        verify(onarimIslemiRepository, never()).save(any());
    }
}
