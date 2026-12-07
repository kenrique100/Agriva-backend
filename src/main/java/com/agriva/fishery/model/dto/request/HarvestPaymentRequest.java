package com.agriva.fishery.model.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class HarvestPaymentRequest {
    @NotNull
    @Positive
    private BigDecimal amount;
    @NotNull
    private LocalDate receivedOn;
    private String notes;
}