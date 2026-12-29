package com.serviscep.controller;

import com.serviscep.dto.request.OnarimIslemiOlusturRequest;
import com.serviscep.dto.request.ServisDurumuGuncelleRequest;
import com.serviscep.dto.response.OnarimIslemiResponse;
import com.serviscep.dto.response.ServisTalebiResponse;
import com.serviscep.service.ServisYonetimService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/teknik-personel/servis-talepleri")
public class TeknikPersonelServisController {

    private final ServisYonetimService servisYonetimService;

    public TeknikPersonelServisController(ServisYonetimService servisYonetimService) {
        this.servisYonetimService = servisYonetimService;
    }

    @GetMapping
    public List<ServisTalebiResponse> atananTalepleriGetir(@AuthenticationPrincipal Jwt jwt) {
        return servisYonetimService.personeleAtananTalepleriGetir(jwt.getClaim("userId"));
    }

    @GetMapping("/{talepId}")
    public ServisTalebiResponse getir(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long talepId) {
        return servisYonetimService.atanmisTalebiGetir(jwt.getClaim("userId"), talepId);
    }

    @PostMapping("/{talepId}/onarim-islemleri")
    public OnarimIslemiResponse onarimIslemiKaydet(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long talepId,
            @Valid @RequestBody OnarimIslemiOlusturRequest request) {
        return servisYonetimService.onarimIslemiKaydet(
                jwt.getClaim("userId"), talepId, request);
    }

    @PatchMapping("/{talepId}/durum")
    public ServisTalebiResponse durumGuncelle(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long talepId,
            @Valid @RequestBody ServisDurumuGuncelleRequest request) {
        return servisYonetimService.durumGuncelle(
                jwt.getClaim("userId"), talepId, request);
    }
}
