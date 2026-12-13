package com.agriva.feeding.service;

import com.agriva.feeding.model.enums.NutrientCode;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

public interface IngredientNutrientService {

    Map<NutrientCode, BigDecimal> resolveForIngredient(UUID ingredientId);

    boolean isVerified(UUID ingredientId, NutrientCode code);

    BigDecimal resolveValueOrDefault(UUID ingredientId, NutrientCode code, BigDecimal fallback);
}