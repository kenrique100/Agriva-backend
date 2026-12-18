package com.agriva.feeding.model.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IngredientStatsResponse {
    private long totalIngredients;
    private BigDecimal totalStockKg;
    private BigDecimal currentStockValue;
    private String currency;

    private String displayCurrency;
    private BigDecimal convertedCurrentStockValue;
    private BigDecimal exchangeRate;
    private LocalDate exchangeRateDate;
    private Boolean conversionAvailable;
}