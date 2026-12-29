package com.serviscep.service;

import com.serviscep.dto.request.GirisRequest;
import com.serviscep.dto.request.KayitRequest;
import com.serviscep.dto.response.AuthResponse;
import com.serviscep.entity.Kullanici;
import com.serviscep.entity.Rol;
import com.serviscep.entity.enums.RolAdi;
import com.serviscep.exception.BusinessRuleException;
import com.serviscep.exception.DuplicateResourceException;
import com.serviscep.exception.InvalidCredentialsException;
import com.serviscep.exception.ResourceNotFoundException;
import com.serviscep.repository.KullaniciRepository;
import com.serviscep.repository.RolRepository;
import com.serviscep.security.JwtTokenService;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuthService {

    private final KullaniciRepository kullaniciRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    public AuthService(
            KullaniciRepository kullaniciRepository,
            RolRepository rolRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService) {
        this.kullaniciRepository = kullaniciRepository;
        this.rolRepository = rolRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
    }

    public AuthResponse register(KayitRequest request) {
        String email = normalizeEmail(request.email());
        if (kullaniciRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Bu e-posta adresi zaten kayıtlı.");
        }
        if (request.sifre().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessRuleException("Şifre UTF-8 biçiminde en fazla 72 bayt olabilir.");
        }

        Rol customerRole = rolRepository.findByRolAdi(RolAdi.MUSTERI)
                .orElseThrow(() -> new IllegalStateException("MUSTERI rolü veritabanında bulunamadı."));
        Kullanici kullanici = new Kullanici(
                request.ad().trim(),
                request.soyad().trim(),
                email,
                passwordEncoder.encode(request.sifre()),
                customerRole
        );
        kullanici.setTelefon(trimToNull(request.telefon()));

        return createAuthResponse(kullaniciRepository.save(kullanici));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(GirisRequest request) {
        Kullanici kullanici = kullaniciRepository.findByEmail(normalizeEmail(request.email()))
                .filter(Kullanici::isAktif)
                .filter(account -> passwordEncoder.matches(request.sifre(), account.getSifre()))
                .orElseThrow(InvalidCredentialsException::new);
        return createAuthResponse(kullanici);
    }

    private AuthResponse createAuthResponse(Kullanici kullanici) {
        return new AuthResponse(
                jwtTokenService.createToken(kullanici),
                "Bearer",
                jwtTokenService.getExpirationSeconds(),
                kullanici.getId(),
                kullanici.getEmail(),
                kullanici.getRol().getRolAdi()
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
