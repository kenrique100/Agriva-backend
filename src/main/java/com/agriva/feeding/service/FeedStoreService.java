package com.agriva.feeding.service;

import com.agriva.feeding.model.dto.response.FeedStoreAdjustmentResponse;
import com.agriva.feeding.model.entity.FarmFeedStore;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.UUID;

public interface FeedStoreService {

    FarmFeedStore getOrCreateForUpdate(UUID farmId);

    FarmFeedStore get(UUID farmId);

    FarmFeedStore save(FarmFeedStore store);

    FarmFeedStore setAbsolute(UUID farmId, BigDecimal newQuantityKg,
                              String reason, Long expectedVersion, UUID userId);

    FarmFeedStore applyDelta(UUID farmId, BigDecimal deltaKg, String reason, UUID userId);

    Page<FeedStoreAdjustmentResponse> listAdjustments(UUID farmId, Pageable pageable);
}