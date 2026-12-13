package com.agriva.feeding.service;

import com.agriva.feeding.model.entity.FeedBatch;
import com.agriva.feeding.model.enums.FeedStoreMovementType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface FeedLotService {

    FeedBatch registerReceipt(UUID farmId, FeedBatch batch, BigDecimal producedKg,
                              LocalDate expiryDate, UUID userId);

    List<ConsumptionLine> consume(UUID farmId, UUID preferredBatchId,
                                  BigDecimal quantityKg, UUID feedingEventId, UUID userId);

    void recordAggregateAdjustment(UUID farmId, FeedStoreMovementType type,
                                   BigDecimal quantityKg, String reason, UUID userId);

    BigDecimal totalRemainingKg(UUID farmId);

    List<FeedBatch> expiredLots(UUID farmId);

    record ConsumptionLine(UUID feedBatchId, BigDecimal quantityKg) {}
}