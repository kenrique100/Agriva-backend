package com.agriva.feeding;

import com.agriva.feeding.model.dto.request.AdjustIngredientStockRequest;
import com.agriva.feeding.model.entity.Ingredient;
import com.agriva.feeding.model.entity.IngredientStock;
import com.agriva.feeding.model.entity.IngredientStockMovement;
import com.agriva.feeding.model.enums.IngredientStockMovementType;
import com.agriva.feeding.model.enums.IngredientUnit;
import com.agriva.feeding.repository.IngredientRepository;
import com.agriva.feeding.repository.IngredientStockLotRepository;
import com.agriva.feeding.repository.IngredientStockMovementRepository;
import com.agriva.feeding.repository.IngredientStockRepository;
import com.agriva.feeding.service.IngredientService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class IngredientStockMovementTypeIT {

    @Autowired private IngredientService ingredientService;
    @Autowired private IngredientRepository ingredientRepository;
    @Autowired private IngredientStockRepository stockRepository;
    @Autowired private IngredientStockMovementRepository movementRepository;
    @Autowired private IngredientStockLotRepository lotRepository;

    private UUID createIngredientWithZeroStock(UUID farmId) {
        Ingredient ingredient = Ingredient.builder()
                .farmId(farmId)
                .name("Test Feed " + UUID.randomUUID())
                .unit(IngredientUnit.KG)
                .costPerUnit(new BigDecimal("1.00"))
                .build();
        Ingredient saved = ingredientRepository.saveAndFlush(ingredient);

        IngredientStock stock = IngredientStock.builder()
                .farmId(farmId)
                .ingredientId(saved.getId())
                .unit(IngredientUnit.KG)
                .quantityOnHand(BigDecimal.ZERO)
                .build();
        stockRepository.saveAndFlush(stock);

        return saved.getId();
    }

    @Test
    void positiveAdjustmentRecordsAdjustmentInMovement() {
        UUID farmId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID ingredientId = createIngredientWithZeroStock(farmId);

        AdjustIngredientStockRequest req = new AdjustIngredientStockRequest();
        req.setQuantityOnHand(new BigDecimal("10"));
        req.setReason("opening count");

        ingredientService.adjustStock(ingredientId, req, farmId, userId);

        List<IngredientStockMovement> movements = movementRepository
                .findByFarmIdAndIngredientIdAndMovementType(
                        farmId, ingredientId, IngredientStockMovementType.ADJUSTMENT_IN);

        assertThat(movements).hasSize(1);
        assertThat(movements.get(0).getQuantity()).isEqualByComparingTo("10");
        assertThat(movements.get(0).getUnit()).isEqualTo(IngredientUnit.KG);

        List<IngredientStockMovement> purchaseMovements = movementRepository
                .findByFarmIdAndIngredientIdAndMovementType(
                        farmId, ingredientId, IngredientStockMovementType.PURCHASE_RECEIPT);
        assertThat(purchaseMovements).isEmpty();

        assertThat(lotRepository.findByFarmIdAndIngredientId(farmId, ingredientId))
                .hasSize(1);
    }

    @Test
    void negativeAdjustmentRecordsAdjustmentOutMovement() {
        UUID farmId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID ingredientId = createIngredientWithZeroStock(farmId);

        AdjustIngredientStockRequest up = new AdjustIngredientStockRequest();
        up.setQuantityOnHand(new BigDecimal("10"));
        up.setReason("initial");
        ingredientService.adjustStock(ingredientId, up, farmId, userId);

        AdjustIngredientStockRequest down = new AdjustIngredientStockRequest();
        down.setQuantityOnHand(new BigDecimal("4"));
        down.setReason("physical count");
        ingredientService.adjustStock(ingredientId, down, farmId, userId);

        List<IngredientStockMovement> outMovements = movementRepository
                .findByFarmIdAndIngredientIdAndMovementType(
                        farmId, ingredientId, IngredientStockMovementType.ADJUSTMENT_OUT);

        assertThat(outMovements).hasSize(1);
        assertThat(outMovements.get(0).getQuantity()).isEqualByComparingTo("6");
    }

    @Test
    void noMovementRecordedWhenQuantityUnchanged() {
        UUID farmId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID ingredientId = createIngredientWithZeroStock(farmId);

        AdjustIngredientStockRequest zero = new AdjustIngredientStockRequest();
        zero.setQuantityOnHand(BigDecimal.ZERO);
        zero.setReason("no-op");
        ingredientService.adjustStock(ingredientId, zero, farmId, userId);

        assertThat(movementRepository.findByFarmIdAndIngredientIdAndMovementType(
                farmId, ingredientId, IngredientStockMovementType.ADJUSTMENT_IN)).isEmpty();
        assertThat(movementRepository.findByFarmIdAndIngredientIdAndMovementType(
                farmId, ingredientId, IngredientStockMovementType.ADJUSTMENT_OUT)).isEmpty();
        assertThat(lotRepository.findByFarmIdAndIngredientId(farmId, ingredientId)).isEmpty();
    }
}