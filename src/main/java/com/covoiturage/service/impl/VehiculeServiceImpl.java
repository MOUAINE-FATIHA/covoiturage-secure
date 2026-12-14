package com.covoiturage.service.impl;

import com.covoiturage.dto.VehiculeRequest;
import com.covoiturage.dto.VehiculeResponse;
import com.covoiturage.entity.Conducteur;
import com.covoiturage.entity.Vehicule;
import com.covoiturage.exception.BusinessRuleException;
import com.covoiturage.exception.DuplicateResourceException;
import com.covoiturage.exception.ForbiddenActionException;
import com.covoiturage.exception.ResourceNotFoundException;
import com.covoiturage.mapper.VehiculeMapper;
import com.covoiturage.repository.ConducteurRepository;
import com.covoiturage.repository.TrajetRepository;
import com.covoiturage.repository.VehiculeRepository;
import com.covoiturage.security.SecurityUtils;
import com.covoiturage.service.VehiculeService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class VehiculeServiceImpl implements VehiculeService {

    private final VehiculeRepository vehiculeRepository;
    private final TrajetRepository trajetRepository;
    private final ConducteurRepository conducteurRepository;
    private final VehiculeMapper mapper;

    public VehiculeServiceImpl(
            VehiculeRepository vehiculeRepository,
            TrajetRepository trajetRepository,
            ConducteurRepository conducteurRepository,
            VehiculeMapper mapper) {
        this.vehiculeRepository = vehiculeRepository;
        this.trajetRepository = trajetRepository;
        this.conducteurRepository = conducteurRepository;
        this.mapper = mapper;
    }

    private Conducteur currentConducteur() {
        Long utilisateurId = SecurityUtils.currentUser().id();
        return conducteurRepository.findByUtilisateur_Id(utilisateurId)
                .orElseThrow(() -> new ForbiddenActionException("Profil conducteur introuvable pour cet utilisateur"));
    }

    private void assertOwner(Vehicule vehicule, Conducteur conducteur) {
        if (vehicule.getConducteur() == null || !vehicule.getConducteur().getId().equals(conducteur.getId())) {
            throw new ForbiddenActionException("Vous ne pouvez accéder qu'à vos propres véhicules");
        }
    }

    @Override
    public VehiculeResponse create(VehiculeRequest request) {
        Conducteur conducteur = currentConducteur();
        if (vehiculeRepository.existsByImmatriculation(request.immatriculation())) {
            throw new DuplicateResourceException("Immatriculation already exists");
        }

        Vehicule vehicule = mapper.toEntity(request);
        vehicule.setConducteur(conducteur);
        return mapper.toResponse(vehiculeRepository.save(vehicule));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResponse> findAll() {
        Conducteur conducteur = currentConducteur();
        return vehiculeRepository.findByConducteur_Id(conducteur.getId())
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public VehiculeResponse findById(Long id) {
        Conducteur conducteur = currentConducteur();
        Vehicule vehicule = vehiculeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found"));
        assertOwner(vehicule, conducteur);
        return mapper.toResponse(vehicule);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResponse> findByConducteurId(Long conducteurId) {
        Conducteur conducteur = currentConducteur();
        if (!conducteur.getId().equals(conducteurId)) {
            throw new ForbiddenActionException("Vous ne pouvez accéder qu'à vos propres véhicules");
        }
        return vehiculeRepository.findByConducteur_Id(conducteurId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
    public VehiculeResponse update(Long id, VehiculeRequest request) {
        Conducteur conducteur = currentConducteur();
        Vehicule vehicule = vehiculeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found"));
        assertOwner(vehicule, conducteur);

        if (!vehicule.getImmatriculation().equals(request.immatriculation())
                && vehiculeRepository.existsByImmatriculation(request.immatriculation())) {
            throw new DuplicateResourceException("Immatriculation already exists");
        }

        vehicule.setMarque(request.marque());
        vehicule.setModele(request.modele());
        vehicule.setImmatriculation(request.immatriculation());
        vehicule.setCouleur(request.couleur());
        vehicule.setCapacite(request.capacite());
        vehicule.setConducteur(conducteur);

        return mapper.toResponse(vehiculeRepository.save(vehicule));
    }

    @Override
    public void delete(Long id) {
        Conducteur conducteur = currentConducteur();
        Vehicule vehicule = vehiculeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found"));
        assertOwner(vehicule, conducteur);

        if (trajetRepository.existsByVehicule_Id(id)) {
            throw new BusinessRuleException("Cannot delete a vehicle associated with a journey");
        }

        vehiculeRepository.deleteById(id);
    }
}
