package com.agriva.feeding.repository;

import com.agriva.feeding.model.entity.IngredientNutrientProfile;
import com.agriva.feeding.model.enums.NutrientCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface IngredientNutrientProfileRepository
        extends JpaRepository<IngredientNutrientProfile, UUID> {

    List<IngredientNutrientProfile> findByIngredientId(UUID ingredientId);

    List<IngredientNutrientProfile> findByIngredientIdIn(List<UUID> ingredientIds);

    Optional<IngredientNutrientProfile> findByIngredientIdAndNutrientCode(
            UUID ingredientId, NutrientCode nutrientCode);
}