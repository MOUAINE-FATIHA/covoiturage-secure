package com.covoiturage.service;

import com.covoiturage.dto.ConducteurRequest;
import com.covoiturage.dto.ConducteurResponse;
import java.util.List;
import java.util.Map;

public interface ConducteurService {

    List<ConducteurResponse> findAll();

    ConducteurResponse findById(Long id);

    List<ConducteurResponse> search(String keyword);

    ConducteurResponse update(Long id, ConducteurRequest request);

    void delete(Long id);

}
