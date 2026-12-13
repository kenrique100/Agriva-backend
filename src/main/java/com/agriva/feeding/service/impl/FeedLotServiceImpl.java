package com.agriva.feeding.service.impl;

import com.agriva.feeding.model.entity.FeedBatch;
import com.agriva.feeding.model.entity.FeedStoreMovement;
import com.agriva.feeding.model.enums.FeedStoreMovementType;
import com.agriva.feeding.repository.FeedBatchRepository;
import com.agriva.feeding.repository.FeedStoreMovementRepository;
import com.agriva.feeding.service.FeedLotService;
import com.agriva.feeding.utils.FeedCodeGenerator;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FeedLotServiceImpl implements FeedLotService {

    private final FeedBatchRepository batchRepository;
    private final FeedStoreMovementRepository movementRepository;

    @Override
    @Transactional
    public FeedBatch registerReceipt(UUID farmId, FeedBatch batch, BigDecimal producedKg,
                                     LocalDate expiryDate, UUID userId) {
        if (batch.getLotCode() == null || batch.getLotCode().isBlank()) {
            batch.setLotCode(FeedCodeGenerator.generateLotCode(batch.getProductionDate()));
        }
        batch.setRemainingQuantityKg(producedKg);
        if (batch.getReservedQuantityKg() == null) {
            batch.setReservedQuantityKg(BigDecimal.ZERO);
        }
        batch.setExpiryDate(expiryDate);
        if (batch.getQualityStatus() == null) batch.setQualityStatus("OK");
        if (batch.getProductionStatus() == null) batch.setProductionStatus("AVAILABLE");
        FeedBatch saved = batchRepository.save(batch);

        recordMovement(farmId, saved.getId(), FeedStoreMovementType.RECEIPT,
                producedKg, "FEED_PRODUCTION", saved.getId(), userId,
                "Lot received: " + saved.getLotCode());
        return saved;
    }

    @Override
    @Transactional
    public List<ConsumptionLine> consume(UUID farmId, UUID preferredBatchId,
                                         BigDecimal quantityKg, UUID feedingEventId,
                                         UUID userId) {
        if (quantityKg == null || quantityKg.signum() <= 0) {
            throw new BusinessException("Consumption quantity must be positive");
        }

        if (preferredBatchId != null) {
            FeedBatch batch = batchRepository.findByIdAndFarmIdForUpdate(preferredBatchId, farmId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Feed batch not found with ID: " + preferredBatchId));
            return consumeFromBatch(farmId, batch, quantityKg, feedingEventId, userId);
        }
        return consumeFifo(farmId, quantityKg, feedingEventId, userId);
    }

    @Override
    @Transactional
    public void recordAggregateAdjustment(UUID farmId, FeedStoreMovementType type,
                                          BigDecimal quantityKg, String reason, UUID userId) {
        if (quantityKg == null || quantityKg.signum() <= 0) return;
        recordMovement(farmId, null, type, quantityKg,
                "STORE_ADJUSTMENT", null, userId, reason);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal totalRemainingKg(UUID farmId) {
        BigDecimal v = batchRepository.sumRemainingByFarm(farmId);
        return v == null ? BigDecimal.ZERO : v;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeedBatch> expiredLots(UUID farmId) {
        return batchRepository.findExpiredLots(farmId);
    }

    private List<ConsumptionLine> consumeFromBatch(UUID farmId, FeedBatch batch,
                                                   BigDecimal quantityKg, UUID feedingEventId,
                                                   UUID userId) {
        if (batch.getRemainingQuantityKg() == null) {
            recordMovement(farmId, null, FeedStoreMovementType.CONSUMPTION,
                    quantityKg, "FEEDING", feedingEventId, userId,
                    "Aggregate-only consumption (legacy batch " + batch.getId() + ")");
            return List.of(new ConsumptionLine(null, quantityKg));
        }
        if (batch.getRemainingQuantityKg().compareTo(quantityKg) < 0) {
            throw new BusinessException(String.format(
                    "Feed lot %s has only %s kg remaining; cannot consume %s kg",
                    batch.getLotCode(),
                    batch.getRemainingQuantityKg().toPlainString(),
                    quantityKg.toPlainString()));
        }
        batch.setRemainingQuantityKg(batch.getRemainingQuantityKg().subtract(quantityKg));
        if (batch.getRemainingQuantityKg().signum() == 0) {
            batch.setProductionStatus("DEPLETED");
        }
        batchRepository.save(batch);
        recordMovement(farmId, batch.getId(), FeedStoreMovementType.CONSUMPTION,
                quantityKg, "FEEDING", feedingEventId, userId,
                "Consumed from lot " + batch.getLotCode());
        return List.of(new ConsumptionLine(batch.getId(), quantityKg));
    }

    private List<ConsumptionLine> consumeFifo(UUID farmId, BigDecimal quantityKg,
                                              UUID feedingEventId, UUID userId) {
        List<FeedBatch> available = batchRepository.findAvailableFifoForUpdate(farmId);
        BigDecimal remaining = quantityKg;
        List<ConsumptionLine> consumed = new ArrayList<>();

        for (FeedBatch batch : available) {
            if (remaining.signum() <= 0) break;
            BigDecimal take = batch.getRemainingQuantityKg().min(remaining);
            if (take.signum() <= 0) continue;

            batch.setRemainingQuantityKg(batch.getRemainingQuantityKg().subtract(take));
            if (batch.getRemainingQuantityKg().signum() == 0) {
                batch.setProductionStatus("DEPLETED");
            }
            batchRepository.save(batch);
            recordMovement(farmId, batch.getId(), FeedStoreMovementType.CONSUMPTION,
                    take, "FEEDING", feedingEventId, userId,
                    "FIFO consumption from lot " + batch.getLotCode());
            consumed.add(new ConsumptionLine(batch.getId(), take));
            remaining = remaining.subtract(take);
        }

        if (remaining.signum() > 0) {
            recordMovement(farmId, null, FeedStoreMovementType.CONSUMPTION,
                    remaining, "FEEDING", feedingEventId, userId,
                    "Aggregate-only consumption (residual beyond tracked lots)");
            consumed.add(new ConsumptionLine(null, remaining));
        }
        return consumed;
    }

    private void recordMovement(UUID farmId, UUID feedBatchId, FeedStoreMovementType type,
                                BigDecimal quantityKg, String sourceType, UUID sourceId,
                                UUID userId, String notes) {
        movementRepository.save(FeedStoreMovement.builder()
                .farmId(farmId).feedBatchId(feedBatchId)
                .movementType(type).quantityKg(quantityKg)
                .sourceType(sourceType).sourceId(sourceId)
                .performedByUserId(userId)
                .notes(notes)
                .build());
    }
}