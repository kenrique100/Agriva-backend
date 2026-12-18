package com.agriva.feeding.model.dto.response;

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
public class FeedBatchResponse {
    private UUID id;
    private UUID farmId;
    private UUID formulationId;
    private UUID forecastId;
    private String formulationName;
    private BigDecimal producedKg;
    private BigDecimal bagSizeKg;
    private Integer numberOfBags;
    private BigDecimal bulkRemainderKg;
    private BigDecimal costTotal;
    private LocalDate productionDate;
    private String notes;
    private UUID createdByUserId;
    private LocalDateTime createdAt;
    private String lotCode;
    private BigDecimal remainingQuantityKg;
    private BigDecimal reservedQuantityKg;
    private LocalDate expiryDate;
    private String qualityStatus;
    private String storageLocation;
    private String productionStatus;

    private String displayCurrency;
    private BigDecimal convertedCostTotal;
    private BigDecimal exchangeRate;
    private LocalDate exchangeRateDate;
    private Boolean conversionAvailable;
}