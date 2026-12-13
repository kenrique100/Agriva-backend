package com.agriva.feeding.repository;

import com.agriva.feeding.model.entity.IngredientApplicability;
import com.agriva.feeding.port.ConsumerType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface IngredientApplicabilityRepository
        extends JpaRepository<IngredientApplicability, UUID> {

    List<IngredientApplicability> findByIngredientId(UUID ingredientId);

    @Query("SELECT a FROM IngredientApplicability a " +
            "WHERE a.ingredientId IN :ingredientIds " +
            "AND a.consumerType = :consumerType " +
            "AND (a.speciesCode IS NULL OR a.speciesCode = :species) " +
            "AND (a.productionType IS NULL OR a.productionType = :productionType) " +
            "AND (a.growthStage IS NULL OR a.growthStage = :growthStage)")
    List<IngredientApplicability> findApplicable(
            @Param("ingredientIds") List<UUID> ingredientIds,
            @Param("consumerType") ConsumerType consumerType,
            @Param("species") String species,
            @Param("productionType") String productionType,
            @Param("growthStage") String growthStage);
}