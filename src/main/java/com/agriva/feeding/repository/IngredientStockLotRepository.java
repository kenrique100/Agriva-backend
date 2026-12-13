package com.agriva.feeding.repository;

import com.agriva.feeding.model.entity.IngredientStockLot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface IngredientStockLotRepository
        extends JpaRepository<IngredientStockLot, UUID> {

    List<IngredientStockLot> findByFarmIdAndIngredientId(UUID farmId, UUID ingredientId);

    @Query("SELECT l FROM IngredientStockLot l " +
            "WHERE l.farmId = :farmId AND l.ingredientId = :ingredientId " +
            "AND l.quantityOnHand > 0 " +
            "ORDER BY l.expiryDate ASC NULLS LAST, l.receivedAt ASC NULLS LAST")
    List<IngredientStockLot> findAvailableFifo(
            @Param("farmId") UUID farmId,
            @Param("ingredientId") UUID ingredientId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM IngredientStockLot l " +
            "WHERE l.farmId = :farmId AND l.ingredientId = :ingredientId " +
            "AND l.quantityOnHand > 0")
    List<IngredientStockLot> findAllForConsumption(
            @Param("farmId") UUID farmId,
            @Param("ingredientId") UUID ingredientId);

    @Query("SELECT COALESCE(SUM(l.quantityOnHand), 0) FROM IngredientStockLot l " +
            "WHERE l.farmId = :farmId AND l.ingredientId = :ingredientId")
    java.math.BigDecimal sumOnHandByFarmAndIngredient(
            @Param("farmId") UUID farmId,
            @Param("ingredientId") UUID ingredientId);

    Optional<IngredientStockLot> findByFarmIdAndLotCode(UUID farmId, String lotCode);
}