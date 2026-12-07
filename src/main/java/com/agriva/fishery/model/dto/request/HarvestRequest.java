package com.agriva.fishery.model.dto.request;

import com.agriva.shared.models.enums.Currency;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class HarvestRequest {
    @NotBlank(message = "Species is required")
    @Size(max = 50)
    private String species;

    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be greater than zero")
    private Long quantity;

    @DecimalMin(value = "0.001", message = "Total weight must be positive")
    private BigDecimal totalWeightKg;

    @NotNull(message = "Harvest date is required")
    private LocalDate harvestedAt;

    @Size(max = 100)
    private String buyer;

    @Size(max = 500)
    private String notes;

    private UUID linkedIncomeId;

    private boolean overrideWithdrawal = false;

    @Size(max = 500)
    private String overrideReason;

    @Valid
    private HarvestSaleRequest sale;

    @Data
    public static class HarvestSaleRequest {
        private boolean book = false;

        @Size(max = 120)
        private String customerName;

        @DecimalMin(value = "0.01")
        private BigDecimal unitPrice;

        private Currency currency = Currency.XAF;

        @DecimalMin(value = "0.00")
        private BigDecimal amountReceived;

        @DecimalMin(value = "0.00")
        private BigDecimal expectedAmount;
    }
}