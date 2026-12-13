package com.agriva.feeding.model.dto.request;

import com.agriva.shared.models.enums.Currency;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class IngredientStockReplenishRequest {

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.0001", message = "Quantity must be positive")
    private BigDecimal quantity;

    private boolean bookAsExpense = false;

    private BigDecimal unitCostOverride;

    private String supplierOverride;

    private String expenseReason;

    private Currency expenseCurrency;
}