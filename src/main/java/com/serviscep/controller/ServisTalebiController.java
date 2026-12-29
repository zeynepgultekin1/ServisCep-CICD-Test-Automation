package com.serviscep.controller;

import com.serviscep.dto.request.ServisTalebiOlusturRequest;
import com.serviscep.dto.response.ServisTalebiResponse;
import com.serviscep.service.ServisTalebiService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

@RestController
@RequestMapping("/api/servis-talepleri")
public class ServisTalebiController {

    private final ServisTalebiService servisTalebiService;

    public ServisTalebiController(ServisTalebiService servisTalebiService) {
        this.servisTalebiService = servisTalebiService;
    }

    @PostMapping
    public ResponseEntity<ServisTalebiResponse> olustur(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ServisTalebiOlusturRequest request) {
        ServisTalebiResponse response = servisTalebiService.olustur(jwt.getClaim("userId"), request);
        return ResponseEntity.created(URI.create("/api/servis-talepleri/" + response.id())).body(response);
    }

    @GetMapping
    public List<ServisTalebiResponse> musteriTalepleriniGetir(@AuthenticationPrincipal Jwt jwt) {
        return servisTalebiService.musteriTalepleriniGetir(jwt.getClaim("userId"));
    }

    @GetMapping("/{talepId}")
    public ServisTalebiResponse getir(@AuthenticationPrincipal Jwt jwt, @PathVariable Long talepId) {
        return servisTalebiService.getir(jwt.getClaim("userId"), talepId);
    }
}
