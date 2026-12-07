package com.agriva.fishery.model.dto.request;

import com.agriva.shared.models.enums.Currency;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class CostRequest {
    @DecimalMin(value = "0.01", message = "Amount must be positive")
    private BigDecimal amount;
    private Currency currency = Currency.XAF;
    private String supplier;
}