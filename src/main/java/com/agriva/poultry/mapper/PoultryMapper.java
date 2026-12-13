package com.agriva.poultry.mapper;

import com.agriva.poultry.model.dto.response.EggRecordResponse;
import com.agriva.poultry.model.dto.response.MortalityRecordResponse;
import com.agriva.poultry.model.dto.response.PoultryBatchResponse;
import com.agriva.poultry.model.dto.response.PoultryHouseResponse;
import com.agriva.poultry.model.dto.response.WeightSampleResponse;
import com.agriva.poultry.model.entity.PoultryBatch;
import com.agriva.poultry.model.entity.PoultryEggRecord;
import com.agriva.poultry.model.entity.PoultryHouse;
import com.agriva.poultry.model.entity.PoultryMortalityRecord;
import com.agriva.poultry.model.entity.PoultryWeightSample;
import com.agriva.poultry.model.enums.PoultryBatchStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class PoultryMapper {

    public PoultryHouseResponse toHouseResponse(PoultryHouse house) {
        return toHouseResponse(house, null);
    }

    public PoultryHouseResponse toHouseResponse(PoultryHouse house,
                                                PoultryHouseResponse.BatchSummary summary) {
        return PoultryHouseResponse.builder()
                .id(house.getId())
                .farmId(house.getFarmId())
                .name(house.getName())
                .location(house.getLocation())
                .capacity(house.getCapacity())
                .active(house.isActive())
                .createdAt(house.getCreatedAt())
                .updatedAt(house.getUpdatedAt())
                .batches(summary)
                .build();
    }

    public PoultryHouseResponse.BatchSummary toBatchSummary(List<PoultryBatch> batches) {
        List<PoultryBatch> active = batches.stream()
                .filter(b -> b.getStatus() == PoultryBatchStatus.ACTIVE)
                .toList();

        if (active.isEmpty()) {
            return PoultryHouseResponse.BatchSummary.builder()
                    .totalCurrentCount(0L)
                    .totalInitialCount(0L)
                    .batchCount(0)
                    .species(List.of())
                    .build();
        }

        long totalCurrent = active.stream()
                .mapToLong(b -> b.getCurrentCount() == null ? 0L : b.getCurrentCount())
                .sum();
        long totalInitial = active.stream()
                .mapToLong(b -> b.getInitialCount() == null ? 0L : b.getInitialCount())
                .sum();

        Map<String, Long> bySpecies = active.stream()
                .collect(Collectors.groupingBy(
                        b -> b.getSpecies().name(),
                        Collectors.summingLong(b -> b.getCurrentCount() == null ? 0L : b.getCurrentCount())));

        List<String> species = bySpecies.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .toList();

        BigDecimal weightedSum = BigDecimal.ZERO;
        long weightedQty = 0L;
        for (PoultryBatch b : active) {
            if (b.getAverageWeightG() != null && b.getCurrentCount() != null
                    && b.getCurrentCount() > 0) {
                weightedSum = weightedSum.add(
                        b.getAverageWeightG().multiply(BigDecimal.valueOf(b.getCurrentCount())));
                weightedQty += b.getCurrentCount();
            }
        }
        BigDecimal avgWeight = weightedQty > 0
                ? weightedSum.divide(BigDecimal.valueOf(weightedQty), 2, RoundingMode.HALF_UP)
                : null;

        String dominantStage = active.stream()
                .filter(b -> b.getGrowthStage() != null && b.getCurrentCount() != null)
                .collect(Collectors.groupingBy(
                        b -> b.getGrowthStage().name(),
                        Collectors.summingLong(b -> b.getCurrentCount() == null ? 0L : b.getCurrentCount())))
                .entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);

        return PoultryHouseResponse.BatchSummary.builder()
                .totalCurrentCount(totalCurrent)
                .totalInitialCount(totalInitial)
                .batchCount(active.size())
                .species(species)
                .averageWeightG(avgWeight)
                .dominantStage(dominantStage)
                .build();
    }

    public PoultryBatchResponse toBatchResponse(PoultryBatch b, String houseName) {
        return PoultryBatchResponse.builder()
                .id(b.getId())
                .farmId(b.getFarmId())
                .houseId(b.getHouseId())
                .houseName(houseName)
                .species(b.getSpecies())
                .customSpeciesName(b.getCustomSpeciesName())
                .productionType(b.getProductionType())
                .sex(b.getSex())
                .growthStage(b.getGrowthStage())
                .batchCode(b.getBatchCode())
                .initialCount(b.getInitialCount())
                .currentCount(b.getCurrentCount())
                .arrivalDate(b.getArrivalDate())
                .averageWeightG(b.getAverageWeightG())
                .initialAvgWeightG(b.getInitialAvgWeightG())
                .status(b.getStatus())
                .createdAt(b.getCreatedAt())
                .updatedAt(b.getUpdatedAt())
                .build();
    }

    public MortalityRecordResponse toMortalityResponse(PoultryMortalityRecord m) {
        return MortalityRecordResponse.builder()
                .id(m.getId())
                .farmId(m.getFarmId())
                .batchId(m.getBatchId())
                .quantity(m.getQuantity())
                .recordedAt(m.getRecordedAt())
                .suspectedCause(m.getSuspectedCause())
                .recordedByUserId(m.getRecordedByUserId())
                .createdAt(m.getCreatedAt())
                .build();
    }

    public WeightSampleResponse toWeightSampleResponse(PoultryWeightSample s) {
        return WeightSampleResponse.builder()
                .id(s.getId())
                .farmId(s.getFarmId())
                .batchId(s.getBatchId())
                .averageWeightG(s.getAverageWeightG())
                .sampleSize(s.getSampleSize())
                .sampledAt(s.getSampledAt())
                .recordedByUserId(s.getRecordedByUserId())
                .createdAt(s.getCreatedAt())
                .build();
    }

    public EggRecordResponse toEggRecordResponse(PoultryEggRecord e) {
        return EggRecordResponse.builder()
                .id(e.getId())
                .farmId(e.getFarmId())
                .batchId(e.getBatchId())
                .eggsCollected(e.getEggsCollected())
                .brokenEggs(e.getBrokenEggs())
                .recordedAt(e.getRecordedAt())
                .recordedByUserId(e.getRecordedByUserId())
                .createdAt(e.getCreatedAt())
                .build();
    }
}