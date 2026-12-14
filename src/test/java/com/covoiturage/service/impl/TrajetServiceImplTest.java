package com.covoiturage.service.impl;

import com.covoiturage.dto.PointArretRequest;
import com.covoiturage.dto.TrajetRequest;
import com.covoiturage.dto.TrajetResponse;
import com.covoiturage.entity.*;
import com.covoiturage.enums.Role;
import com.covoiturage.enums.StatutReservation;
import com.covoiturage.enums.StatutTrajet;
import com.covoiturage.exception.BusinessRuleException;
import com.covoiturage.exception.ForbiddenActionException;
import com.covoiturage.exception.InvalidRequestException;
import com.covoiturage.mapper.TrajetMapper;
import com.covoiturage.repository.*;
import com.covoiturage.security.AuthenticatedUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrajetServiceImplTest {
    @Mock TrajetRepository trajetRepository;
    @Mock ConducteurRepository conducteurRepository;
    @Mock ReservationRepository reservationRepository;
    @Mock VehiculeRepository vehiculeRepository;
    @Mock TrajetMapper mapper;
    @InjectMocks TrajetServiceImpl service;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Conducteur driver) {
        AuthenticatedUser user = new AuthenticatedUser(100L, "c@test.com", "pwd", Role.CONDUCTEUR, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        lenient().when(conducteurRepository.findByUtilisateur_Id(100L)).thenReturn(Optional.of(driver));
    }

    private Conducteur driver(long id) {
        Conducteur driver = new Conducteur();
        driver.setId(id);
        return driver;
    }

    private Vehicule vehicle(Conducteur driver, int capacity) {
        Vehicule vehicle = new Vehicule();
        vehicle.setId(2L);
        vehicle.setConducteur(driver);
        vehicle.setCapacite(capacity);
        return vehicle;
    }

    private List<PointArretRequest> validStops() {
        LocalDateTime departure = LocalDateTime.now().plusDays(3);
        return List.of(
                new PointArretRequest("Rabat", 0, departure, BigDecimal.ZERO),
                new PointArretRequest("Casablanca", 1, departure.plusHours(1), new BigDecimal("40.00")),
                new PointArretRequest("Marrakech", 2, departure.plusHours(3), new BigDecimal("120.00")));
    }

    private void arrangeCreate(Conducteur driver, Vehicule vehicle) {
        authenticateAs(driver);
        when(vehiculeRepository.findById(2L)).thenReturn(Optional.of(vehicle));
    }

    @Test
    void publishesValidJourneyAndAttachesOrderedStops() {
        Conducteur driver = driver(1L);
        Vehicule vehicle = vehicle(driver, 4);
        Trajet journey = new Trajet();
        journey.setPointsArret(List.of(new PointArret(), new PointArret(), new PointArret()));
        arrangeCreate(driver, vehicle);
        when(mapper.toEntity(any())).thenReturn(journey);
        when(mapper.toResponse(journey)).thenReturn(new TrajetResponse(
                7L, 1L, 2L, 3, StatutTrajet.PUBLIE, List.of(), null, null, 3, null));
        when(trajetRepository.save(journey)).thenReturn(journey);

        service.create(new TrajetRequest(1L, 2L, 3, validStops()));

        assertEquals(StatutTrajet.PUBLIE, journey.getStatut());
        journey.getPointsArret().forEach(stop -> assertSame(journey, stop.getTrajet()));
        verify(trajetRepository).save(journey);
    }

    @Test
    void rejectsJourneyWithFewerThanTwoStops() {
        Conducteur driver = driver(1L);
        arrangeCreate(driver, vehicle(driver, 4));
        assertThrows(InvalidRequestException.class,
                () -> service.create(new TrajetRequest(1L, 2L, 3, List.of())));
        verify(trajetRepository, never()).save(any());
    }

    @Test
    void rejectsPastDeparture() {
        Conducteur driver = driver(1L);
        arrangeCreate(driver, vehicle(driver, 4));
        List<PointArretRequest> stops = List.of(
                new PointArretRequest("Rabat", 0, LocalDateTime.now().minusDays(1), BigDecimal.ZERO),
                new PointArretRequest("Casa", 1, LocalDateTime.now().plusDays(1), BigDecimal.ONE));
        assertThrows(InvalidRequestException.class,
                () -> service.create(new TrajetRequest(1L, 2L, 2, stops)));
    }

    @Test
    void rejectsDuplicateCitiesCaseInsensitively() {
        Conducteur driver = driver(1L);
        arrangeCreate(driver, vehicle(driver, 4));
        LocalDateTime d = LocalDateTime.now().plusDays(2);
        List<PointArretRequest> stops = List.of(
                new PointArretRequest("Rabat", 0, d, BigDecimal.ZERO),
                new PointArretRequest("rAbAt", 1, d.plusHours(1), BigDecimal.ONE));
        assertThrows(InvalidRequestException.class,
                () -> service.create(new TrajetRequest(1L, 2L, 2, stops)));
    }

    @Test
    void rejectsNonIncreasingStopPrices() {
        Conducteur driver = driver(1L);
        arrangeCreate(driver, vehicle(driver, 4));
        LocalDateTime d = LocalDateTime.now().plusDays(2);
        List<PointArretRequest> stops = List.of(
                new PointArretRequest("Rabat", 0, d, BigDecimal.ZERO),
                new PointArretRequest("Casa", 1, d.plusHours(1), BigDecimal.ZERO));
        assertThrows(InvalidRequestException.class,
                () -> service.create(new TrajetRequest(1L, 2L, 2, stops)));
    }

    @Test
    void rejectsCapacityAboveVehicleLimit() {
        Conducteur driver = driver(1L);
        arrangeCreate(driver, vehicle(driver, 2));
        assertThrows(InvalidRequestException.class,
                () -> service.create(new TrajetRequest(1L, 2L, 3, validStops())));
    }

    @Test
    void rejectsVehicleOwnedByAnotherDriver() {
        Conducteur requestedDriver = driver(1L);
        arrangeCreate(requestedDriver, vehicle(driver(9L), 4));
        assertThrows(ForbiddenActionException.class,
                () -> service.create(new TrajetRequest(1L, 2L, 3, validStops())));
    }

    @Test
    void rejectsFinishingBeforeDeparture() {
        Conducteur driver = driver(1L);
        authenticateAs(driver);
        Trajet journey = new Trajet();
        journey.setConducteur(driver);
        PointArret departure = new PointArret();
        departure.setHeurePassage(LocalDateTime.now().plusDays(1));
        journey.setPointsArret(List.of(departure));
        when(trajetRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(journey));
        assertThrows(BusinessRuleException.class, () -> service.finish(7L));
        assertNotEquals(StatutTrajet.TERMINE, journey.getStatut());
    }

    @Test
    void cancelsJourneyAndConfirmedReservationsTogether() {
        Conducteur driver = driver(1L);
        authenticateAs(driver);
        Trajet journey = new Trajet();
        journey.setConducteur(driver);
        journey.setStatut(StatutTrajet.COMPLET);
        Reservation reservation = new Reservation();
        reservation.setStatut(StatutReservation.CONFIRMEE);
        when(trajetRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(journey));
        when(reservationRepository.findByTrajet_IdAndStatut(7L, StatutReservation.CONFIRMEE))
                .thenReturn(List.of(reservation));

        service.cancel(7L);

        assertEquals(StatutTrajet.ANNULE, journey.getStatut());
        assertEquals(StatutReservation.ANNULEE, reservation.getStatut());
    }

    @Test
    void rejectsCancellingJourneyOwnedByAnotherDriver() {
        Conducteur current = driver(2L);
        authenticateAs(current);
        Trajet journey = new Trajet();
        journey.setConducteur(driver(1L));
        when(trajetRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(journey));
        assertThrows(ForbiddenActionException.class, () -> service.cancel(7L));
        verify(reservationRepository, never()).findByTrajet_IdAndStatut(anyLong(), any());
    }
}
