package com.agriva.feeding.utils;

import com.agriva.finance.api.FinancePostingPort;
import com.agriva.feeding.model.dto.request.IngredientStockReplenishRequest;
import com.agriva.feeding.model.entity.Ingredient;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.models.enums.Currency;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Component
public class FeedExpenseHelper {

    public FinancePostingPort.ExpenseCommand buildIngredientPurchaseCommand(
            Ingredient ingredient,
            IngredientStockReplenishRequest request,
            UUID farmId,
            UUID userId,
            UUID stockLotId) {

        BigDecimal unitCost = request.getUnitCostOverride() != null
                ? request.getUnitCostOverride()
                : ingredient.getCostPerUnit();
        if (unitCost == null || unitCost.signum() <= 0) {
            throw new BusinessException(
                    "Cannot book purchase expense: no unit cost on ingredient '"
                            + ingredient.getName() + "' and no override supplied");
        }
        BigDecimal total = unitCost.multiply(request.getQuantity());

        Currency currency = request.getExpenseCurrency() != null
                ? request.getExpenseCurrency()
                : (ingredient.getCurrency() != null ? ingredient.getCurrency() : Currency.XAF);

        String supplier = request.getSupplierOverride() != null
                ? request.getSupplierOverride() : ingredient.getSupplier();

        String reason = request.getExpenseReason() != null && !request.getExpenseReason().isBlank()
                ? request.getExpenseReason()
                : "Ingredient purchase: " + ingredient.getName();

        return new FinancePostingPort.ExpenseCommand(
                farmId, userId, null, reason,
                total, total, currency,
                "FEEDING_INGREDIENT_PURCHASE", stockLotId,
                supplier, LocalDate.now());
    }
}