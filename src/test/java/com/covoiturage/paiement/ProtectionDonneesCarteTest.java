package com.covoiturage.paiement;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.covoiturage.dto.ReservationResponse;
import com.covoiturage.enums.Role;
import com.covoiturage.enums.StatutReservation;
import com.covoiturage.exception.ApiError;
import com.covoiturage.exception.GlobalExceptionHandler;
import com.covoiturage.paiement.dto.PaiementRequest;
import com.covoiturage.paiement.dto.PaiementResponse;
import com.covoiturage.paiement.entity.Paiement;
import com.covoiturage.paiement.enums.ModePaiement;
import com.covoiturage.paiement.mapper.PaiementMapperImpl;
import com.covoiturage.paiement.repository.PaiementRepository;
import com.covoiturage.paiement.service.impl.PaiementServiceImpl;
import com.covoiturage.security.AuthenticatedUser;
import com.covoiturage.service.ReservationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

//protection des données de carte
class ProtectionDonneesCarteTest {
    private static final String NUMERO_CARTE = "4111111111111111";
    private static final Pattern NUMERO_COMPLET = Pattern.compile("\\d{13,19}");
    private static final List<String> MOTS_INTERDITS = List.of("carte", "card", "numero", "cvv", "cvc", "expir", "pan");
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
    private final Logger handlerLogger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private final Logger serviceLogger = (Logger) LoggerFactory.getLogger(PaiementServiceImpl.class);



    @BeforeEach
    void captureLogs() {
        handlerLogger.setLevel(Level.INFO);
        serviceLogger.setLevel(Level.INFO);
        logs.start();
        handlerLogger.addAppender(logs);
        serviceLogger.addAppender(logs);
    }

    @AfterEach
    void cleanUp() {
        handlerLogger.detachAppender(logs);
        serviceLogger.detachAppender(logs);
        logs.stop();
        SecurityContextHolder.clearContext();
    }
    private void assertNoCardField(Class<?> type) {
        for (Field field : type.getDeclaredFields()) {
            if (field.isSynthetic()) {
                continue;
            }
            String nom = field.getName().toLowerCase();
            for (String interdit : MOTS_INTERDITS) {
                assertFalse(nom.contains(interdit),
                        type.getSimpleName() + " contient un champ interdit : " + field.getName());
            }
        }
    }

    @Test
    void entiteEtDtosNeContiennentAucunChampDeCarte() {
        assertNoCardField(Paiement.class);
        assertNoCardField(PaiementRequest.class);
        assertNoCardField(PaiementResponse.class);
    }
    @Test
    void laRequeteDePaiementNeContientQueReservationEtMode() {
        List<String> composants = java.util.Arrays.stream(PaiementRequest.class.getRecordComponents())
                .map(c -> c.getName())
                .toList();
        assertEquals(List.of("reservationId", "mode"), composants);
    }
    @Test
    void lErreurDeLectureDuCorpsNeRenvoieNiNeJournaliseLaValeurEnvoyee() {
        HttpMessageNotReadableException ex = new HttpMessageNotReadableException(
                "Cannot deserialize value of type ModePaiement from String \"" + NUMERO_CARTE + "\"",
                new MockHttpInputMessage(new byte[0]));
        ResponseEntity<ApiError> response = new GlobalExceptionHandler()
                .handleUnreadableBody(ex, new MockHttpServletRequest("POST", "/api/paiements"));
        assertEquals(400, response.getStatusCode().value());
        assertFalse(response.getBody().message().contains(NUMERO_CARTE));
        assertFalse(logs.list.isEmpty());
        for (ILoggingEvent event : logs.list) {
            assertFalse(event.getFormattedMessage().contains(NUMERO_CARTE));
            assertNull(event.getThrowableProxy());
        }
    }

    @Test
    void lesLogsDuServiceNeContiennentJamaisUnNumeroLong() {
        PaiementRepository repository = mock(PaiementRepository.class);
        ReservationService reservationService = mock(ReservationService.class);
        PaiementServiceImpl service = new PaiementServiceImpl(repository, reservationService, new PaiementMapperImpl());

        AuthenticatedUser user = new AuthenticatedUser(100L, "user@test.com", "pwd", Role.PASSAGER, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        when(reservationService.findById(9L)).thenReturn(new ReservationResponse(
                9L, 5L, 3L, 10L, 11L, 1, new BigDecimal("50.00"), LocalDateTime.now(), StatutReservation.CONFIRMEE));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        service.payer(new PaiementRequest(9L, ModePaiement.CARTE));



        Paiement paye = new Paiement(10L, new BigDecimal("50.00"), ModePaiement.CARTE);
        when(repository.findReservationIdById(20L)).thenReturn(Optional.of(10L));
        when(reservationService.findById(10L)).thenReturn(new ReservationResponse(
                10L, 5L, 3L, 10L, 11L, 1, new BigDecimal("50.00"), LocalDateTime.now(), StatutReservation.ANNULEE));
        when(repository.findByIdForUpdate(20L)).thenReturn(Optional.of(paye));
        service.rembourserPaiement(20L);


        assertFalse(logs.list.isEmpty());
        for (ILoggingEvent event : logs.list) {
            assertFalse(NUMERO_COMPLET.matcher(event.getFormattedMessage()).find(),
                    "Log suspect : " + event.getFormattedMessage());
        }
    }
}
