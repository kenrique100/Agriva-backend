package com.agriva.feeding.service;

import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.port.ConsumerType;

import java.math.BigDecimal;
import java.util.Map;

public interface SpeciesRequirementService {

    Map<NutrientCode, NutrientTarget> resolve(ConsumerType consumerType,
                                              String species,
                                              String productionType,
                                              String growthStage);

    record NutrientTarget(BigDecimal minimum, BigDecimal target, BigDecimal maximum, String unit) {}
}