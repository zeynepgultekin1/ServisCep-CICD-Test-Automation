package com.serviscep.dto.request;

import com.serviscep.entity.enums.ServisDurumu;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ServisDurumuGuncelleRequest(
        @NotNull ServisDurumu yeniDurum,
        @Size(max = 1000) String aciklama
) {
}
