package com.agriva.fishery.adapter;

import com.agriva.feeding.port.ConsumerSnapshot;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.port.FeedConsumerPort;
import com.agriva.fishery.model.entity.FisheryBatch;
import com.agriva.fishery.model.entity.GrowthSample;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.model.entity.PondStock;
import com.agriva.fishery.repository.FisheryBatchRepository;
import com.agriva.fishery.repository.GrowthSampleRepository;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.PondStockRepository;
import com.agriva.fishery.util.FishStageResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class FisheryFeedAdapter implements FeedConsumerPort {

    private static final String EN_DASH = " – ";
    private static final String HYPHEN = " - ";

    private final PondRepository pondRepository;
    private final PondStockRepository pondStockRepository;
    private final GrowthSampleRepository growthSampleRepository;
    private final FisheryBatchRepository batchRepository;
    private final FishStageResolver stageResolver;

    @Override
    public ConsumerType consumerType() {
        return ConsumerType.FISHERY;
    }

    @Override
    public Optional<ConsumerSnapshot> snapshot(UUID farmId, UUID pondId) {
        Optional<Pond> pondOpt = pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .filter(Pond::isActive);
        if (pondOpt.isEmpty()) return Optional.empty();

        Pond pond = pondOpt.get();
        List<PondStock> stocks = pondStockRepository.findByPondId(pondId);

        long headcount = stocks.stream()
                .mapToLong(s -> s.getQuantity() == null ? 0L : s.getQuantity())
                .sum();

        BigDecimal biomassKg = computeBiomassKg(stocks);
        String displayName = buildDisplayName(pond, stocks);
        String stage = deriveStagePerDominantSpecies(pondId, stocks);

        UUID fisheryBatchId = findSingleLiveBatchId(farmId, pondId);

        return Optional.of(new ConsumerSnapshot(
                pondId, displayName, headcount, stage, biomassKg, fisheryBatchId));
    }

    @Override
    public Optional<UUID> resolveConsumerIdByDisplayName(UUID farmId, String displayName) {
        if (displayName == null || displayName.isBlank()) return Optional.empty();
        String trimmed = displayName.trim();

        Optional<Pond> exact = pondRepository.findByFarmIdAndNameLive(farmId, trimmed);
        if (exact.isPresent()) return exact.map(Pond::getId);

        for (String sep : new String[]{EN_DASH, HYPHEN}) {
            int idx = trimmed.indexOf(sep);
            if (idx > 0) {
                String nameOnly = trimmed.substring(0, idx).trim();
                Optional<Pond> byName = pondRepository.findByFarmIdAndNameLive(farmId, nameOnly);
                if (byName.isPresent()) return byName.map(Pond::getId);
            }
        }
        log.debug("FisheryFeedAdapter could not resolve displayName='{}' for farm {}",
                displayName, farmId);
        return Optional.empty();
    }

    private String deriveStagePerDominantSpecies(UUID pondId, List<PondStock> stocks) {
        if (stocks.isEmpty()) return null;

        String dominantSpecies = stocks.stream()
                .filter(s -> s.getQuantity() != null && s.getQuantity() > 0)
                .max(Comparator.comparingLong(PondStock::getQuantity))
                .map(PondStock::getSpecies)
                .orElse(null);
        if (dominantSpecies == null) return null;

        Optional<GrowthSample> latest = growthSampleRepository
                .findLatestByPondIdAndSpecies(pondId, dominantSpecies, Pageable.ofSize(1))
                .stream().findFirst();

        if (latest.isPresent() && latest.get().getAverageWeightG() != null) {
            String stage = stageResolver.resolve(latest.get().getAverageWeightG());
            if (stage != null) return stage;
        }

        // Fall back: dominant PondStock.stage among the dominant species.
        return stocks.stream()
                .filter(s -> dominantSpecies.equalsIgnoreCase(s.getSpecies()))
                .filter(s -> s.getStage() != null && s.getQuantity() != null)
                .collect(Collectors.groupingBy(
                        PondStock::getStage,
                        Collectors.summingLong(PondStock::getQuantity)))
                .entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    private BigDecimal computeBiomassKg(List<PondStock> stocks) {
        BigDecimal totalGrams = BigDecimal.ZERO;
        boolean anyWeight = false;
        for (PondStock s : stocks) {
            if (s.getAverageWeightG() != null
                    && s.getQuantity() != null && s.getQuantity() > 0) {
                totalGrams = totalGrams.add(
                        s.getAverageWeightG().multiply(BigDecimal.valueOf(s.getQuantity())));
                anyWeight = true;
            }
        }
        if (!anyWeight) return null;
        return totalGrams.divide(BigDecimal.valueOf(1000), 4, RoundingMode.HALF_UP);
    }

    private UUID findSingleLiveBatchId(UUID farmId, UUID pondId) {
        List<FisheryBatch> active = batchRepository.findAllByPondId(farmId, pondId).stream()
                .filter(FisheryBatch::isActive)
                .toList();
        return active.size() == 1 ? active.getFirst().getId() : null;
    }

    private String buildDisplayName(Pond pond, List<PondStock> stocks) {
        String speciesList = stocks.stream()
                .collect(Collectors.groupingBy(
                        PondStock::getSpecies,
                        Collectors.summingLong(s -> s.getQuantity() == null ? 0L : s.getQuantity())))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(", "));

        return speciesList.isEmpty()
                ? pond.getName()
                : pond.getName() + EN_DASH + speciesList;
    }
}