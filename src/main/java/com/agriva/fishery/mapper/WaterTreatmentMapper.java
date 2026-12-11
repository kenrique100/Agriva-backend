package com.agriva.fishery.mapper;

import com.agriva.fishery.model.dto.response.WaterTreatmentResponse;
import com.agriva.fishery.model.entity.WaterTreatment;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class WaterTreatmentMapper {

    public WaterTreatmentResponse toResponse(WaterTreatment t) {
        LocalDateTime endsAt = t.withdrawalEndsAt();
        boolean inWithdrawal = t.getVoidedAt() == null && endsAt != null
                && LocalDateTime.now().isBefore(endsAt);
        return WaterTreatmentResponse.builder()
                .id(t.getId()).pondId(t.getPondId())
                .treatmentType(t.getTreatmentType())
                .productName(t.getProductName())
                .dose(t.getDose()).doseUnit(t.getDoseUnit())
                .purpose(t.getPurpose())
                .appliedAt(t.getAppliedAt())
                .withdrawalDays(t.getWithdrawalDays())
                .withdrawalEndsAt(endsAt)
                .inWithdrawal(inWithdrawal)
                .costAmount(t.getCostAmount())
                .costCurrency(t.getCostCurrency())
                .costBookingStatus(t.getCostBookingStatus())
                .voided(t.getVoidedAt() != null)
                .voidReason(t.getVoidReason())
                .createdAt(t.getCreatedAt())
                .build();
    }
}