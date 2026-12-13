package com.agriva.poultry.adapter;

import com.agriva.feeding.port.ConsumerSnapshot;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.port.FeedConsumerPort;
import com.agriva.poultry.model.entity.PoultryBatch;
import com.agriva.poultry.model.entity.PoultryHouse;
import com.agriva.poultry.model.enums.PoultryBatchStatus;
import com.agriva.poultry.repository.PoultryBatchRepository;
import com.agriva.poultry.repository.PoultryHouseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "agriva.poultry.enabled", havingValue = "true", matchIfMissing = true)
public class PoultryFeedAdapter implements FeedConsumerPort {

    private static final String EN_DASH = " – ";
    private static final String HYPHEN = " - ";
    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);

    private final PoultryHouseRepository houseRepository;
    private final PoultryBatchRepository batchRepository;

    @Override
    public ConsumerType consumerType() {
        return ConsumerType.POULTRY;
    }

    @Override
    public Optional<ConsumerSnapshot> snapshot(UUID farmId, UUID consumerId) {
        Optional<PoultryBatch> batchOpt = batchRepository.findByIdAndFarmId(consumerId, farmId)
                .filter(b -> b.getStatus() == PoultryBatchStatus.ACTIVE);
        if (batchOpt.isPresent()) {
            return Optional.of(toBatchSnapshot(batchOpt.get()));
        }

        Optional<PoultryHouse> houseOpt = houseRepository
                .findByIdAndFarmIdLive(consumerId, farmId)
                .filter(PoultryHouse::isActive);
        if (houseOpt.isEmpty()) return Optional.empty();

        PoultryHouse house = houseOpt.get();
        List<PoultryBatch> active = batchRepository.findActiveByHouseId(house.getId());

        long headcount = active.stream()
                .mapToLong(b -> b.getCurrentCount() == null ? 0L : b.getCurrentCount())
                .sum();

        return Optional.of(new ConsumerSnapshot(
                house.getId(),
                buildHouseDisplayName(house, active),
                headcount,
                dominantStage(active),
                computeBiomassKg(active),
                null));
    }

    @Override
    public List<ConsumerSnapshot> cohortSnapshots(UUID farmId, UUID houseId) {
        Optional<PoultryHouse> houseOpt = houseRepository
                .findByIdAndFarmIdLive(houseId, farmId)
                .filter(PoultryHouse::isActive);
        if (houseOpt.isEmpty()) return List.of();

        PoultryHouse house = houseOpt.get();
        return batchRepository.findActiveByHouseId(house.getId()).stream()
                .map(b -> toBatchSnapshot(b, house.getName()))
                .toList();
    }

    @Override
    public Optional<UUID> resolveConsumerIdByDisplayName(UUID farmId, String displayName) {
        if (displayName == null || displayName.isBlank()) return Optional.empty();
        String trimmed = displayName.trim();

        Optional<PoultryHouse> exact = houseRepository.findByFarmIdAndNameLive(farmId, trimmed);
        if (exact.isPresent()) return exact.map(PoultryHouse::getId);

        for (String sep : new String[]{EN_DASH, HYPHEN}) {
            int idx = trimmed.indexOf(sep);
            if (idx > 0) {
                String nameOnly = trimmed.substring(0, idx).trim();
                Optional<PoultryHouse> byName =
                        houseRepository.findByFarmIdAndNameLive(farmId, nameOnly);
                if (byName.isPresent()) return byName.map(PoultryHouse::getId);
            }
        }
        log.debug("PoultryFeedAdapter could not resolve displayName='{}' for farm {}",
                displayName, farmId);
        return Optional.empty();
    }

    private ConsumerSnapshot toBatchSnapshot(PoultryBatch batch) {
        String houseName = houseRepository.findById(batch.getHouseId())
                .map(PoultryHouse::getName).orElse(null);
        return toBatchSnapshot(batch, houseName);
    }

    private ConsumerSnapshot toBatchSnapshot(PoultryBatch batch, String houseName) {
        long headcount = batch.getCurrentCount() == null ? 0L : batch.getCurrentCount();
        BigDecimal avgG = batch.getAverageWeightG();
        BigDecimal biomass = (avgG != null && headcount > 0)
                ? avgG.multiply(BigDecimal.valueOf(headcount))
                  .divide(THOUSAND, 4, RoundingMode.HALF_UP)
                : null;
        String stage = batch.getGrowthStage() == null ? null : batch.getGrowthStage().name();
        String species = batch.getSpecies().name();
        String display = (houseName != null ? houseName : "House") + EN_DASH + species
                + " (" + batch.getBatchCode() + ")";
        return new ConsumerSnapshot(batch.getId(), display, headcount, stage, biomass, null);
    }

    private String buildHouseDisplayName(PoultryHouse house, List<PoultryBatch> active) {
        String speciesList = active.stream()
                .collect(Collectors.groupingBy(
                        b -> b.getSpecies().name(),
                        Collectors.summingLong(b -> b.getCurrentCount() == null ? 0L : b.getCurrentCount())))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(", "));

        return speciesList.isEmpty()
                ? house.getName()
                : house.getName() + EN_DASH + speciesList;
    }

    private String dominantStage(List<PoultryBatch> active) {
        return active.stream()
                .filter(b -> b.getGrowthStage() != null && b.getCurrentCount() != null)
                .collect(Collectors.groupingBy(
                        b -> b.getGrowthStage().name(),
                        Collectors.summingLong(b -> b.getCurrentCount() == null ? 0L : b.getCurrentCount())))
                .entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    private BigDecimal computeBiomassKg(List<PoultryBatch> active) {
        BigDecimal total = BigDecimal.ZERO;
        boolean any = false;
        for (PoultryBatch b : active) {
            if (b.getAverageWeightG() != null && b.getCurrentCount() != null && b.getCurrentCount() > 0) {
                total = total.add(b.getAverageWeightG().multiply(BigDecimal.valueOf(b.getCurrentCount())));
                any = true;
            }
        }
        return any ? total.divide(THOUSAND, 4, RoundingMode.HALF_UP) : null;
    }
}