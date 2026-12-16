package com.covoiturage.paiement;
import com.covoiturage.entity.*;
import com.covoiturage.enums.Role;
import com.covoiturage.enums.StatutReservation;
import com.covoiturage.enums.StatutTrajet;
import com.covoiturage.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

//Sécurité des endpoints Paiement avec de vrais JWT
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:paiement;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver"
})
@AutoConfigureMockMvc
@Transactional
class PaiementSecurityIntegrationTest {
    private static final String PASSWORD = "password123";
    private static final String PAIEMENTS = "/api/paiements";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UtilisateurRepository utilisateurRepository;
    @Autowired ConducteurRepository conducteurRepository;
    @Autowired PassagerRepository passagerRepository;
    @Autowired VehiculeRepository vehiculeRepository;
    @Autowired TrajetRepository trajetRepository;
    @Autowired ReservationRepository reservationRepository;
    @Autowired PasswordEncoder passwordEncoder;
    private String driverEmail;
    private String passengerEmail;
    private String otherPassengerEmail;
    private Reservation reservation;



    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        driverEmail = "driver-" + suffix + "@test.com";
        passengerEmail = "passenger-" + suffix + "@test.com";
        otherPassengerEmail = "other-" + suffix + "@test.com";
        Conducteur conducteur = createConducteur(driverEmail, "DRV-" + suffix);
        Passager passager = createPassager(passengerEmail);
        createPassager(otherPassengerEmail);
        Vehicule vehicule = createVehicule(conducteur, "AAA-" + suffix);
        Trajet trajet = createTrajet(conducteur, vehicule);
        reservation = createReservation(passager, trajet);
    }
    private Conducteur createConducteur(String email, String permis) {
        Utilisateur u = utilisateurRepository.save(Utilisateur.builder()
                .email(email).motDePasse(passwordEncoder.encode(PASSWORD))
                .role(Role.CONDUCTEUR).actif(true).build());
        Conducteur c = new Conducteur();
        c.setNom("Nom"); c.setPrenom("Prenom"); c.setEmail(email); c.setTelephone("0600000000");
        c.setNumeroPermis(permis); c.setUtilisateur(u);
        return conducteurRepository.save(c);
    }

    private Passager createPassager(String email) {
        Utilisateur u = utilisateurRepository.save(Utilisateur.builder()
                .email(email).motDePasse(passwordEncoder.encode(PASSWORD))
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
        p1.setVille("Settat"); p1.setOrdre(0); p1.setHeurePassage(LocalDateTime.now().plusDays(2));
        p1.setPrixDepuisDepart(new BigDecimal("0.00")); p1.setTrajet(t);
        PointArret p2 = new PointArret();
        p2.setVille("Marrakech"); p2.setOrdre(1); p2.setHeurePassage(LocalDateTime.now().plusDays(2).plusHours(2));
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

    private String token(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "motDePasse", PASSWORD))))
                .andExpect(status().isOk())
                .andReturn();
        return "Bearer " + objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }
    private String body(Long reservationId) {
        return "{\"reservationId\":" + reservationId + ",\"mode\":\"CARTE\"}";
    }
    private long payAndGetId(String bearer) throws Exception {
        MvcResult result = mockMvc.perform(post(PAIEMENTS).header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content(body(reservation.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    //security
    @Test
    void sansToken_retourne401() throws Exception {
        mockMvc.perform(post(PAIEMENTS).contentType(MediaType.APPLICATION_JSON).content(body(reservation.getId())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
        mockMvc.perform(get(PAIEMENTS + "/mes-paiements"))
                .andExpect(status().isUnauthorized());
    }
    @Test
    void conducteur_retourne403() throws Exception {
        mockMvc.perform(post(PAIEMENTS).header("Authorization", token(driverEmail))
                        .contentType(MediaType.APPLICATION_JSON).content(body(reservation.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void autrePassager_ne_peut_ni_payer_ni_consulter_ni_rembourser() throws Exception {
        long paiementId = payAndGetId(token(passengerEmail));
        String other = token(otherPassengerEmail);
        mockMvc.perform(post(PAIEMENTS).header("Authorization", other)
                        .contentType(MediaType.APPLICATION_JSON).content(body(reservation.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(PAIEMENTS + "/" + paiementId).header("Authorization", other))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(PAIEMENTS + "/" + paiementId + "/remboursement").header("Authorization", other))
                .andExpect(status().isForbidden());
    }

    //scenario mentionner dans le cahier des charges
    @Test
    void proprietaire_paye_puis_deuxieme_paiement_retourne409() throws Exception {
        String owner = token(passengerEmail);
        mockMvc.perform(post(PAIEMENTS).header("Authorization", owner)
                        .contentType(MediaType.APPLICATION_JSON).content(body(reservation.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.montant").value(50.0))
                .andExpect(jsonPath("$.statut").value("PAYE"))
                .andExpect(jsonPath("$.reservationId").value(reservation.getId()));
        mockMvc.perform(post(PAIEMENTS).header("Authorization", owner)
                        .contentType(MediaType.APPLICATION_JSON).content(body(reservation.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));
    }
    @Test
    void reservationInexistante_retourne404_et_sansReservationId_retourne400() throws Exception {
        String owner = token(passengerEmail);

        mockMvc.perform(post(PAIEMENTS).header("Authorization", owner)
                        .contentType(MediaType.APPLICATION_JSON).content(body(999_999_999L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
        mockMvc.perform(post(PAIEMENTS).header("Authorization", owner)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mode\":\"CARTE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void remboursementAvantAnnulation_retourne409_puis_200_apresAnnulation() throws Exception {
        String owner = token(passengerEmail);
        long paiementId = payAndGetId(owner);

        mockMvc.perform(post(PAIEMENTS + "/" + paiementId + "/remboursement").header("Authorization", owner))
                .andExpect(status().isConflict());
        mockMvc.perform(patch("/api/reservations/" + reservation.getId() + "/annuler").header("Authorization", owner))
                .andExpect(status().isNoContent());
        mockMvc.perform(post(PAIEMENTS + "/" + paiementId + "/remboursement").header("Authorization", owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("REMBOURSE"))
                .andExpect(jsonPath("$.dateRemboursement").exists());
        mockMvc.perform(post(PAIEMENTS + "/" + paiementId + "/remboursement").header("Authorization", owner))
                .andExpect(status().isConflict());
    }
    @Test
    void mesPaiements_est_pagine() throws Exception {
        String owner = token(passengerEmail);
        payAndGetId(owner);
        mockMvc.perform(get(PAIEMENTS + "/mes-paiements").param("page", "0").param("size", "5")
                        .header("Authorization", owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].reservationId").value(reservation.getId()))
                .andExpect(jsonPath("$.totalElements").value(1));
    }
}
