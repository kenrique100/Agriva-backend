package com.agriva.feeding.service.impl;

import com.agriva.feeding.model.entity.IngredientStockLot;
import com.agriva.feeding.model.entity.IngredientStockMovement;
import com.agriva.feeding.model.enums.IngredientStockMovementType;
import com.agriva.feeding.model.enums.IngredientUnit;
import com.agriva.feeding.repository.IngredientStockLotRepository;
import com.agriva.feeding.repository.IngredientStockMovementRepository;
import com.agriva.feeding.service.IngredientStockLotService;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class IngredientStockLotServiceImpl implements IngredientStockLotService {

    private final IngredientStockLotRepository lotRepo;
    private final IngredientStockMovementRepository movementRepo;

    @Override
    @Transactional
    public IngredientStockLot receiveLot(UUID farmId, UUID ingredientId,
                                         String lotCode, BigDecimal quantity, IngredientUnit unit,
                                         LocalDate expiryDate, String storageLocation,
                                         String supplier, BigDecimal unitCost,
                                         IngredientStockMovementType movementType,
                                         String sourceType, UUID sourceId, UUID userId) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new BusinessException("Lot quantity must be positive");
        }
        IngredientStockLot lot = IngredientStockLot.builder()
                .farmId(farmId).ingredientId(ingredientId).lotCode(lotCode)
                .quantityOnHand(quantity).unit(unit)
                .expiryDate(expiryDate).storageLocation(storageLocation)
                .receivedAt(LocalDateTime.now()).supplier(supplier).unitCost(unitCost)
                .build();
        IngredientStockLot saved = lotRepo.save(lot);
        recordMovement(farmId, ingredientId, saved.getId(), movementType,
                quantity, unit, sourceType, sourceId, userId,
                "Lot received: " + lotCode);
        return saved;
    }

    @Override
    @Transactional
    public void consumeFifo(UUID farmId, UUID ingredientId, BigDecimal quantity,
                            IngredientStockMovementType movementType,
                            String sourceType, UUID sourceId, UUID userId) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new BusinessException("Consume quantity must be positive");
        }
        List<IngredientStockLot> lots = lotRepo.findAllForConsumption(farmId, ingredientId);
        BigDecimal totalAvailable = lots.stream()
                .map(IngredientStockLot::getQuantityOnHand)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalAvailable.compareTo(quantity) < 0) {
            throw new BusinessException(
                    "Insufficient lot stock for ingredient " + ingredientId
                            + ": requested " + quantity.toPlainString()
                            + ", available " + totalAvailable.toPlainString());
        }

        BigDecimal remaining = quantity;
        List<IngredientStockLot> ordered = lots.stream()
                .sorted(Comparator
                        .comparing(IngredientStockLot::getExpiryDate,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(IngredientStockLot::getReceivedAt,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        for (IngredientStockLot lot : ordered) {
            if (remaining.signum() <= 0) break;
            BigDecimal available = lot.getQuantityOnHand();
            BigDecimal take = available.min(remaining);
            lot.setQuantityOnHand(available.subtract(take));
            lotRepo.save(lot);
            recordMovement(farmId, ingredientId, lot.getId(), movementType,
                    take, lot.getUnit(), sourceType, sourceId, userId,
                    "FIFO consumption from lot " + lot.getLotCode());
            remaining = remaining.subtract(take);
        }
    }

    @Override
    @Transactional
    public void bindExpense(UUID lotId, UUID expenseId, String status) {
        if (lotId == null || expenseId == null) return;
        IngredientStockLot lot = lotRepo.findById(lotId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ingredient stock lot not found: " + lotId));
        lot.setPurchaseExpenseId(expenseId);
        lot.setExpenseBookingStatus(status);
        lotRepo.save(lot);
        log.info("Bound expense {} (status={}) to stock lot {}", expenseId, status, lotId);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal onHand(UUID farmId, UUID ingredientId) {
        BigDecimal v = lotRepo.sumOnHandByFarmAndIngredient(farmId, ingredientId);
        return v == null ? BigDecimal.ZERO : v;
    }

    @Override
    @Transactional
    public void recordMovement(UUID farmId, UUID ingredientId, UUID lotId,
                               IngredientStockMovementType type, BigDecimal quantity,
                               IngredientUnit unit, String sourceType, UUID sourceId,
                               UUID userId, String notes) {
        movementRepo.save(IngredientStockMovement.builder()
                .farmId(farmId).ingredientId(ingredientId).lotId(lotId)
                .movementType(type).quantity(quantity).unit(unit)
                .sourceType(sourceType).sourceId(sourceId)
                .performedByUserId(userId).notes(notes)
                .build());
    }
}