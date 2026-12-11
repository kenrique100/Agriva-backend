package com.agriva.fishery.service.impl;

import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.repository.FeedingEventRepository;
import com.agriva.fishery.model.dto.response.PondFcrResponse;
import com.agriva.fishery.model.entity.PondStock;
import com.agriva.fishery.repository.FisheryHarvestRepository;
import com.agriva.fishery.repository.GrowthSampleRepository;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.PondStockRepository;
import com.agriva.fishery.service.FcrService;
import com.agriva.fishery.service.StockLedgerService;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PondNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service("fisheryFcrService")
@RequiredArgsConstructor
@Slf4j
public class FcrServiceImpl implements FcrService {

    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
    private static final int SCALE = 4;

    private final PondRepository pondRepository;
    private final PondStockRepository stockRepository;
    private final GrowthSampleRepository growthSampleRepository;
    private final FisheryHarvestRepository harvestRepository;
    private final FeedingEventRepository feedingEventRepository;
    private final StockLedgerService stockLedger;

    @Override
    @Transactional(readOnly = true)
    public PondFcrResponse compute(UUID pondId, UUID farmId, LocalDate from, LocalDate to) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));

        if (from == null || to == null) {
            throw new BusinessException("from and to dates are required");
        }
        if (from.isAfter(to)) {
            throw new BusinessException("from must be on or before to");
        }

        PondFcrResponse.PondFcrResponseBuilder b = PondFcrResponse.builder()
                .pondId(pondId).from(from).to(to);

        List<PondStock> stocks = stockRepository.findByPondId(pondId);
        if (stocks.isEmpty()) {
            return b.note("pond has no stock — FCR is undefined").build();
        }

        BigDecimal feedKg = Optional.ofNullable(
                        feedingEventRepository.sumQuantityKgInRange(
                                farmId, ConsumerType.FISHERY, pondId, from, to))
                .orElse(BigDecimal.ZERO);
        b.feedConsumedKg(feedKg);

        BigDecimal harvestedKg = Optional.ofNullable(
                        harvestRepository.sumTotalWeightKgInRange(pondId, from, to))
                .orElse(BigDecimal.ZERO);
        b.harvestedKg(harvestedKg);

        BigDecimal biomassStart = BigDecimal.ZERO;
        BigDecimal biomassEnd = BigDecimal.ZERO;
        boolean complete = true;
        String missingSpecies = null;
        LocalDate startBoundary = from.minusDays(1);

        for (PondStock stock : stocks) {
            String species = stock.getSpecies();

            // Historical balance reconstructed from the movement ledger only,
            // bounded at each reporting edge. Never derived from current stock.
            long qtyStart = stockLedger.balanceAt(pondId, species, startBoundary);
            long qtyEnd = stockLedger.balanceAt(pondId, species, to);

            BigDecimal avgStart = growthSampleRepository
                    .findLatestAverageWeightAtOrBefore(pondId, species, startBoundary)
                    .orElse(null);
            BigDecimal avgEnd = growthSampleRepository
                    .findLatestAverageWeightAtOrBefore(pondId, species, to)
                    .orElse(null);

            if (avgStart == null || avgEnd == null) {
                complete = false;
                if (missingSpecies == null) missingSpecies = species;
                continue;
            }

            biomassStart = biomassStart.add(
                    BigDecimal.valueOf(Math.max(0L, qtyStart))
                            .multiply(avgStart)
                            .divide(THOUSAND, SCALE, RoundingMode.HALF_UP));
            biomassEnd = biomassEnd.add(
                    BigDecimal.valueOf(Math.max(0L, qtyEnd))
                            .multiply(avgEnd)
                            .divide(THOUSAND, SCALE, RoundingMode.HALF_UP));
        }

        if (!complete) {
            return b.note("missing weight sample for species '" + missingSpecies
                    + "' at one or both range boundaries").build();
        }

        b.biomassStartKg(biomassStart);
        b.biomassEndKg(biomassEnd);

        if (feedKg.signum() == 0) {
            return b.note("no feed recorded for this pond in the selected range").build();
        }

        BigDecimal gainKg = biomassEnd.add(harvestedKg).subtract(biomassStart);
        b.weightGainKg(gainKg);

        if (gainKg.signum() <= 0) {
            return b.note("weight gain is zero or negative — check your samples, "
                    + "harvests and feeding records").build();
        }

        BigDecimal fcr = feedKg.divide(gainKg, SCALE, RoundingMode.HALF_UP);
        b.fcr(fcr);
        log.info("FCR computed for pond {} from {} to {}: feed={} kg, "
                        + "gain={} kg, FCR={}",
                pondId, from, to, feedKg, gainKg, fcr);
        return b.build();
    }
}