package com.agriva.fishery.service;

import com.agriva.fishery.model.entity.Treatment;
import com.agriva.fishery.model.entity.WaterTreatment;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.TreatmentRepository;
import com.agriva.fishery.repository.WaterTreatmentRepository;
import com.agriva.fishery.util.SpeciesNormalizer;
import com.agriva.shared.exception.PondNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UnifiedWithdrawalService {

    private final TreatmentRepository treatmentRepository;
    private final WaterTreatmentRepository waterTreatmentRepository;
    private final PondRepository pondRepository;

    @Transactional(readOnly = true)
    public LocalDate activeWithdrawalEndsOn(UUID farmId, UUID pondId, String species, LocalDate asOf) {
        // Access check (uses farmId and confirms the pond exists on this farm)
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found: " + pondId));

        if (asOf == null) asOf = LocalDate.now();
        String normalized = SpeciesNormalizer.normalize(species);
        LocalDate earliest = null;

        // 1. Medication withdrawal (species-specific) — 2-arg repository call
        if (normalized != null) {
            List<Treatment> meds = treatmentRepository
                    .findActiveWithdrawalCandidatesForSpecies(pondId, normalized);
            for (Treatment t : meds) {
                LocalDate endsOn = com.agriva.fishery.mapper.FisheryOpsMapper.computeWithdrawalEndsOn(t);
                if (endsOn == null) continue;
                if (t.getAdministeredAt().isAfter(asOf)) continue;
                if (!asOf.isBefore(endsOn)) continue;
                if (earliest == null || endsOn.isBefore(earliest)) earliest = endsOn;
            }
        }

        // 2. Water treatment withdrawal (applies to ALL species in pond) — 1-arg repository call
        List<WaterTreatment> waters = waterTreatmentRepository.findActiveWithdrawalCandidates(pondId);
        for (WaterTreatment wt : waters) {
            LocalDateTime endsAt = wt.withdrawalEndsAt();
            if (endsAt == null) continue;
            LocalDate endsOn = endsAt.toLocalDate();
            if (wt.getAppliedAt().toLocalDate().isAfter(asOf)) continue;
            if (!asOf.isBefore(endsOn)) continue;
            if (earliest == null || endsOn.isBefore(earliest)) earliest = endsOn;
        }

        return earliest;
    }

    public record WithdrawalSource(String type, UUID id, LocalDate endsOn) {}

    @Transactional(readOnly = true)
    public List<WithdrawalSource> activeWithdrawals(UUID farmId, UUID pondId, String species, LocalDate asOf) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found: " + pondId));

        if (asOf == null) asOf = LocalDate.now();
        String normalized = SpeciesNormalizer.normalize(species);
        List<WithdrawalSource> out = new ArrayList<>();

        if (normalized != null) {
            for (Treatment t : treatmentRepository
                    .findActiveWithdrawalCandidatesForSpecies(pondId, normalized)) {
                LocalDate endsOn = com.agriva.fishery.mapper.FisheryOpsMapper.computeWithdrawalEndsOn(t);
                if (endsOn != null && !t.getAdministeredAt().isAfter(asOf) && asOf.isBefore(endsOn)) {
                    out.add(new WithdrawalSource("MEDICATION", t.getId(), endsOn));
                }
            }
        }
        for (WaterTreatment wt : waterTreatmentRepository.findActiveWithdrawalCandidates(pondId)) {
            LocalDateTime endsAt = wt.withdrawalEndsAt();
            if (endsAt != null) {
                LocalDate endsOn = endsAt.toLocalDate();
                if (!wt.getAppliedAt().toLocalDate().isAfter(asOf) && asOf.isBefore(endsOn)) {
                    out.add(new WithdrawalSource("WATER_TREATMENT", wt.getId(), endsOn));
                }
            }
        }
        return out;
    }
}