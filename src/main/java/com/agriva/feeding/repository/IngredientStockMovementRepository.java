package com.agriva.feeding.repository;

import com.agriva.feeding.model.entity.IngredientStockMovement;
import com.agriva.feeding.model.enums.IngredientStockMovementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface IngredientStockMovementRepository
        extends JpaRepository<IngredientStockMovement, UUID> {

    Page<IngredientStockMovement> findByFarmIdAndIngredientIdOrderByPerformedAtDesc(
            UUID farmId, UUID ingredientId, Pageable pageable);

    List<IngredientStockMovement> findByFarmIdAndIngredientIdAndMovementType(
            UUID farmId, UUID ingredientId, IngredientStockMovementType movementType);
}