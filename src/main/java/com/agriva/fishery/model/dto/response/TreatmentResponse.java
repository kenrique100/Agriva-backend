package com.agriva.fishery.model.dto.response;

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
public class TreatmentResponse {

    private UUID id;
    private UUID farmId;
    private UUID pondId;
    private String species;
    private String medicationName;
    private BigDecimal dosage;
    private String dosageUnit;
    private LocalDate administeredAt;
    private Integer withdrawalDays;
    private UUID administeredByUserId;
    private String administeredByName;
    private String notes;
    private LocalDateTime createdAt;

    private boolean voided;
    private String voidReason;
    private LocalDate withdrawalEndsOn;
    private boolean inWithdrawal;
}