package com.agriva.fishery.mapper;

import com.agriva.fishery.model.dto.response.FisheryBatchResponse;
import com.agriva.fishery.model.entity.FisheryBatch;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class FisheryBatchMapper {

    public FisheryBatchResponse toResponse(FisheryBatch b) {
        long initial = b.getInitialHeadCount() == null ? 0L : b.getInitialHeadCount();
        long current = b.getCurrentHeadCount() == null ? 0L : b.getCurrentHeadCount();
        BigDecimal survivalPct = initial > 0
                ? BigDecimal.valueOf(current).multiply(BigDecimal.valueOf(100))
                  .divide(BigDecimal.valueOf(initial), 2, RoundingMode.HALF_UP)
                : null;

        return FisheryBatchResponse.builder()
                .id(b.getId())
                .farmId(b.getFarmId())
                .pondId(b.getPondId())
                .species(b.getSpecies())
                .initialHeadCount(initial)
                .currentHeadCount(current)
                .startDate(b.getStartDate())
                .expectedHarvestDate(b.getExpectedHarvestDate())
                .status(b.getStatus())
                .createdAt(b.getCreatedAt())
                .headLoss(initial - current)
                .survivalPct(survivalPct)
                .build();
    }
}