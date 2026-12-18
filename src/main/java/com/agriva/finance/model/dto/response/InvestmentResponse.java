package com.agriva.finance.model.dto.response;

import com.agriva.shared.models.enums.Currency;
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
public class InvestmentResponse {
    private UUID id;
    private UUID farmId;
    private UUID transactionId;
    private BigDecimal amount;
    private Currency currency;
    private String investorName;
    private String type;
    private String description;
    private LocalDate investmentDate;
    private UUID createdByUserId;
    private String createdByUsername;
    private String createdByEmail;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private boolean active;
    private LocalDateTime activatedAt;
    private BigDecimal spent;
    private BigDecimal remaining;
    private String displayCurrency;
    private BigDecimal convertedAmount;
    private BigDecimal convertedSpent;
    private BigDecimal convertedRemaining;
    private BigDecimal exchangeRate;
    private LocalDate exchangeRateDate;
    private Boolean conversionAvailable;
}