package com.covoiturage.security;

import com.covoiturage.dto.*;
import com.covoiturage.entity.*;
import com.covoiturage.enums.Role;
import com.covoiturage.enums.StatutReservation;
import com.covoiturage.enums.StatutTrajet;
import com.covoiturage.repository.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UtilisateurRepository utilisateurRepository;
    @Autowired ConducteurRepository conducteurRepository;
    @Autowired PassagerRepository passagerRepository;
    @Autowired VehiculeRepository vehiculeRepository;
    @Autowired TrajetRepository trajetRepository;
    @Autowired ReservationRepository reservationRepository;
    @Autowired RefreshTokenRepository refreshTokenRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @Value("${app.jwt.secret}")
    String secret;

    private String driverEmail;
    private String passengerEmail;
    private String passenger2Email;
    private final String password = "password123";

    private Conducteur conducteur;
    private Conducteur conducteur2;
    private Passager passager;
    private Passager passager2;
    private Vehicule vehiculeConducteur1;
    private Vehicule vehiculeConducteur2;
    private Trajet trajetConducteur1;
    private Reservation reservationPassager2;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        driverEmail = "driver-" + suffix + "@test.com";
        passengerEmail = "passenger-" + suffix + "@test.com";
        passenger2Email = "passenger2-" + suffix + "@test.com";

        conducteur = createConducteur(driverEmail, "DRV-" + suffix);
        conducteur2 = createConducteur("driver2-" + suffix + "@test.com", "DRV2-" + suffix);
        passager = createPassager(passengerEmail);
        passager2 = createPassager(passenger2Email);

        vehiculeConducteur1 = createVehicule(conducteur, "AAA-" + suffix);
        vehiculeConducteur2 = createVehicule(conducteur2, "BBB-" + suffix);

        trajetConducteur1 = createTrajet(conducteur, vehiculeConducteur1);
        reservationPassager2 = createReservation(passager2, trajetConducteur1);
    }

    private Conducteur createConducteur(String email, String permis) {
        Utilisateur u = utilisateurRepository.save(Utilisateur.builder()
                .email(email).motDePasse(passwordEncoder.encode(password))
                .role(Role.CONDUCTEUR).actif(true).build());
        Conducteur c = new Conducteur();
        c.setNom("Nom"); c.setPrenom("Prenom"); c.setEmail(email); c.setTelephone("0600000000");
        c.setNumeroPermis(permis); c.setUtilisateur(u);
        return conducteurRepository.save(c);
    }

    private Passager createPassager(String email) {
        Utilisateur u = utilisateurRepository.save(Utilisateur.builder()
                .email(email).motDePasse(passwordEncoder.encode(password))
                .role(Role.PASSAGER).actif(true).build());
        Passager p = new Passager();
        p.setNom("Nom"); p.setPrenom("Prenom"); p.setEmail(email); p.setTelephone("0600000000");
        p.setUtilisateur(u);
        return passagerRepository.save(p);
    }

    private Vehicule createVehicule(Conducteur c, String immat) {
        Vehicule v = new Vehicule();
        v.setMarque("Dacia"); v.setModele("Logan"); v.setImmatriculation(immat);
        v.setCouleur("Blanc"); v.setCapacite(4); v.setConducteur(c);
        return vehiculeRepository.save(v);
    }

    private Trajet createTrajet(Conducteur c, Vehicule v) {
        Trajet t = new Trajet();
        t.setConducteur(c); t.setVehicule(v); t.setPlacesProposees(3); t.setStatut(StatutTrajet.PUBLIE);
        PointArret p1 = new PointArret();
        p1.setVille("Rabat"); p1.setOrdre(0); p1.setHeurePassage(LocalDateTime.now().plusDays(2));
        p1.setPrixDepuisDepart(new BigDecimal("0.00")); p1.setTrajet(t);
        PointArret p2 = new PointArret();
        p2.setVille("Casablanca"); p2.setOrdre(1); p2.setHeurePassage(LocalDateTime.now().plusDays(2).plusHours(1));
        p2.setPrixDepuisDepart(new BigDecimal("50.00")); p2.setTrajet(t);
        t.getPointsArret().add(p1);
        t.getPointsArret().add(p2);
        return trajetRepository.save(t);
    }

    private Reservation createReservation(Passager p, Trajet t) {
        Reservation r = new Reservation();
        r.setPassager(p); r.setTrajet(t);
        r.setPointMontee(t.getPointsArret().get(0));
        r.setPointDescente(t.getPointsArret().get(1));
        r.setNombrePlaces(1); r.setMontantTotal(new BigDecimal("50.00"));
        r.setDateReservation(LocalDateTime.now()); r.setStatut(StatutReservation.CONFIRMEE);
        return reservationRepository.save(r);
    }

    private JsonNode login(String email, String pwd) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "motDePasse", pwd))))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String loginAccessToken(String email, String pwd) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "motDePasse", pwd))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private String bearer(String token) { return "Bearer " + token; }

    // 1. Login avec identifiants valides -> 200, Access Token et Refresh Token
    @Test
    void login_withValidCredentials_returnsAccessAndRefreshTokens() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", driverEmail, "motDePasse", password))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.email").value(driverEmail))
                .andExpect(jsonPath("$.role").value("CONDUCTEUR"));
    }

    // 2. Login avec un mauvais mot de passe -> 401
    @Test
    void login_withWrongPassword_returns401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", driverEmail, "motDePasse", "wrong"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.chemin").value("/api/auth/login"));
    }

    // 3. Endpoint protégé avec un token valide -> 200
    @Test
    void protectedEndpoint_withValidToken_returns200() throws Exception {
        String token = loginAccessToken(driverEmail, password);
        mockMvc.perform(get("/api/trajets")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    // 4. Endpoint protégé sans token -> 401
    @Test
    void protectedEndpoint_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/trajets"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.chemin").value("/api/trajets"));
    }

    // 5. Endpoint protégé avec un token expiré -> 401
    @Test
    void protectedEndpoint_withExpiredToken_returns401() throws Exception {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        String expired = Jwts.builder()
                .subject(driverEmail)
                .claims(Map.of("uid", conducteur.getUtilisateur().getId(), "role", "CONDUCTEUR"))
                .issuedAt(Date.from(Instant.now().minusSeconds(3600)))
                .expiration(Date.from(Instant.now().minusSeconds(10)))
                .signWith(key)
                .compact();

        mockMvc.perform(get("/api/trajets")
                        .header("Authorization", bearer(expired)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    // 6. Renouvellement avec un Refresh Token valide -> 200, nouveaux tokens, ancien Refresh Token invalidé
    @Test
    void refresh_withValidRefreshToken_returnsNewTokens_andInvalidatesOld() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", driverEmail, "motDePasse", password))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode loginBody = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String oldRefresh = loginBody.get("refreshToken").asText();
        String oldAccess = loginBody.get("accessToken").asText();

        MvcResult refreshResult = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", oldRefresh))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();
        JsonNode refreshed = objectMapper.readTree(refreshResult.getResponse().getContentAsString());
        assertThat(refreshed.get("refreshToken").asText()).isNotEqualTo(oldRefresh);
        assertThat(refreshed.get("accessToken").asText()).isNotEmpty();

        // ancien refresh token invalidé
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", oldRefresh))))
                .andExpect(status().isUnauthorized());
    }

    // 7. Utilisation d'un Refresh Token révoqué -> 401
    @Test
    void refresh_withRevokedRefreshToken_returns401() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", driverEmail, "motDePasse", password))))
                .andExpect(status().isOk())
                .andReturn();
        String refreshToken = objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("refreshToken").asText();

        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken))))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken))))
                .andExpect(status().isUnauthorized());
    }

    // 8. Un passager publie un trajet -> 403
    @Test
    void passenger_publishesTrajet_returns403() throws Exception {
        String token = loginAccessToken(passengerEmail, password);
        String body = objectMapper.writeValueAsString(Map.of(
                "conducteurId", conducteur.getId(),
                "vehiculeId", vehiculeConducteur1.getId(),
                "placesProposees", 2,
                "pointsArret", java.util.List.of(
                        Map.of("ville", "Rabat", "ordre", 0, "heurePassage", LocalDateTime.now().plusDays(3).toString(), "prixDepuisDepart", 0),
                        Map.of("ville", "Casa", "ordre", 1, "heurePassage", LocalDateTime.now().plusDays(3).plusHours(1).toString(), "prixDepuisDepart", 50)
                )
        ));

        mockMvc.perform(post("/api/trajets")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    // 9. Un conducteur réserve une place -> 403
    @Test
    void conducteur_reservesPlace_returns403() throws Exception {
        String token = loginAccessToken(driverEmail, password);
        String body = objectMapper.writeValueAsString(Map.of(
                "passagerId", passager.getId(),
                "trajetId", trajetConducteur1.getId(),
                "pointMonteeId", trajetConducteur1.getPointsArret().get(0).getId(),
                "pointDescenteId", trajetConducteur1.getPointsArret().get(1).getId(),
                "nombrePlaces", 1
        ));

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    // 10. Un passager consulte la réservation d'un autre passager -> 403
    @Test
    void passenger_consultsOtherPassengerReservation_returns403() throws Exception {
        String token = loginAccessToken(passengerEmail, password); // passager 1
        mockMvc.perform(get("/api/reservations/passager/{passagerId}", passager2.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
    }

    // 11. Un conducteur modifie le véhicule d'un autre conducteur -> 403
    @Test
    void conducteur_updatesOtherConducteurVehicle_returns403() throws Exception {
        String token = loginAccessToken(driverEmail, password); // conducteur 1
        String body = objectMapper.writeValueAsString(Map.of(
                "marque", "Renault",
                "modele", "Clio",
                "immatriculation", "ZZZ-999",
                "couleur", "Noir",
                "capacite", 4,
                "conducteurId", conducteur2.getId()
        ));

        mockMvc.perform(put("/api/vehicules/{id}", vehiculeConducteur2.getId())
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }
}
