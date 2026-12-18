package com.agriva.finance.model.dto.response;

import com.agriva.finance.model.enums.ExpenseCategory;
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
public class ExpenseResponse {
    private UUID id;
    private UUID farmId;
    private UUID transactionId;
    private UUID pondId;
    private String reason;
    private int qtyPurchased;
    private BigDecimal amountPaid;
    private BigDecimal expectedAmount;
    private BigDecimal dueBalance;
    private String receipt;
    private Currency currency;
    private ExpenseCategory category;
    private LocalDate expenseDate;
    private UUID createdByUserId;
    private String createdByUsername;
    private String createdByEmail;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private UUID investmentId;
    private String sourceType;
    private UUID sourceId;
    private String supplier;
    private String pondName;
    private String displayCurrency;
    private BigDecimal convertedAmountPaid;
    private BigDecimal convertedExpectedAmount;
    private BigDecimal convertedDueBalance;
    private BigDecimal exchangeRate;
    private LocalDate exchangeRateDate;
    private Boolean conversionAvailable;
}