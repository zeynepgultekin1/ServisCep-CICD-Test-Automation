package com.serviscep.controller;

import com.serviscep.dto.request.CihazOlusturRequest;
import com.serviscep.dto.response.CihazResponse;
import com.serviscep.service.CihazService;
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
@RequestMapping("/api/cihazlar")
public class CihazController {

    private final CihazService cihazService;

    public CihazController(CihazService cihazService) {
        this.cihazService = cihazService;
    }

    @PostMapping
    public ResponseEntity<CihazResponse> olustur(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CihazOlusturRequest request) {
        CihazResponse response = cihazService.olustur(jwt.getClaim("userId"), request);
        return ResponseEntity.created(URI.create("/api/cihazlar/" + response.id())).body(response);
    }

    @GetMapping
    public List<CihazResponse> musteriCihazlariniGetir(@AuthenticationPrincipal Jwt jwt) {
        return cihazService.musteriCihazlariniGetir(jwt.getClaim("userId"));
    }

    @GetMapping("/{cihazId}")
    public CihazResponse getir(@AuthenticationPrincipal Jwt jwt, @PathVariable Long cihazId) {
        return cihazService.getir(jwt.getClaim("userId"), cihazId);
    }
}
