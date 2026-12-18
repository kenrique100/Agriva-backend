package com.agriva.feeding.mapper;

import com.agriva.feeding.model.dto.response.FarmStoreResponse;
import com.agriva.feeding.model.dto.response.FeedBatchResponse;
import com.agriva.feeding.model.entity.FarmFeedStore;
import com.agriva.feeding.model.entity.FeedBatch;
import com.agriva.shared.currency.CurrencyConversionResult;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class FeedBatchMapper {

    private final CurrencyConversionService conversionService;

    public FeedBatchResponse toResponse(FeedBatch batch, Currency displayCurrency) {
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        Currency source = Currency.XAF;
        CurrencyConversionResult conv = conversionService.convert(
                batch.getCostTotal(), source, target);

        return FeedBatchResponse.builder()
                .id(batch.getId())
                .farmId(batch.getFarmId())
                .formulationId(batch.getFormulationId())
                .forecastId(batch.getForecastId())
                .formulationName(batch.getFormulationName())
                .producedKg(batch.getProducedKg())
                .bagSizeKg(batch.getBagSizeKg())
                .numberOfBags(batch.getNumberOfBags())
                .bulkRemainderKg(batch.getBulkRemainderKg())
                .costTotal(batch.getCostTotal())
                .productionDate(batch.getProductionDate())
                .notes(batch.getNotes())
                .createdByUserId(batch.getCreatedByUserId())
                .createdAt(batch.getCreatedAt())
                .lotCode(batch.getLotCode())
                .remainingQuantityKg(batch.getRemainingQuantityKg())
                .reservedQuantityKg(batch.getReservedQuantityKg())
                .expiryDate(batch.getExpiryDate())
                .qualityStatus(batch.getQualityStatus())
                .storageLocation(batch.getStorageLocation())
                .productionStatus(batch.getProductionStatus())
                .displayCurrency(target.name())
                .convertedCostTotal(conv.convertedAmount())
                .exchangeRate(conv.exchangeRate())
                .exchangeRateDate(conv.exchangeRateDate())
                .conversionAvailable(conv.conversionAvailable())
                .build();
    }

    public FeedBatchResponse toResponse(FeedBatch batch) {
        return toResponse(batch, Currency.XAF);
    }

    public FarmStoreResponse toStoreResponse(UUID farmId, FarmFeedStore store, int bagSizeKg) {
        if (store == null) {
            return FarmStoreResponse.builder()
                    .farmId(farmId)
                    .quantityOnHandKg(BigDecimal.ZERO)
                    .bagSizeKg(BigDecimal.valueOf(bagSizeKg))
                    .fullBags(0)
                    .remainderKg(BigDecimal.ZERO)
                    .build();
        }
        BigDecimal onHand = store.getQuantityOnHandKg() == null
                ? BigDecimal.ZERO : store.getQuantityOnHandKg();
        BigDecimal bag = BigDecimal.valueOf(bagSizeKg);
        int full = onHand.divideToIntegralValue(bag).intValue();
        BigDecimal rem = onHand.subtract(bag.multiply(BigDecimal.valueOf(full)))
                .setScale(4, RoundingMode.HALF_UP);
        return FarmStoreResponse.builder()
                .farmId(farmId)
                .quantityOnHandKg(onHand)
                .bagSizeKg(bag)
                .fullBags(full)
                .remainderKg(rem)
                .lastUpdatedAt(store.getUpdatedAt())
                .version(store.getVersion())
                .build();
    }
}