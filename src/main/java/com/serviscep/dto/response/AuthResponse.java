package com.serviscep.dto.response;

import com.serviscep.entity.enums.RolAdi;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        Long kullaniciId,
        String email,
        RolAdi rol
) {
}
