package com.serviscep.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.serviscep.dto.request.ServisTalebiOlusturRequest;
import com.serviscep.entity.Cihaz;
import com.serviscep.entity.Kullanici;
import com.serviscep.entity.Rol;
import com.serviscep.entity.enums.RolAdi;
import com.serviscep.exception.ResourceNotFoundException;
import com.serviscep.mapper.ServisTalebiMapper;
import com.serviscep.repository.CihazRepository;
import com.serviscep.repository.KullaniciRepository;
import com.serviscep.repository.ServisTalebiRepository;
import com.serviscep.repository.ServisDurumGecmisiRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ServisTalebiServiceTests {

    @Mock
    private ServisTalebiRepository servisTalebiRepository;

    @Mock
    private KullaniciRepository kullaniciRepository;

    @Mock
    private CihazRepository cihazRepository;

    @Mock
    private ServisTalebiMapper servisTalebiMapper;

    @Mock
    private ServisDurumGecmisiRepository durumGecmisiRepository;

    @InjectMocks
    private ServisTalebiService servisTalebiService;

    @Test
    void olustur_whenDeviceBelongsToAnotherCustomer_rejectsRequest() {
        Kullanici musteri = org.mockito.Mockito.mock(Kullanici.class);
        Rol rol = org.mockito.Mockito.mock(Rol.class);
        ServisTalebiOlusturRequest request = new ServisTalebiOlusturRequest(12L, "Açılmıyor");

        when(kullaniciRepository.findById(7L)).thenReturn(Optional.of(musteri));
        when(musteri.isAktif()).thenReturn(true);
        when(musteri.getRol()).thenReturn(rol);
        when(musteri.getId()).thenReturn(7L);
        when(rol.getRolAdi()).thenReturn(RolAdi.MUSTERI);
        when(cihazRepository.findByIdAndKullaniciId(12L, 7L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> servisTalebiService.olustur(7L, request));
        verify(servisTalebiRepository, org.mockito.Mockito.never())
                .save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void olustur_whenCustomerDoesNotExist_rejectsRequest() {
        ServisTalebiOlusturRequest request = new ServisTalebiOlusturRequest(12L, "Açılmıyor");
        when(kullaniciRepository.findById(7L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> servisTalebiService.olustur(7L, request));

        verify(cihazRepository, org.mockito.Mockito.never()).findByIdAndKullaniciId(12L, 7L);
    }
}
