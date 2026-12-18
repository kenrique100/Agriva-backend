package com.agriva.finance.model.dto.response;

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
public class TransactionResponse {
    private UUID id;
    private UUID farmId;
    private String transactionRef;
    private LocalDateTime occurredAt;
    private String status;
    private String notes;
    private UUID createdByUserId;
    private String createdByUsername;
    private String createdByRole;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private BigDecimal totalAmount;
    private String primaryType;
    private String displayCurrency;
    private BigDecimal convertedTotalAmount;
    private BigDecimal exchangeRate;
    private LocalDate exchangeRateDate;
    private Boolean conversionAvailable;
}