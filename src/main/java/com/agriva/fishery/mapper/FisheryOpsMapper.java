package com.agriva.fishery.mapper;

import com.agriva.fishery.model.dto.response.GrowthSampleResponse;
import com.agriva.fishery.model.dto.response.HarvestResponse;
import com.agriva.fishery.model.dto.response.MortalityResponse;
import com.agriva.fishery.model.dto.response.TreatmentResponse;
import com.agriva.fishery.model.entity.GrowthSample;
import com.agriva.fishery.model.entity.Harvest;
import com.agriva.fishery.model.entity.MortalityRecord;
import com.agriva.fishery.model.entity.Treatment;
import com.agriva.fishery.util.FishStageResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
@RequiredArgsConstructor
public class FisheryOpsMapper {

    private final FishStageResolver stageResolver;

    public TreatmentResponse toResponse(Treatment t) {
        return toResponse(t, null);
    }

    public TreatmentResponse toResponse(Treatment t, String administeredByName) {
        LocalDate endsOn = computeWithdrawalEndsOn(t);
        LocalDate today = LocalDate.now();
        boolean inWithdrawal = t.getVoidedAt() == null
                && endsOn != null
                && !today.isBefore(t.getAdministeredAt())
                && today.isBefore(endsOn);

        return TreatmentResponse.builder()
                .id(t.getId())
                .farmId(t.getFarmId())
                .pondId(t.getPondId())
                .species(t.getSpecies())
                .medicationName(t.getMedicationName())
                .dosage(t.getDosage())
                .dosageUnit(t.getDosageUnit())
                .administeredAt(t.getAdministeredAt())
                .withdrawalDays(t.getWithdrawalDays())
                .administeredByUserId(t.getAdministeredByUserId())
                .administeredByName(administeredByName)
                .notes(t.getNotes())
                .createdAt(t.getCreatedAt())
                .voided(t.getVoidedAt() != null)
                .voidReason(t.getVoidReason())
                .withdrawalEndsOn(endsOn)
                .inWithdrawal(inWithdrawal)
                .build();
    }

    public MortalityResponse toResponse(MortalityRecord m) {
        return toResponse(m, null);
    }

    public MortalityResponse toResponse(MortalityRecord m, String recordedByName) {
        return MortalityResponse.builder()
                .id(m.getId())
                .farmId(m.getFarmId())
                .pondId(m.getPondId())
                .species(m.getSpecies())
                .quantity(m.getQuantity())
                .recordedAt(m.getRecordedAt())
                .suspectedCause(m.getSuspectedCause())
                .recordedByUserId(m.getRecordedByUserId())
                .recordedByName(recordedByName)
                .createdAt(m.getCreatedAt())
                .voided(m.getVoidedAt() != null)
                .voidReason(m.getVoidReason())
                .voidedAt(m.getVoidedAt())
                .build();
    }

    public GrowthSampleResponse toResponse(GrowthSample g) {
        return toResponse(g, null);
    }

    public GrowthSampleResponse toResponse(GrowthSample g, String recordedByName) {
        return GrowthSampleResponse.builder()
                .id(g.getId())
                .farmId(g.getFarmId())
                .pondId(g.getPondId())
                .species(g.getSpecies())
                .averageWeightG(g.getAverageWeightG())
                .sampleSize(g.getSampleSize())
                .sampledAt(g.getSampledAt())
                .recordedByUserId(g.getRecordedByUserId())
                .recordedByName(recordedByName)
                .createdAt(g.getCreatedAt())
                .stage(stageResolver.resolve(g.getAverageWeightG()))
                .build();
    }

    public HarvestResponse toResponse(Harvest h) {
        return toResponse(h, null);
    }

    public HarvestResponse toResponse(Harvest h, String createdByName) {
        return HarvestResponse.builder()
                .id(h.getId())
                .farmId(h.getFarmId())
                .pondId(h.getPondId())
                .species(h.getSpecies())
                .quantity(h.getQuantity())
                .totalWeightKg(h.getTotalWeightKg())
                .harvestedAt(h.getHarvestedAt())
                .buyer(h.getBuyer())
                .notes(h.getNotes())
                .linkedIncomeId(h.getLinkedIncomeId())
                .overrideWithdrawal(h.isOverrideWithdrawal())
                .overrideReason(h.getOverrideReason())
                .createdByUserId(h.getCreatedByUserId())
                .createdByName(createdByName)
                .createdAt(h.getCreatedAt())
                .build();
    }

    public static LocalDate computeWithdrawalEndsOn(Treatment t) {
        if (t.getWithdrawalDays() == null || t.getWithdrawalDays() <= 0) return null;
        if (t.getAdministeredAt() == null) return null;
        return t.getAdministeredAt().plusDays(t.getWithdrawalDays());
    }
}