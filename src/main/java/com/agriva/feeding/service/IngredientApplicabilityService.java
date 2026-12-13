package com.agriva.feeding.service;

import com.agriva.feeding.model.entity.IngredientApplicability;
import com.agriva.feeding.port.ConsumerType;

import java.util.List;
import java.util.UUID;

public interface IngredientApplicabilityService {

    List<IngredientApplicability> findApplicable(List<UUID> ingredientIds,
                                                 ConsumerType consumerType,
                                                 String species,
                                                 String productionType,
                                                 String growthStage);

    boolean isIngredientApplicable(UUID ingredientId, ConsumerType consumerType,
                                   String species, String productionType, String growthStage);
}