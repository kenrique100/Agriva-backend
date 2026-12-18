package com.agriva.feeding.mapper;

import com.agriva.feeding.model.dto.response.FormulationResponse;
import com.agriva.feeding.model.entity.Formulation;
import com.agriva.feeding.model.entity.FormulationLine;
import com.agriva.shared.currency.CurrencyConversionResult;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class FormulationMapper {

    private final CurrencyConversionService conversionService;

    public FormulationResponse toResponse(Formulation f, List<FormulationLine> lines) {
        return toResponse(f, lines, Currency.XAF);
    }

    public FormulationResponse toResponse(Formulation f, List<FormulationLine> lines, Currency displayCurrency) {
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        CurrencyConversionResult totalConv = conversionService.convert(
                f.getTotalCost(), Currency.XAF, target);

        List<FormulationResponse.Line> lineDtos = lines == null ? List.of() : lines.stream().map(l -> {
            CurrencyConversionResult unitConv = conversionService.convert(
                    l.getUnitCost(), Currency.XAF, target);
            CurrencyConversionResult lineConv = conversionService.convert(
                    l.getLineCost(), Currency.XAF, target);
            return FormulationResponse.Line.builder()
                   .ingredientId(l.getIngredientId())
                   .ingredientName(l.getIngredientName())
                   .quantityInStockUnit(l.getQuantityInStockUnit())
                   .percentage(l.getPercentage())
                   .unitCost(l.getUnitCost())
                   .lineCost(l.getLineCost())
                   .convertedUnitCost(unitConv.convertedAmount())
                   .convertedLineCost(lineConv.convertedAmount())
                   .lineConversionAvailable(unitConv.conversionAvailable()
                                            && lineConv.conversionAvailable())
                   .build();
        }).toList();

        return FormulationResponse.builder()
                .id(f.getId())
                .farmId(f.getFarmId())
                .name(f.getName())
                .targetSpecies(f.getTargetSpecies())
                .mode(f.getMode())
                .targetQuantityKg(f.getTargetQuantityKg())
                .targetCpValue(f.getTargetCpValue())
                .formulaTemplateId(f.getFormulaTemplateId())
                .totalKg(f.getTotalKg())
                .totalCost(f.getTotalCost())
                .algorithmVersion(f.getAlgorithmVersion())
                .nutrientSummary(null)
                .createdAt(f.getCreatedAt())
                .lines(lineDtos)
                .computedCpValue(f.getComputedCpValue())
                .forecastId(f.getForecastId())
                .displayCurrency(target.name())
                .convertedTotalCost(totalConv.convertedAmount())
                .exchangeRate(totalConv.exchangeRate())
                .exchangeRateDate(totalConv.exchangeRateDate())
                .conversionAvailable(totalConv.conversionAvailable())
                .build();
    }
}