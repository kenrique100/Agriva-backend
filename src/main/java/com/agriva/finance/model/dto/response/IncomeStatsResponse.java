package com.agriva.finance.model.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncomeStatsResponse {
    private BigDecimal totalAmountReceived;
    private BigDecimal totalExpectedAmount;
    private BigDecimal totalDueBalance;
    private long totalRecords;
    private String displayCurrency;
    private BigDecimal convertedTotalAmountReceived;
    private BigDecimal convertedTotalExpectedAmount;
    private BigDecimal convertedTotalDueBalance;
    private Boolean conversionAvailable;
}