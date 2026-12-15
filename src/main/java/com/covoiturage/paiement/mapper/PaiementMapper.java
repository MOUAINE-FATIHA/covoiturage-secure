package com.covoiturage.paiement.mapper;

import com.covoiturage.paiement.dto.PaiementRequest;
import com.covoiturage.paiement.dto.PaiementResponse;
import com.covoiturage.paiement.entity.Paiement;
import java.math.BigDecimal;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface PaiementMapper {

    default Paiement toEntity(PaiementRequest request, BigDecimal montantCalcule) {
        return new Paiement(request.reservationId(), montantCalcule, request.mode());
    }

    PaiementResponse toResponse(Paiement paiement);
}
