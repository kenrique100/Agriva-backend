package com.agriva.feeding.service.impl;

import com.agriva.feeding.model.entity.IngredientApplicability;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.repository.IngredientApplicabilityRepository;
import com.agriva.feeding.service.IngredientApplicabilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class IngredientApplicabilityServiceImpl implements IngredientApplicabilityService {

    private final IngredientApplicabilityRepository repo;

    @Override
    @Transactional(readOnly = true)
    public List<IngredientApplicability> findApplicable(List<UUID> ingredientIds,
                                                        ConsumerType consumerType,
                                                        String species,
                                                        String productionType,
                                                        String growthStage) {
        if (ingredientIds == null || ingredientIds.isEmpty()) return List.of();
        return repo.findApplicable(ingredientIds, consumerType, species, productionType, growthStage);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isIngredientApplicable(UUID ingredientId, ConsumerType consumerType,
                                          String species, String productionType, String growthStage) {
        return !repo.findApplicable(List.of(ingredientId), consumerType, species, productionType, growthStage)
                .isEmpty();
    }
}