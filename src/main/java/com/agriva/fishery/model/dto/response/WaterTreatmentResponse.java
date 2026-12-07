package com.agriva.fishery.model.dto.response;

import com.agriva.fishery.model.enums.WaterTreatmentType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class WaterTreatmentResponse {
    private UUID id;
    private UUID pondId;
    private WaterTreatmentType treatmentType;
    private String productName;
    private BigDecimal dose;
    private String doseUnit;
    private String purpose;
    private LocalDateTime appliedAt;
    private Integer withdrawalDays;
    private LocalDateTime withdrawalEndsAt;
    private boolean inWithdrawal;
    private BigDecimal costAmount;
    private String costCurrency;
    private String costBookingStatus;
    private boolean voided;
    private String voidReason;
    private LocalDateTime createdAt;
}