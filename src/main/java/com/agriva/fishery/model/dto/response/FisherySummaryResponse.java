package com.agriva.fishery.model.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FisherySummaryResponse {

    private int pondCount;
    private int activePondCount;
    private long totalFish;
    private BigDecimal totalBiomassKg;
    private BigDecimal avgWeightG;
    private long mortality30d;
    private BigDecimal mortalityRate30dPct;
    private BigDecimal feedKg30d;
    private int pondsInWithdrawal;
    private int pondsWithoutRecentSample;
    private List<PondKpi> perPond;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class PondKpi {
        private UUID pondId;
        private String name;
        private long totalFish;
        private BigDecimal biomassKg;
        private LocalDate lastSampleAt;
        private BigDecimal lastSampleAvgWeightG;
        private boolean inWithdrawal;
    }
}