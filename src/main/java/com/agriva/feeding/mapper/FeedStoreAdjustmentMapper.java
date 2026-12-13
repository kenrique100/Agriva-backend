package com.agriva.feeding.mapper;

import com.agriva.feeding.model.dto.response.FeedStoreAdjustmentResponse;
import com.agriva.feeding.model.entity.FeedStoreAdjustment;
import org.springframework.stereotype.Component;

@Component
public class FeedStoreAdjustmentMapper {

    public FeedStoreAdjustmentResponse toResponse(FeedStoreAdjustment a) {
        return FeedStoreAdjustmentResponse.builder()
                .id(a.getId())
                .farmId(a.getFarmId())
                .previousQuantityKg(a.getPreviousQuantityKg())
                .newQuantityKg(a.getNewQuantityKg())
                .deltaKg(a.getDeltaKg())
                .reason(a.getReason())
                .adjustmentType(a.getAdjustmentType())
                .performedByUserId(a.getPerformedByUserId())
                .performedAt(a.getPerformedAt())
                .build();
    }
}