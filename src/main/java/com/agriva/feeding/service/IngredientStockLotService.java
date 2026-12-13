package com.agriva.feeding.service;

import com.agriva.feeding.model.entity.IngredientStockLot;
import com.agriva.feeding.model.enums.IngredientStockMovementType;
import com.agriva.feeding.model.enums.IngredientUnit;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public interface IngredientStockLotService {

    IngredientStockLot receiveLot(UUID farmId, UUID ingredientId,
                                  String lotCode, BigDecimal quantity, IngredientUnit unit,
                                  LocalDate expiryDate, String storageLocation,
                                  String supplier, BigDecimal unitCost,
                                  IngredientStockMovementType movementType,
                                  String sourceType, UUID sourceId, UUID userId);

    default IngredientStockLot receiveLot(UUID farmId, UUID ingredientId,
                                          String lotCode, BigDecimal quantity, IngredientUnit unit,
                                          LocalDate expiryDate, String storageLocation,
                                          String supplier, BigDecimal unitCost,
                                          String sourceType, UUID sourceId, UUID userId) {
        return receiveLot(farmId, ingredientId, lotCode, quantity, unit,
                expiryDate, storageLocation, supplier, unitCost,
                IngredientStockMovementType.PURCHASE_RECEIPT,
                sourceType, sourceId, userId);
    }

    void consumeFifo(UUID farmId, UUID ingredientId, BigDecimal quantity,
                     IngredientStockMovementType movementType,
                     String sourceType, UUID sourceId, UUID userId);

    default void consumeFifo(UUID farmId, UUID ingredientId, BigDecimal quantity,
                             String sourceType, UUID sourceId, UUID userId) {
        consumeFifo(farmId, ingredientId, quantity,
                IngredientStockMovementType.PRODUCTION_CONSUMPTION,
                sourceType, sourceId, userId);
    }

    void bindExpense(UUID lotId, UUID expenseId, String status);

    BigDecimal onHand(UUID farmId, UUID ingredientId);

    void recordMovement(UUID farmId, UUID ingredientId, UUID lotId,
                        IngredientStockMovementType type, BigDecimal quantity,
                        IngredientUnit unit, String sourceType, UUID sourceId,
                        UUID userId, String notes);
}