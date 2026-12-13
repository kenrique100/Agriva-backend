package com.agriva.fishery.service;

import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.model.entity.PondStockMovement;
import com.agriva.fishery.model.enums.StockMovementType;
import com.agriva.fishery.repository.PondStockMovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StockLedgerService {

    private final PondStockMovementRepository movementRepository;

    public long balanceAt(UUID pondId, String species, LocalDate asOf) {
        Long v = movementRepository.sumQuantityDeltaUpTo(pondId, species, asOf);
        return v == null ? 0L : v;
    }

    @Transactional
    public PondStockMovement record(Pond pond, String species, StockMovementType type,
                                    long quantityDelta, BigDecimal averageWeightG,
                                    BigDecimal totalWeightKg, LocalDate occurredOn, String reason,
                                    UUID userId, UUID relatedRecordId, UUID relatedPondId) {
        return movementRepository.save(PondStockMovement.builder()
                .farmId(pond.getFarmId())
                .pondId(pond.getId())
                .species(species)
                .movementType(type)
                .quantityDelta(quantityDelta)
                .averageWeightG(averageWeightG)
                .totalWeightKg(totalWeightKg)
                .occurredOn(occurredOn)
                .relatedPondId(relatedPondId)
                .relatedRecordId(relatedRecordId)
                .reason(reason)
                .createdByUserId(userId)
                .build());
    }
}