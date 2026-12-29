package com.serviscep.security;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.serviscep.entity.Kullanici;
import com.serviscep.repository.KullaniciRepository;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthSecurityIntegrationTests {

    private static final Pattern ACCESS_TOKEN_PATTERN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");
    private static final Pattern USER_ID_PATTERN = Pattern.compile("\"kullaniciId\":(\\d+)");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private KullaniciRepository kullaniciRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Test
    void kayitVeGiris_whenValidRequest_returnsCustomerJwtAndStoresBcryptPassword() throws Exception {
        String rawPassword = "DersIcinGuvenli123!";
        String registerBody = """
                {
                  "ad": "Ayşe",
                  "soyad": "Yılmaz",
                  "email": "AYSE@example.com",
                  "sifre": "%s",
                  "telefon": "5550000000",
                  "rol": "YONETICI"
                }
                """.formatted(rawPassword);

        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("MUSTERI"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn();

        String registrationResponse = registerResult.getResponse().getContentAsString();
        String token = extract(ACCESS_TOKEN_PATTERN, registrationResponse);
        Long userId = Long.valueOf(extract(USER_ID_PATTERN, registrationResponse));
        Kullanici savedUser = kullaniciRepository.findById(userId).orElseThrow();

        assertEquals("ayse@example.com", savedUser.getEmail());
        assertNotEquals(rawPassword, savedUser.getSifre());
        assertTrue(passwordEncoder.matches(rawPassword, savedUser.getSifre()));

        String loginBody = """
                {"email":"AYSE@example.com","sifre":"%s"}
                """.formatted(rawPassword);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("MUSTERI"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        MvcResult deviceResult = mockMvc.perform(post("/api/cihazlar")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cihazTuru":"TELEFON",
                                  "marka":"Marka",
                                  "model":"Model"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.musteriId").value(userId))
                .andReturn();

        mockMvc.perform(get("/api/cihazlar")
                        .param("musteriId", "999999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].musteriId").value(userId));

        Long deviceId = Long.valueOf(extract(Pattern.compile("\"id\":(\\d+)"),
                deviceResult.getResponse().getContentAsString()));
        MvcResult requestResult = mockMvc.perform(post("/api/servis-talepleri")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "cihazId":%d,
                          "arizaAciklamasi":"Açılmıyor"
                        }
                        """.formatted(deviceId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.musteriId").value(userId))
                .andReturn();

        mockMvc.perform(get("/api/servis-talepleri")
                .param("musteriId", "999999")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(Long.valueOf(
                extract(Pattern.compile("\"id\":(\\d+)"),
                        requestResult.getResponse().getContentAsString()))));
    }

    @Test
    void cihazApi_whenUnauthenticated_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/cihazlar"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedApis_whenJwtIsInvalid_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/cihazlar")
                        .header("Authorization", "Bearer invalid.token.value"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerApis_whenTokenHasStaffRole_returnsForbidden() throws Exception {
        mockMvc.perform(get("/api/cihazlar")
                        .header("Authorization", "Bearer " + tokenForRole("TEKNIK_PERSONEL")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/servis-talepleri")
                        .header("Authorization", "Bearer " + tokenForRole("YONETICI")))
                .andExpect(status().isForbidden());
    }

    @Test
    void aiTestAgent_whenCalledByAdminAllowsCatalogButKeepsExecutionDisabledByDefault() throws Exception {
        mockMvc.perform(get("/api/yonetici/ai-test-agent/catalog")
                        .header("Authorization", "Bearer " + tokenForRole("YONETICI")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));

        mockMvc.perform(get("/api/yonetici/ai-test-agent/catalog")
                        .header("Authorization", "Bearer " + tokenForRole("TEKNIK_PERSONEL")))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/yonetici/ai-test-agent/run/customer-request-ownership")
                        .header("Authorization", "Bearer " + tokenForRole("YONETICI")))
                .andExpect(status().isForbidden());
    }

    @Test
    void login_whenPasswordIsWrong_returnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"unknown@example.com","sifre":"WrongPassword123"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("E-posta veya şifre hatalı."));
    }

    private String extract(Pattern pattern, String value) {
        Matcher matcher = pattern.matcher(value);
        if (!matcher.find()) {
            throw new AssertionError("Beklenen kimlik doğrulama cevabı alanı bulunamadı.");
        }
        return matcher.group(1);
    }

    private String tokenForRole(String role) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("serviscep")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .subject("staff@example.com")
                .claim("userId", 1L)
                .claim("role", role)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                claims
        )).getTokenValue();
    }

}
