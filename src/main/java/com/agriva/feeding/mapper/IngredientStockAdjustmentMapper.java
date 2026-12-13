package com.agriva.feeding.mapper;

import com.agriva.feeding.model.dto.response.IngredientStockAdjustmentResponse;
import com.agriva.feeding.model.entity.IngredientStockAdjustment;
import org.springframework.stereotype.Component;

@Component
public class IngredientStockAdjustmentMapper {

    public IngredientStockAdjustmentResponse toResponse(IngredientStockAdjustment a) {
        return IngredientStockAdjustmentResponse.builder()
                .id(a.getId())
                .farmId(a.getFarmId())
                .ingredientId(a.getIngredientId())
                .previousQuantity(a.getPreviousQuantity())
                .newQuantity(a.getNewQuantity())
                .delta(a.getDelta())
                .unit(a.getUnit())
                .reason(a.getReason())
                .adjustmentType(a.getAdjustmentType())
                .performedByUserId(a.getPerformedByUserId())
                .performedAt(a.getPerformedAt())
                .build();
    }
}