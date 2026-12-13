package com.agriva.feeding.service.impl;

import com.agriva.feeding.model.entity.IngredientNutrientProfile;
import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.model.enums.NutrientVerificationStatus;
import com.agriva.feeding.repository.IngredientNutrientProfileRepository;
import com.agriva.feeding.service.IngredientNutrientService;
import com.agriva.feeding.utils.IngredientCrudeProteinResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class IngredientNutrientServiceImpl implements IngredientNutrientService {

    private final IngredientNutrientProfileRepository profileRepo;
    private final IngredientCrudeProteinResolver cpResolver;

    @Override
    @Transactional(readOnly = true)
    public Map<NutrientCode, BigDecimal> resolveForIngredient(UUID ingredientId) {
        List<IngredientNutrientProfile> profiles = profileRepo.findByIngredientId(ingredientId);
        Map<NutrientCode, BigDecimal> out = new EnumMap<>(NutrientCode.class);
        for (IngredientNutrientProfile p : profiles) {
            if (p.getVerificationStatus() != NutrientVerificationStatus.MISSING) {
                out.put(p.getNutrientCode(), p.getNutrientValue());
            }
        }
        if (!out.containsKey(NutrientCode.CRUDE_PROTEIN)) {
            BigDecimal fallback = cpResolver.cpForIngredient(ingredientId);
            if (fallback != null) out.put(NutrientCode.CRUDE_PROTEIN, fallback);
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isVerified(UUID ingredientId, NutrientCode code) {
        return profileRepo.findByIngredientIdAndNutrientCode(ingredientId, code)
                .map(p -> p.getVerificationStatus() == NutrientVerificationStatus.VERIFIED)
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal resolveValueOrDefault(UUID ingredientId, NutrientCode code, BigDecimal fallback) {
        return profileRepo.findByIngredientIdAndNutrientCode(ingredientId, code)
                .map(IngredientNutrientProfile::getNutrientValue)
                .orElse(fallback);
    }
}