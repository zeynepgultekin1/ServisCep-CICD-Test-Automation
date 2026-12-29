package com.serviscep.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.serviscep.dto.request.CihazOlusturRequest;
import com.serviscep.dto.response.CihazResponse;
import com.serviscep.entity.Cihaz;
import com.serviscep.entity.Kullanici;
import com.serviscep.entity.Rol;
import com.serviscep.entity.enums.CihazTuru;
import com.serviscep.entity.enums.RolAdi;
import com.serviscep.exception.BusinessRuleException;
import com.serviscep.mapper.CihazMapper;
import com.serviscep.repository.CihazRepository;
import com.serviscep.repository.KullaniciRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CihazServiceTests {

    @Mock
    private CihazRepository cihazRepository;

    @Mock
    private KullaniciRepository kullaniciRepository;

    @Mock
    private CihazMapper cihazMapper;

    @InjectMocks
    private CihazService cihazService;

    @Test
    void olustur_whenActiveCustomer_savesDevice() {
        Kullanici musteri = mock(Kullanici.class);
        Rol rol = mock(Rol.class);
        Cihaz cihaz = mock(Cihaz.class);
        CihazResponse expected = new CihazResponse(1L, 7L, CihazTuru.TELEFON,
                "Marka", "Model", null, null, null);
        CihazOlusturRequest request = new CihazOlusturRequest(
                CihazTuru.TELEFON, " Marka ", " Model ", null, null);

        when(kullaniciRepository.findById(7L)).thenReturn(Optional.of(musteri));
        when(musteri.isAktif()).thenReturn(true);
        when(musteri.getRol()).thenReturn(rol);
        when(rol.getRolAdi()).thenReturn(RolAdi.MUSTERI);
        when(cihazMapper.toEntity(request, musteri)).thenReturn(cihaz);
        when(cihazRepository.save(cihaz)).thenReturn(cihaz);
        when(cihazMapper.toResponse(cihaz)).thenReturn(expected);

        CihazResponse actual = cihazService.olustur(7L, request);

        assertEquals(expected, actual);
        verify(cihazRepository).save(cihaz);
    }

    @Test
    void olustur_whenInactiveAccount_rejectsRequest() {
        Kullanici musteri = mock(Kullanici.class);
        CihazOlusturRequest request = new CihazOlusturRequest(
                CihazTuru.TELEFON, "Marka", "Model", null, null);

        when(kullaniciRepository.findById(7L)).thenReturn(Optional.of(musteri));
        when(musteri.isAktif()).thenReturn(false);

        assertThrows(BusinessRuleException.class, () -> cihazService.olustur(7L, request));
        verify(cihazRepository, never()).save(any(Cihaz.class));
    }
}
