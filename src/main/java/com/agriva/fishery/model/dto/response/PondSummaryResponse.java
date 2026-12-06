package com.agriva.fishery.model.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PondSummaryResponse {
    private UUID pondId;
    private long totalQuantity;
    private List<String> species;
    private BigDecimal averageWeightG;
    private String dominantStage;
}