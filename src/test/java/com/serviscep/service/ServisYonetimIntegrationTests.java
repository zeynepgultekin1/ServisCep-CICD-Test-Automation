package com.serviscep.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.serviscep.entity.Cihaz;
import com.serviscep.entity.Kullanici;
import com.serviscep.entity.PersonelAtamasi;
import com.serviscep.entity.Rol;
import com.serviscep.entity.enums.CihazTuru;
import com.serviscep.entity.enums.RolAdi;
import com.serviscep.entity.enums.ServisDurumu;
import com.serviscep.repository.CihazRepository;
import com.serviscep.repository.KullaniciRepository;
import com.serviscep.repository.PersonelAtamasiRepository;
import com.serviscep.repository.RolRepository;
import com.serviscep.repository.ServisTalebiRepository;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ServisYonetimIntegrationTests {

    private static final Pattern ID_PATTERN = Pattern.compile("\"id\":(\\d+)");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private KullaniciRepository kullaniciRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private CihazRepository cihazRepository;

    @Autowired
    private ServisTalebiRepository servisTalebiRepository;

    @Autowired
    private PersonelAtamasiRepository personelAtamasiRepository;

    @Autowired
    private com.serviscep.service.ServisYonetimService servisYonetimService;

    @Autowired
    private ServisTalebiService servisTalebiService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void verifyPostgresDatabase() {
        PostgresTestDatabaseGuard.assertPostgres(dataSource);
    }

    @Test
    void musteriServisTalebiOlusturdugundaBaslangicDurumuGecmiseYazilir() throws Exception {
        Kullanici musteri = kullaniciOlustur("customer1@example.com", RolAdi.MUSTERI);
        Kullanici baskaMusteri = kullaniciOlustur("customer1-other@example.com", RolAdi.MUSTERI);
        Cihaz cihaz = cihazOlustur(musteri);

        MvcResult result = servisTalebiOlustur(musteri, cihaz);
        Long talepId = extractId(result);
        ServisDurumu durum = servisTalebiRepository.findById(talepId).orElseThrow().getDurum();
        Integer historyCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM servis_durum_gecmisi WHERE servis_talebi_id = ?",
                Integer.class,
                talepId
        );

        assertEquals(ServisDurumu.BEKLEMEDE, durum);
        assertEquals(1, historyCount);
        mockMvc.perform(get("/api/servis-talepleri/" + talepId)
                        .header("Authorization", bearer(musteri)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.musteriId").value(musteri.getId()));

        mockMvc.perform(get("/api/servis-talepleri/{id}", talepId)
                        .header("Authorization", bearer(baskaMusteri)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/servis-talepleri")
                        .header("Authorization", bearer(baskaMusteri)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void yoneticiAtamayiDegistirdigindeTekBirAktifAtamaKalir() throws Exception {
        Kullanici musteri = kullaniciOlustur("customer2@example.com", RolAdi.MUSTERI);
        Kullanici yonetici = kullaniciOlustur("manager1@example.com", RolAdi.YONETICI);
        Kullanici personel1 = kullaniciOlustur("tech1@example.com", RolAdi.TEKNIK_PERSONEL);
        Kullanici personel2 = kullaniciOlustur("tech2@example.com", RolAdi.TEKNIK_PERSONEL);
        Long talepId = extractId(servisTalebiOlustur(musteri, cihazOlustur(musteri)));

        mockMvc.perform(post("/api/yonetici/servis-talepleri/{id}/atama", talepId)
                        .header("Authorization", bearer(yonetici))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"teknikPersonelId":%d}
                                """.formatted(personel1.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teknikPersonelId").value(personel1.getId()))
                .andExpect(jsonPath("$.aktif").value(true));

        mockMvc.perform(post("/api/yonetici/servis-talepleri/{id}/atama", talepId)
                        .header("Authorization", bearer(yonetici))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"teknikPersonelId":%d}
                                """.formatted(personel2.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teknikPersonelId").value(personel2.getId()));

        assertEquals(personel2.getId(), personelAtamasiRepository
                .findByServisTalebiIdAndAktifTrue(talepId).orElseThrow()
                .getTeknikPersonel().getId());
        Integer activeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM personel_atamalari WHERE servis_talebi_id = ? AND aktif = TRUE",
                Integer.class,
                talepId
        );
        Integer inactiveCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM personel_atamalari WHERE servis_talebi_id = ? AND aktif = FALSE",
                Integer.class,
                talepId
        );
        assertEquals(1, activeCount);
        assertEquals(1, inactiveCount);
    }

    @Test
    void yoneticiGecersizVeyaPasifPersoneliAtayamaz() throws Exception {
        Kullanici musteri = kullaniciOlustur("customer-invalid-tech@example.com", RolAdi.MUSTERI);
        Kullanici yonetici = kullaniciOlustur("manager-invalid-tech@example.com", RolAdi.YONETICI);
        Kullanici musteriRolundekiKullanici =
                kullaniciOlustur("customer-as-tech@example.com", RolAdi.MUSTERI);
        Kullanici pasifTeknikPersonel =
                kullaniciOlustur("inactive-tech@example.com", RolAdi.TEKNIK_PERSONEL);
        Long talepId = extractId(servisTalebiOlustur(musteri, cihazOlustur(musteri)));
        pasifTeknikPersonel.setAktif(false);
        kullaniciRepository.saveAndFlush(pasifTeknikPersonel);

        personelAtamaIste(yonetici, talepId, musteriRolundekiKullanici.getId())
                .andExpect(status().isNotFound());
        personelAtamaIste(yonetici, talepId, pasifTeknikPersonel.getId())
                .andExpect(status().isBadRequest());

        assertTrue(personelAtamasiRepository.findByServisTalebiIdAndAktifTrue(talepId).isEmpty());
    }

    @Test
    void teknikPersonelYalnizcaKendiAktifAtamalariniGorur() throws Exception {
        Kullanici musteri1 = kullaniciOlustur("customer3@example.com", RolAdi.MUSTERI);
        Kullanici musteri2 = kullaniciOlustur("customer4@example.com", RolAdi.MUSTERI);
        Kullanici yonetici = kullaniciOlustur("manager2@example.com", RolAdi.YONETICI);
        Kullanici personel1 = kullaniciOlustur("tech3@example.com", RolAdi.TEKNIK_PERSONEL);
        Kullanici personel2 = kullaniciOlustur("tech4@example.com", RolAdi.TEKNIK_PERSONEL);
        Long talep1 = extractId(servisTalebiOlustur(musteri1, cihazOlustur(musteri1)));
        Long talep2 = extractId(servisTalebiOlustur(musteri2, cihazOlustur(musteri2)));
        personelAta(yonetici, personel1, talep1);
        personelAta(yonetici, personel2, talep2);

        mockMvc.perform(get("/api/teknik-personel/servis-talepleri")
                        .header("Authorization", bearer(personel1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(talep1));

        mockMvc.perform(get("/api/teknik-personel/servis-talepleri/{id}", talep2)
                        .header("Authorization", bearer(personel1)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/yonetici/servis-talepleri")
                        .header("Authorization", bearer(personel1)))
                .andExpect(status().isForbidden());
    }

    @Test
    void teknikPersonelBaskaPersoneleAtanmisTalepteIslemYapamaz() throws Exception {
        Kullanici musteri = kullaniciOlustur("customer-other-tech@example.com", RolAdi.MUSTERI);
        Kullanici yonetici = kullaniciOlustur("manager-other-tech@example.com", RolAdi.YONETICI);
        Kullanici atananPersonel = kullaniciOlustur("assigned-tech@example.com", RolAdi.TEKNIK_PERSONEL);
        Kullanici islemYapmayaCalisanPersonel =
                kullaniciOlustur("other-tech@example.com", RolAdi.TEKNIK_PERSONEL);
        Long talepId = extractId(servisTalebiOlustur(musteri, cihazOlustur(musteri)));
        personelAta(yonetici, atananPersonel, talepId);
        servisTalebiRepository.findById(talepId).orElseThrow().setDurum(ServisDurumu.ONARIMDA);
        servisTalebiRepository.flush();
        String bearer = bearer(islemYapmayaCalisanPersonel);

        onarimKaydet(bearer, talepId)
                .andExpect(status().isNotFound());
        durumGuncelle(bearer, talepId, "INCELEMEDE")
                .andExpect(status().isNotFound());

        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM onarim_islemleri WHERE servis_talebi_id = ?",
                Integer.class,
                talepId
        ));
    }

    @Test
    void teknikPersonelPasifAtamaUzerindenIslemYapamaz() throws Exception {
        Kullanici musteri = kullaniciOlustur("customer-inactive-assignment@example.com", RolAdi.MUSTERI);
        Kullanici yonetici = kullaniciOlustur("manager-inactive-assignment@example.com", RolAdi.YONETICI);
        Kullanici personel = kullaniciOlustur("inactive-assignment-tech@example.com", RolAdi.TEKNIK_PERSONEL);
        Long talepId = extractId(servisTalebiOlustur(musteri, cihazOlustur(musteri)));
        personelAta(yonetici, personel, talepId);
        PersonelAtamasi atama = personelAtamasiRepository
                .findByServisTalebiIdAndAktifTrue(talepId).orElseThrow();
        atama.setAktif(false);
        personelAtamasiRepository.saveAndFlush(atama);
        servisTalebiRepository.findById(talepId).orElseThrow().setDurum(ServisDurumu.ONARIMDA);
        servisTalebiRepository.flush();
        String bearer = bearer(personel);

        onarimKaydet(bearer, talepId)
                .andExpect(status().isNotFound());
        durumGuncelle(bearer, talepId, "TAMAMLANDI")
                .andExpect(status().isNotFound());
    }

    @Test
    void servisTalebiIptalGecisleriVeTerminalDurumlariDogruUygulanir() throws Exception {
        Kullanici musteri = kullaniciOlustur("customer-cancel@example.com", RolAdi.MUSTERI);
        Kullanici yonetici = kullaniciOlustur("manager-cancel@example.com", RolAdi.YONETICI);
        Kullanici personel = kullaniciOlustur("tech-cancel@example.com", RolAdi.TEKNIK_PERSONEL);
        String bearer = bearer(personel);

        Long beklemedeTalep = extractId(servisTalebiOlustur(musteri, cihazOlustur(musteri)));
        personelAta(yonetici, personel, beklemedeTalep);
        durumGuncelle(bearer, beklemedeTalep, "IPTAL")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durum").value("IPTAL"));
        durumGuncelle(bearer, beklemedeTalep, "INCELEMEDE")
                .andExpect(status().isBadRequest());

        Long incelemedeTalep = extractId(servisTalebiOlustur(musteri, cihazOlustur(musteri)));
        personelAta(yonetici, personel, incelemedeTalep);
        durumGuncelle(bearer, incelemedeTalep, "INCELEMEDE")
                .andExpect(status().isOk());
        durumGuncelle(bearer, incelemedeTalep, "IPTAL")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durum").value("IPTAL"));
        durumGuncelle(bearer, incelemedeTalep, "ONARIMDA")
                .andExpect(status().isBadRequest());

        Long tamamlananTalep = extractId(servisTalebiOlustur(musteri, cihazOlustur(musteri)));
        personelAta(yonetici, personel, tamamlananTalep);
        durumGuncelle(bearer, tamamlananTalep, "INCELEMEDE").andExpect(status().isOk());
        durumGuncelle(bearer, tamamlananTalep, "ONARIMDA").andExpect(status().isOk());
        durumGuncelle(bearer, tamamlananTalep, "TAMAMLANDI")
                .andExpect(status().isOk());
        durumGuncelle(bearer, tamamlananTalep, "IPTAL")
                .andExpect(status().isBadRequest());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void eszamanliAtamalarH2deTekAktifAtamaBirakir() throws Exception {
        Kullanici musteri = kullaniciOlustur("customer-concurrent@example.com", RolAdi.MUSTERI);
        Kullanici yonetici = kullaniciOlustur("manager-concurrent@example.com", RolAdi.YONETICI);
        Kullanici personel1 = kullaniciOlustur("tech-concurrent-1@example.com", RolAdi.TEKNIK_PERSONEL);
        Kullanici personel2 = kullaniciOlustur("tech-concurrent-2@example.com", RolAdi.TEKNIK_PERSONEL);
        Long talepId = servisTalebiService.olustur(
                musteri.getId(),
                new com.serviscep.dto.request.ServisTalebiOlusturRequest(
                        cihazOlustur(musteri).getId(),
                        "Eşzamanlı atama testi"
                )
        ).id();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<?> first = executor.submit(() -> {
                ready.countDown();
                start.await();
                servisYonetimService.personeleAta(yonetici.getId(), talepId, personel1.getId());
                return null;
            });
            Future<?> second = executor.submit(() -> {
                ready.countDown();
                start.await();
                servisYonetimService.personeleAta(yonetici.getId(), talepId, personel2.getId());
                return null;
            });

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM personel_atamalari WHERE servis_talebi_id = ? AND aktif = TRUE",
                Integer.class,
                talepId
        ));
    }

    @Test
    void teknikPersonelGecerliDurumSirasindaOnarimVeGecmisKaydedebilir() throws Exception {
        Kullanici musteri = kullaniciOlustur("customer5@example.com", RolAdi.MUSTERI);
        Kullanici yonetici = kullaniciOlustur("manager3@example.com", RolAdi.YONETICI);
        Kullanici personel = kullaniciOlustur("tech5@example.com", RolAdi.TEKNIK_PERSONEL);
        Long talepId = extractId(servisTalebiOlustur(musteri, cihazOlustur(musteri)));
        personelAta(yonetici, personel, talepId);
        String personelToken = bearer(personel);

        durumGuncelle(personelToken, talepId, "INCELEMEDE")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durum").value("INCELEMEDE"));

        durumGuncelle(personelToken, talepId, "TAMAMLANDI")
                .andExpect(status().isBadRequest());

        durumGuncelle(personelToken, talepId, "ONARIMDA")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durum").value("ONARIMDA"));

        mockMvc.perform(post("/api/teknik-personel/servis-talepleri/{id}/onarim-islemleri", talepId)
                        .header("Authorization", personelToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "arizaTespit":"Güç bağlantısı arızalı",
                                  "yapilanIslem":"Bağlantı onarıldı",
                                  "maliyet":250.50
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teknikPersonelId").value(personel.getId()))
                .andExpect(jsonPath("$.maliyet").value(250.50));

        durumGuncelle(personelToken, talepId, "TAMAMLANDI")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durum").value("TAMAMLANDI"));

        Integer historyCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM servis_durum_gecmisi WHERE servis_talebi_id = ?",
                Integer.class,
                talepId
        );
        Integer repairCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM onarim_islemleri WHERE servis_talebi_id = ?",
                Integer.class,
                talepId
        );
        Integer completedHistoryCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM servis_durum_gecmisi
                WHERE servis_talebi_id = ? AND onceki_durum = 'ONARIMDA'
                  AND yeni_durum = 'TAMAMLANDI' AND islem_yapan_id = ?
                """,
                Integer.class,
                talepId,
                personel.getId()
        );
        assertEquals(4, historyCount);
        assertEquals(1, repairCount);
        assertEquals(1, completedHistoryCount);
    }

    private MvcResult servisTalebiOlustur(Kullanici musteri, Cihaz cihaz) throws Exception {
        return mockMvc.perform(post("/api/servis-talepleri")
                        .header("Authorization", bearer(musteri))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cihazId":%d,"arizaAciklamasi":"Cihaz açılmıyor"}
                                """.formatted(cihaz.getId())))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private void personelAta(Kullanici yonetici, Kullanici personel, Long talepId) throws Exception {
        personelAtamaIste(yonetici, talepId, personel.getId())
                .andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions personelAtamaIste(
            Kullanici yonetici, Long talepId, Long personelId) throws Exception {
        return mockMvc.perform(post("/api/yonetici/servis-talepleri/{id}/atama", talepId)
                        .header("Authorization", bearer(yonetici))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"teknikPersonelId":%d}
                                """.formatted(personelId)));
    }

    private org.springframework.test.web.servlet.ResultActions onarimKaydet(
            String bearerToken, Long talepId) throws Exception {
        return mockMvc.perform(post(
                        "/api/teknik-personel/servis-talepleri/{id}/onarim-islemleri", talepId)
                .header("Authorization", bearerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "arizaTespit":"Güç bağlantısı arızalı",
                          "yapilanIslem":"Bağlantı onarıldı",
                          "maliyet":250.50
                        }
                        """));
    }

    private org.springframework.test.web.servlet.ResultActions durumGuncelle(
            String bearerToken, Long talepId, String durum) throws Exception {
        return mockMvc.perform(patch("/api/teknik-personel/servis-talepleri/{id}/durum", talepId)
                .header("Authorization", bearerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"yeniDurum":"%s","aciklama":"Durum güncellendi"}
                        """.formatted(durum)));
    }

    private Kullanici kullaniciOlustur(String email, RolAdi rolAdi) {
        Rol rol = rolRepository.findByRolAdi(rolAdi).orElseThrow();
        return kullaniciRepository.saveAndFlush(new Kullanici(
                "Test",
                rolAdi.name(),
                email,
                passwordEncoder.encode("TestPassword123!"),
                rol
        ));
    }

    private Cihaz cihazOlustur(Kullanici musteri) {
        return cihazRepository.saveAndFlush(
                new Cihaz(musteri, CihazTuru.TELEFON, "Marka", "Model"));
    }

    private Long extractId(MvcResult result) throws Exception {
        Matcher matcher = ID_PATTERN.matcher(result.getResponse().getContentAsString());
        if (!matcher.find()) {
            throw new AssertionError("API yanıtında id alanı bulunamadı.");
        }
        return Long.valueOf(matcher.group(1));
    }

    private String bearer(Kullanici kullanici) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("serviscep")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .subject(kullanici.getEmail())
                .claim("userId", kullanici.getId())
                .claim("role", kullanici.getRol().getRolAdi().name())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                claims
        )).getTokenValue();
        return "Bearer " + token;
    }
}
