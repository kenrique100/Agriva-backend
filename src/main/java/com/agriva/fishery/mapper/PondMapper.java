package com.agriva.fishery.mapper;

import com.agriva.fishery.model.dto.response.PondResponse;
import com.agriva.fishery.model.dto.response.PondStockResponse;
import com.agriva.fishery.model.dto.response.PondSummaryResponse;
import com.agriva.fishery.model.dto.response.PondTypeInfoResponse;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.model.entity.PondStock;
import com.agriva.fishery.util.StockCalculator;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class PondMapper {

    public PondResponse toResponse(Pond pond) {
        return toResponse(pond, null);
    }

    public PondResponse toResponse(Pond pond, PondResponse.StockSummary stock) {
        return PondResponse.builder()
                .id(pond.getId())
                .farmId(pond.getFarmId())
                .name(pond.getName())
                .pondType(pond.getPondType())
                .pondTypeInfo(PondTypeInfoResponse.from(pond.getPondType()))
                .location(pond.getLocation())
                .surfaceAreaM2(pond.getSurfaceAreaM2())
                .depthM(pond.getDepthM())
                .active(pond.isActive())
                .createdAt(pond.getCreatedAt())
                .updatedAt(pond.getUpdatedAt())
                .version(pond.getVersion())
                .stock(stock)
                .build();
    }

    public PondStockResponse toStockResponse(PondStock stock) {
        return PondStockResponse.builder()
                .id(stock.getId())
                .pondId(stock.getPondId())
                .species(stock.getSpecies())
                .quantity(stock.getQuantity())
                .averageWeightG(stock.getAverageWeightG())
                .stage(stock.getStage())
                .stockedAt(stock.getStockedAt())
                .version(stock.getVersion())
                .biomassKg(StockCalculator.biomassKg(stock.getAverageWeightG(), stock.getQuantity()))
                .build();
    }

    public PondResponse.StockSummary toStockSummary(List<PondStock> stocks) {
        if (stocks == null || stocks.isEmpty()) return null;

        long totalQuantity = stocks.stream()
                .mapToLong(s -> s.getQuantity() == null ? 0L : s.getQuantity())
                .sum();

        Map<String, Long> bySpecies = stocks.stream()
                .collect(Collectors.groupingBy(
                        PondStock::getSpecies,
                        Collectors.summingLong(s -> s.getQuantity() == null ? 0L : s.getQuantity())));

        List<String> species = bySpecies.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .toList();

        String dominantStage = stocks.stream()
                .filter(s -> s.getStage() != null && s.getQuantity() != null)
                .collect(Collectors.groupingBy(
                        PondStock::getStage,
                        Collectors.summingLong(PondStock::getQuantity)))
                .entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);

        return PondResponse.StockSummary.builder()
                .totalQuantity(totalQuantity)
                .species(species)
                .averageWeightG(computeWeightedAvg(stocks))
                .dominantStage(dominantStage)
                .build();
    }

    public PondSummaryResponse toPondSummaryResponse(UUID pondId, List<PondStock> stocks) {
        if (stocks == null || stocks.isEmpty()) {
            return PondSummaryResponse.builder()
                    .pondId(pondId)
                    .totalQuantity(0)
                    .species(Collections.emptyList())
                    .averageWeightG(null)
                    .dominantStage(null)
                    .build();
        }

        PondResponse.StockSummary sum = toStockSummary(stocks);
        return PondSummaryResponse.builder()
                .pondId(pondId)
                .totalQuantity(sum.getTotalQuantity())
                .species(sum.getSpecies())
                .averageWeightG(sum.getAverageWeightG())
                .dominantStage(sum.getDominantStage())
                .build();
    }

    @Nullable
    private static BigDecimal computeWeightedAvg(List<PondStock> stocks) {
        BigDecimal weightedSum = BigDecimal.ZERO;
        long weightedQty = 0L;
        for (PondStock s : stocks) {
            if (s.getAverageWeightG() != null && s.getQuantity() != null && s.getQuantity() > 0) {
                weightedSum = weightedSum.add(
                        s.getAverageWeightG().multiply(BigDecimal.valueOf(s.getQuantity())));
                weightedQty += s.getQuantity();
            }
        }
        return weightedQty > 0
                ? weightedSum.divide(BigDecimal.valueOf(weightedQty), 2, RoundingMode.HALF_UP)
                : null;
    }
}