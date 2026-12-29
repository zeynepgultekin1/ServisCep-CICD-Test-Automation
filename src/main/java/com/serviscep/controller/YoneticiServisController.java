package com.serviscep.controller;

import com.serviscep.dto.request.PersonelAtamaRequest;
import com.serviscep.dto.response.PersonelAtamaResponse;
import com.serviscep.dto.response.ServisTalebiResponse;
import com.serviscep.service.ServisYonetimService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/yonetici/servis-talepleri")
public class YoneticiServisController {

    private final ServisYonetimService servisYonetimService;

    public YoneticiServisController(ServisYonetimService servisYonetimService) {
        this.servisYonetimService = servisYonetimService;
    }

    @GetMapping
    public List<ServisTalebiResponse> tumTalepleriGetir() {
        return servisYonetimService.tumTalepleriGetir();
    }

    @PostMapping("/{talepId}/atama")
    public PersonelAtamaResponse personeleAta(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long talepId,
            @Valid @RequestBody PersonelAtamaRequest request) {
        return servisYonetimService.personeleAta(
                jwt.getClaim("userId"),
                talepId,
                request.teknikPersonelId()
        );
    }
}
