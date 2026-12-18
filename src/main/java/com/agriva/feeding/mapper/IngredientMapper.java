package com.agriva.feeding.mapper;

import com.agriva.feeding.model.dto.response.IngredientResponse;
import com.agriva.feeding.model.entity.Ingredient;
import com.agriva.feeding.model.entity.IngredientStock;
import com.agriva.shared.currency.CurrencyConversionResult;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class IngredientMapper {

    private final CurrencyConversionService conversionService;

    public IngredientResponse toResponse(Ingredient ingredient, IngredientStock stock, Currency displayCurrency) {
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        Currency source = ingredient.getCurrency() != null ? ingredient.getCurrency() : Currency.XAF;

        BigDecimal qty = stock != null && stock.getQuantityOnHand() != null
                ? stock.getQuantityOnHand() : BigDecimal.ZERO;
        BigDecimal totalCost = ingredient.getCostPerUnit() != null
                ? ingredient.getCostPerUnit().multiply(qty) : null;

        CurrencyConversionResult unitConv = conversionService.convert(
                ingredient.getCostPerUnit(), source, target);
        CurrencyConversionResult totalConv = conversionService.convert(
                totalCost, source, target);

        IngredientResponse.CurrentStock cs = null;
        if (stock != null) {
            cs = IngredientResponse.CurrentStock.builder()
                    .quantityOnHand(stock.getQuantityOnHand())
                    .unit(stock.getUnit())
                    .lastReplenishedAt(stock.getLastReplenishedAt())
                    .version(stock.getVersion())
                    .build();
        }

        return IngredientResponse.builder()
                .id(ingredient.getId())
                .farmId(ingredient.getFarmId())
                .name(ingredient.getName())
                .unit(ingredient.getUnit())
                .costPerUnit(ingredient.getCostPerUnit())
                .currency(ingredient.getCurrency())
                .supplier(ingredient.getSupplier())
                .densityKgPerL(ingredient.getDensityKgPerL())
                .createdAt(ingredient.getCreatedAt())
                .updatedAt(ingredient.getUpdatedAt())
                .currentStock(cs)
                .crudeProteinPct(ingredient.getCrudeProteinPct())
                .totalCost(totalCost)
                .displayCurrency(target.name())
                .convertedCostPerUnit(unitConv.convertedAmount())
                .convertedTotalCost(totalConv.convertedAmount())
                .exchangeRate(unitConv.exchangeRate())
                .exchangeRateDate(unitConv.exchangeRateDate())
                .conversionAvailable(unitConv.conversionAvailable()
                        && totalConv.conversionAvailable())
                .build();
    }

    public IngredientResponse toResponse(Ingredient ingredient, IngredientStock stock) {
        return toResponse(ingredient, stock, Currency.XAF);
    }
}