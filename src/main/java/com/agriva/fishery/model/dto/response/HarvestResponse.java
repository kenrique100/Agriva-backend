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
public class HarvestResponse {
    private UUID id;
    private UUID farmId;
    private UUID pondId;
    private String species;
    private Long quantity;
    private BigDecimal totalWeightKg;
    private LocalDate harvestedAt;
    private String buyer;
    private String notes;
    private UUID linkedIncomeId;
    private boolean overrideWithdrawal;
    private String overrideReason;
    private UUID createdByUserId;
    private String createdByName;
    private LocalDateTime createdAt;
}