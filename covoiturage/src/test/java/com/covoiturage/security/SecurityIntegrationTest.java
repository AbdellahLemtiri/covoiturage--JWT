package com.covoiturage.security;

import com.covoiturage.dto.request.InscriptionConducteurRequestDto;
import com.covoiturage.dto.request.InscriptionPassagerRequestDto;
import com.covoiturage.dto.request.LoginRequestDto;
import com.covoiturage.dto.request.RefreshTokenRequestDto;
import com.covoiturage.dto.request.VehiculeRequestDto;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${jwt.secret}")
    private String jwtSecret;

    private String conducteurAccessToken;
    private String conducteurRefreshToken;
    private String passagerAccessToken;
    private Long passager1Id;
    private Long passager2Id;
    private Long conducteur2VehiculeId;

    @BeforeEach
    void setUp() throws Exception {
        // 1. Register Conducteur 1
        registerConducteur("Alami", "Youssef", "conducteur1@test.ma", "secret1234", "0661111111", "PERM-101");
        JsonNode c1Login = login("conducteur1@test.ma", "secret1234");
        conducteurAccessToken = c1Login.get("accessToken").asText();
        conducteurRefreshToken = c1Login.get("refreshToken").asText();

        // 2. Register Conducteur 2 and create a vehicle owned by Conducteur 2
        registerConducteur("Tazi", "Omar", "conducteur2@test.ma", "secret1234", "0662222222", "PERM-102");
        JsonNode c2Login = login("conducteur2@test.ma", "secret1234");
        String c2Token = c2Login.get("accessToken").asText();

        MvcResult vehiculeRes = mockMvc.perform(post("/api/vehicules")
                        .header("Authorization", "Bearer " + c2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new VehiculeRequestDto("Dacia", "Logan", "99999-A-1", "Blanc", 4)
                        )))
                .andExpect(status().isCreated())
                .andReturn();
        conducteur2VehiculeId = objectMapper.readTree(vehiculeRes.getResponse().getContentAsString()).get("id").asLong();

        // 3. Register Passager 1 & Passager 2
        JsonNode p1 = registerPassager("Bennani", "Salma", "passager1@test.ma", "secret1234", "0663333333");
        passager1Id = p1.get("profilId").asLong();
        passagerAccessToken = login("passager1@test.ma", "secret1234").get("accessToken").asText();

        JsonNode p2 = registerPassager("Idrissi", "Karim", "passager2@test.ma", "secret1234", "0664444444");
        passager2Id = p2.get("profilId").asLong();
    }

    @Test
    @DisplayName("1. Login avec identifiants valides -> 200, Access Token et Refresh Token")
    void scenario1_loginValide_returns200WithTokens() throws Exception {
        LoginRequestDto dto = new LoginRequestDto();
        dto.setEmail("conducteur1@test.ma");
        dto.setPassword("secret1234");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.role").value("CONDUCTEUR"));
    }

    @Test
    @DisplayName("2. Login avec un mauvais mot de passe -> 401")
    void scenario2_loginMauvaisMotDePasse_returns401() throws Exception {
        LoginRequestDto dto = new LoginRequestDto();
        dto.setEmail("conducteur1@test.ma");
        dto.setPassword("wrongpass");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("3. Endpoint protégé avec un token valide -> 200")
    void scenario3_endpointProtegeAvecTokenValide_returns200() throws Exception {
        mockMvc.perform(get("/api/conducteurs")
                        .header("Authorization", "Bearer " + conducteurAccessToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("4. Endpoint protégé sans token -> 401")
    void scenario4_endpointProtegeSansToken_returns401() throws Exception {
        mockMvc.perform(get("/api/conducteurs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codeHttp").value(401))
                .andExpect(jsonPath("$.chemin").value("/api/conducteurs"));
    }

    @Test
    @DisplayName("5. Endpoint protégé avec un token expiré -> 401")
    void scenario5_endpointProtegeAvecTokenExpire_returns401() throws Exception {
        String expiredToken = Jwts.builder()
                .subject("conducteur1@test.ma")
                .claim("role", "CONDUCTEUR")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(get("/api/conducteurs")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codeHttp").value(401));
    }

    @Test
    @DisplayName("6. Renouvellement avec Refresh Token valide -> 200, rotation et ancien invalidé")
    void scenario6_refreshValide_returns200EtInvalideAncienToken() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequestDto(conducteurRefreshToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();

        String newRefreshToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("refreshToken").asText();
        assertThat(newRefreshToken).isNotEqualTo(conducteurRefreshToken);

        // Ancien Refresh Token doit être refusé (401)
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequestDto(conducteurRefreshToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("7. Utilisation d'un Refresh Token révoqué après logout -> 401")
    void scenario7_refreshTokenRevoque_returns401() throws Exception {
        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequestDto(conducteurRefreshToken))))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequestDto(conducteurRefreshToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("8. Un passager publie un trajet -> 403")
    void scenario8_passagerPublieTrajet_returns403() throws Exception {
        String trajetJson = """
                {
                  "vehiculeId": 1,
                  "placesProposees": 3,
                  "pointsArret": [
                    {"ville": "Casablanca", "ordre": 0, "heurePassage": "2027-01-10T08:00:00", "prixDepuisDepart": 0},
                    {"ville": "Marrakech", "ordre": 1, "heurePassage": "2027-01-10T11:00:00", "prixDepuisDepart": 100}
                  ]
                }
                """;

        mockMvc.perform(post("/api/trajets")
                        .header("Authorization", "Bearer " + passagerAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(trajetJson))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("9. Un conducteur réserve une place -> 403")
    void scenario9_conducteurReservePlace_returns403() throws Exception {
        String reservationJson = """
                {
                  "passagerId": %d,
                  "trajetId": 1,
                  "villeMontee": "Casablanca",
                  "villeDescente": "Marrakech",
                  "nombrePlaces": 1
                }
                """.formatted(passager1Id);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + conducteurAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationJson))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("10. Un passager consulte les réservations d'un autre passager -> 403")
    void scenario10_passagerConsulteReservationAutrePassager_returns403() throws Exception {
        mockMvc.perform(get("/api/reservations/passager/" + passager2Id)
                        .header("Authorization", "Bearer " + passagerAccessToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("11. Un conducteur modifie le véhicule d'un autre conducteur -> 403")
    void scenario11_conducteurModifieVehiculeAutreConducteur_returns403() throws Exception {
        mockMvc.perform(put("/api/vehicules/" + conducteur2VehiculeId)
                        .header("Authorization", "Bearer " + conducteurAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new VehiculeRequestDto("Renault", "Clio", "99999-A-1", "Noir", 4)
                        )))
                .andExpect(status().isForbidden());
    }

    private void registerConducteur(String nom, String prenom, String email, String pwd, String tel, String permis) throws Exception {
        mockMvc.perform(post("/api/auth/register/conducteur")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InscriptionConducteurRequestDto(nom, prenom, email, pwd, tel, permis)
                        )))
                .andExpect(status().isCreated());
    }

    private JsonNode registerPassager(String nom, String prenom, String email, String pwd, String tel) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/passager")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InscriptionPassagerRequestDto(nom, prenom, email, pwd, tel)
                        )))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }

    private JsonNode login(String email, String password) throws Exception {
        LoginRequestDto dto = new LoginRequestDto();
        dto.setEmail(email);
        dto.setPassword(password);
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }
}
