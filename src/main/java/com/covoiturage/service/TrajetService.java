package com.covoiturage.service;

import com.covoiturage.dto.ReservationResponse;
import com.covoiturage.dto.TrajetRequest;
import com.covoiturage.dto.TrajetResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface TrajetService {
    TrajetResponse create(TrajetRequest request);
    List<TrajetResponse> findAll();
    TrajetResponse findById(Long id);
    Page<TrajetResponse> search(String depart, String arrivee, LocalDate date, int nombrePlaces, BigDecimal prixMax, Pageable pageable);
    List<ReservationResponse> reservations(Long id);
    void cancel(Long id);
    void finish(Long id);
}
