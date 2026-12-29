package com.serviscep.ai;

import java.util.List;
import java.util.Map;

public final class AllowedTestCatalog {

    public record AllowedTest(String id, String displayName, String selector, String className) {
    }

    private static final List<AllowedTest> TESTS = List.of(
            new AllowedTest(
                    "customer-request-ownership",
                    "Müşteri servis talepleri sahiplik kontrolü",
                    "ServisYonetimIntegrationTests#musteriServisTalebiOlusturdugundaBaslangicDurumuGecmiseYazilir",
                    "com.serviscep.service.ServisYonetimIntegrationTests"
            ),
            new AllowedTest(
                    "manager-assignment",
                    "Yönetici personel atamasını yönetir",
                    "ServisYonetimIntegrationTests#yoneticiAtamayiDegistirdigindeTekBirAktifAtamaKalir",
                    "com.serviscep.service.ServisYonetimIntegrationTests"
            ),
            new AllowedTest(
                    "technician-service-flow",
                    "Teknisyen servis durum ve onarım akışı",
                    "ServisYonetimIntegrationTests#teknikPersonelGecerliDurumSirasindaOnarimVeGecmisKaydedebilir",
                    "com.serviscep.service.ServisYonetimIntegrationTests"
            ),
            new AllowedTest(
                    "role-authorization",
                    "Rol bazlı endpoint yetkilendirmesi",
                    "AuthSecurityIntegrationTests#customerApis_whenTokenHasStaffRole_returnsForbidden",
                    "com.serviscep.security.AuthSecurityIntegrationTests"
            )
    );

    private static final Map<String, AllowedTest> BY_ID = TESTS.stream()
            .collect(java.util.stream.Collectors.toUnmodifiableMap(AllowedTest::id, test -> test));

    private AllowedTestCatalog() {
    }

    public static List<AllowedTest> all() {
        return TESTS;
    }

    public static AllowedTest require(String id) {
        AllowedTest test = BY_ID.get(id);
        if (test == null) {
            throw new InvalidAiOutputException("Test senaryosu izin listesinde bulunamadı.");
        }
        return test;
    }

    public static boolean contains(String id) {
        return BY_ID.containsKey(id);
    }
}
