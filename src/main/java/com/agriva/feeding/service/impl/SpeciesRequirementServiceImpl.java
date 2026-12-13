package com.agriva.feeding.service.impl;

import com.agriva.feeding.model.entity.SpeciesRequirementProfile;
import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.repository.SpeciesRequirementProfileRepository;
import com.agriva.feeding.service.SpeciesRequirementService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SpeciesRequirementServiceImpl implements SpeciesRequirementService {

    private final SpeciesRequirementProfileRepository repository;

    @Override
    @Transactional(readOnly = true)
    public Map<NutrientCode, NutrientTarget> resolve(ConsumerType consumerType,
                                                     String species,
                                                     String productionType,
                                                     String growthStage) {
        List<SpeciesRequirementProfile> rows = repository.findApplicable(
                consumerType, species, productionType, growthStage, LocalDate.now());

        List<SpeciesRequirementProfile> ordered = rows.stream()
                .sorted(Comparator.comparingInt(
                                SpeciesRequirementServiceImpl::specificityScore)
                        .reversed()
                        .thenComparing(p -> p.getId().toString()))
                .toList();

        Map<NutrientCode, NutrientTarget> out = new EnumMap<>(NutrientCode.class);
        for (SpeciesRequirementProfile p : ordered) {
            out.putIfAbsent(p.getNutrientCode(), new NutrientTarget(
                    p.getMinimumValue(), p.getTargetValue(),
                    p.getMaximumValue(), p.getUnit()));
        }
        return out;
    }

    private static int specificityScore(SpeciesRequirementProfile p) {
        int score = 0;
        if (p.getProductionType() != null) score += 2;
        if (p.getGrowthStage() != null) score += 1;
        return score;
    }
}