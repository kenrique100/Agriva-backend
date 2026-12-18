package com.agriva.finance.model.dto.response;

import com.agriva.finance.model.enums.IncomeCategory;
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
public class IncomeResponse {
    private UUID id;
    private UUID farmId;
    private UUID transactionId;
    private UUID pondId;
    private String reason;
    private int quantity;
    private BigDecimal amountReceived;
    private BigDecimal expectedAmount;
    private BigDecimal dueBalance;
    private String receipt;
    private Currency currency;
    private IncomeCategory category;
    private LocalDate incomeDate;
    private UUID createdByUserId;
    private String createdByUsername;
    private String createdByEmail;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String sourceType;
    private UUID sourceId;
    private String customerName;
    private BigDecimal unitPrice;
    private String quantityUnit;
    private BigDecimal quantityWeightKg;
    private String pondName;
    private String displayCurrency;
    private BigDecimal convertedAmountReceived;
    private BigDecimal convertedExpectedAmount;
    private BigDecimal convertedDueBalance;
    private BigDecimal convertedUnitPrice;
    private BigDecimal exchangeRate;
    private LocalDate exchangeRateDate;
    private Boolean conversionAvailable;
}