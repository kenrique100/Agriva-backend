package com.agriva.finance.model.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionSummaryResponse {
    private UUID id;
    private String transactionRef;
    private String status;
    private BigDecimal income;
    private BigDecimal expense;
    private BigDecimal investment;
    private BigDecimal netGain;
    private BigDecimal netLoss;
    private BigDecimal netPosition;
    private String displayCurrency;
    private BigDecimal convertedIncome;
    private BigDecimal convertedExpense;
    private BigDecimal convertedInvestment;
    private BigDecimal convertedNetGain;
    private BigDecimal convertedNetLoss;
    private BigDecimal convertedNetPosition;
    private LocalDate exchangeRateDate;
    private Boolean conversionAvailable;
}