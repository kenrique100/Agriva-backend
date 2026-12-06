package com.agriva.fishery.model.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FisheryBatchResponse {

    private UUID id;
    private UUID farmId;
    private UUID pondId;
    private String species;
    private Long initialHeadCount;
    private Long currentHeadCount;
    private LocalDate startDate;
    private LocalDate expectedHarvestDate;
    private String status;
    private LocalDateTime createdAt;
    private Long headLoss;
    private BigDecimal survivalPct;
}