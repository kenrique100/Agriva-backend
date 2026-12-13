package com.agriva.fishery.util;

import com.agriva.fishery.mapper.FisheryOpsMapper;
import com.agriva.fishery.model.entity.Treatment;
import com.agriva.fishery.model.entity.WaterTreatment;
import com.agriva.fishery.repository.TreatmentRepository;
import com.agriva.fishery.repository.WaterTreatmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class WithdrawalCalculator {

    private final TreatmentRepository treatmentRepository;
    private final WaterTreatmentRepository waterTreatmentRepository;

    public LocalDate earliestEndsOn(UUID pondId, String species, LocalDate asOf) {
        LocalDate effective = asOf != null ? asOf : LocalDate.now();
        String normalized = SpeciesNormalizer.normalize(species);
        LocalDate earliest = null;

        if (normalized != null) {
            for (Treatment t : treatmentRepository
                    .findActiveWithdrawalCandidatesForSpecies(pondId, normalized)) {
                LocalDate endsOn = FisheryOpsMapper.computeWithdrawalEndsOn(t);
                if (endsOn == null) continue;
                if (t.getAdministeredAt().isAfter(effective)) continue;
                if (!effective.isBefore(endsOn)) continue;
                if (earliest == null || endsOn.isBefore(earliest)) earliest = endsOn;
            }
        }

        for (WaterTreatment wt : waterTreatmentRepository.findActiveWithdrawalCandidates(pondId)) {
            LocalDateTime endsAt = wt.withdrawalEndsAt();
            if (endsAt == null) continue;
            LocalDate endsOn = endsAt.toLocalDate();
            if (wt.getAppliedAt().toLocalDate().isAfter(effective)) continue;
            if (!effective.isBefore(endsOn)) continue;
            if (earliest == null || endsOn.isBefore(earliest)) earliest = endsOn;
        }
        return earliest;
    }

    public List<Source> activeWithdrawals(UUID pondId, String species, LocalDate asOf) {
        LocalDate effective = asOf != null ? asOf : LocalDate.now();
        String normalized = SpeciesNormalizer.normalize(species);
        List<Source> out = new ArrayList<>();

        if (normalized != null) {
            for (Treatment t : treatmentRepository
                    .findActiveWithdrawalCandidatesForSpecies(pondId, normalized)) {
                LocalDate endsOn = FisheryOpsMapper.computeWithdrawalEndsOn(t);
                if (endsOn != null
                        && !t.getAdministeredAt().isAfter(effective)
                        && effective.isBefore(endsOn)) {
                    out.add(new Source("MEDICATION", t.getId(), endsOn));
                }
            }
        }

        for (WaterTreatment wt : waterTreatmentRepository.findActiveWithdrawalCandidates(pondId)) {
            LocalDateTime endsAt = wt.withdrawalEndsAt();
            if (endsAt == null) continue;
            LocalDate endsOn = endsAt.toLocalDate();
            if (!wt.getAppliedAt().toLocalDate().isAfter(effective) && effective.isBefore(endsOn)) {
                out.add(new Source("WATER_TREATMENT", wt.getId(), endsOn));
            }
        }
        return out;
    }

    public record Source(String type, UUID id, LocalDate endsOn) {}
}