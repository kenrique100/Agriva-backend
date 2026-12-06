package com.agriva.fishery.service.impl;

import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.repository.FeedingEventRepository;
import com.agriva.fishery.mapper.FisheryOpsMapper;
import com.agriva.fishery.model.dto.response.FisherySummaryResponse;
import com.agriva.fishery.model.entity.GrowthSample;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.model.entity.PondStock;
import com.agriva.fishery.model.entity.Treatment;
import com.agriva.fishery.repository.GrowthSampleRepository;
import com.agriva.fishery.repository.MortalityRecordRepository;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.PondStockRepository;
import com.agriva.fishery.repository.TreatmentRepository;
import com.agriva.fishery.service.FisherySummaryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FisherySummaryServiceImpl implements FisherySummaryService {

    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);

    private final PondRepository pondRepository;
    private final PondStockRepository stockRepository;
    private final GrowthSampleRepository growthSampleRepository;
    private final TreatmentRepository treatmentRepository;
    private final MortalityRecordRepository mortalityRepository;
    private final FeedingEventRepository feedingEventRepository;

    @Value("${agriva.fishery.summary.stale-sample-days:30}")
    private int staleSampleDays;

    @Override
    @Transactional(readOnly = true)
    public FisherySummaryResponse summary(UUID farmId) {
        List<Pond> ponds = pondRepository.findAllByFarmIdAndDeletedAtIsNull(farmId);
        if (ponds.isEmpty()) {
            return FisherySummaryResponse.builder()
                    .pondCount(0).activePondCount(0)
                    .totalFish(0L)
                    .totalBiomassKg(BigDecimal.ZERO)
                    .avgWeightG(null)
                    .mortality30d(0L)
                    .mortalityRate30dPct(BigDecimal.ZERO)
                    .feedKg30d(BigDecimal.ZERO)
                    .pondsInWithdrawal(0)
                    .pondsWithoutRecentSample(0)
                    .perPond(List.of())
                    .build();
        }

        List<UUID> pondIds = ponds.stream().map(Pond::getId).toList();

        // Batched loads: one query per concern, never one per pond.
        Map<UUID, List<PondStock>> stocksByPond = stockRepository.findByPondIdIn(pondIds)
                .stream()
                .collect(Collectors.groupingBy(PondStock::getPondId));

        Map<UUID, GrowthSample> latestSampleByPond = growthSampleRepository
                .findLatestPerPondIn(pondIds)
                .stream()
                .collect(Collectors.toMap(GrowthSample::getPondId, g -> g, (a, b) -> a));

        LocalDate today = LocalDate.now();
        Set<UUID> pondsInWithdrawal = new HashSet<>();
        for (Treatment t : treatmentRepository.findActiveWithdrawalCandidatesByPondIds(pondIds)) {
            LocalDate endsOn = FisheryOpsMapper.computeWithdrawalEndsOn(t);
            if (endsOn == null) continue;
            if (t.getAdministeredAt().isAfter(today)) continue;
            if (!today.isBefore(endsOn)) continue;
            pondsInWithdrawal.add(t.getPondId());
        }

        LocalDate thirtyDaysAgo = today.minusDays(30);
        long mortality30d = mortalityRepository.sumMortalitySince(farmId, thirtyDaysAgo);
        BigDecimal feedKg30d = Optional.ofNullable(
                        feedingEventRepository.sumQuantityKgByFarmInRange(
                                farmId, ConsumerType.FISHERY, thirtyDaysAgo, today))
                .orElse(BigDecimal.ZERO);

        long totalFish = 0L;
        BigDecimal totalBiomassGrams = BigDecimal.ZERO;
        BigDecimal weightedWeightSum = BigDecimal.ZERO;
        long weightedWeightQty = 0L;
        int activePondCount = 0;
        int pondsWithoutRecentSample = 0;
        LocalDate staleThreshold = today.minusDays(staleSampleDays);

        List<FisherySummaryResponse.PondKpi> perPond = new ArrayList<>(ponds.size());

        for (Pond pond : ponds) {
            if (pond.isActive()) activePondCount++;

            List<PondStock> stocks = stocksByPond.getOrDefault(pond.getId(), List.of());
            long pondFish = 0L;
            BigDecimal pondBiomassGrams = BigDecimal.ZERO;
            for (PondStock s : stocks) {
                long qty = s.getQuantity() == null ? 0L : s.getQuantity();
                pondFish += qty;
                if (s.getAverageWeightG() != null && qty > 0L) {
                    BigDecimal lineGrams = s.getAverageWeightG().multiply(BigDecimal.valueOf(qty));
                    pondBiomassGrams = pondBiomassGrams.add(lineGrams);
                    weightedWeightSum = weightedWeightSum.add(lineGrams);
                    weightedWeightQty += qty;
                }
            }

            BigDecimal pondBiomassKg = pondBiomassGrams
                    .divide(THOUSAND, 3, RoundingMode.HALF_UP);

            totalFish += pondFish;
            totalBiomassGrams = totalBiomassGrams.add(pondBiomassGrams);

            GrowthSample latest = latestSampleByPond.get(pond.getId());
            LocalDate lastSampleAt = latest != null ? latest.getSampledAt() : null;
            BigDecimal lastSampleAvgWeightG = latest != null ? latest.getAverageWeightG() : null;

            if (lastSampleAt == null || lastSampleAt.isBefore(staleThreshold)) {
                pondsWithoutRecentSample++;
            }

            perPond.add(FisherySummaryResponse.PondKpi.builder()
                    .pondId(pond.getId())
                    .name(pond.getName())
                    .totalFish(pondFish)
                    .biomassKg(pondBiomassKg)
                    .lastSampleAt(lastSampleAt)
                    .lastSampleAvgWeightG(lastSampleAvgWeightG)
                    .inWithdrawal(pondsInWithdrawal.contains(pond.getId()))
                    .build());
        }

        BigDecimal avgWeightG = weightedWeightQty > 0L
                ? weightedWeightSum.divide(BigDecimal.valueOf(weightedWeightQty), 2, RoundingMode.HALF_UP)
                : null;

        BigDecimal mortalityRatePct = (totalFish + mortality30d) > 0L
                ? BigDecimal.valueOf(mortality30d).multiply(BigDecimal.valueOf(100))
                  .divide(BigDecimal.valueOf(totalFish + mortality30d), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return FisherySummaryResponse.builder()
                .pondCount(ponds.size())
                .activePondCount(activePondCount)
                .totalFish(totalFish)
                .totalBiomassKg(totalBiomassGrams.divide(THOUSAND, 3, RoundingMode.HALF_UP))
                .avgWeightG(avgWeightG)
                .mortality30d(mortality30d)
                .mortalityRate30dPct(mortalityRatePct)
                .feedKg30d(feedKg30d)
                .pondsInWithdrawal(pondsInWithdrawal.size())
                .pondsWithoutRecentSample(pondsWithoutRecentSample)
                .perPond(perPond)
                .build();
    }
}