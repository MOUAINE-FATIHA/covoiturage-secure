package com.covoiturage.service;

import com.covoiturage.dto.PassagerRequest;
import com.covoiturage.dto.PassagerResponse;
import java.util.List;

public interface PassagerService {

    List<PassagerResponse> findAll();

    PassagerResponse findById(Long id);

    List<PassagerResponse> search(String keyword);

    PassagerResponse update(Long id, PassagerRequest request);

    void delete(Long id);
}
