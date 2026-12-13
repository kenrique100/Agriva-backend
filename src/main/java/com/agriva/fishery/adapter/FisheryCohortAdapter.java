package com.agriva.fishery.adapter;

import com.agriva.feeding.port.FisheryCohortPort;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.model.entity.PondStock;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.PondStockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class FisheryCohortAdapter implements FisheryCohortPort {

    private final PondRepository pondRepository;
    private final PondStockRepository stockRepository;

    @Override
    public Optional<CohortSnapshot> pondCohort(UUID farmId, UUID pondId) {
        Optional<Pond> pondOpt = pondRepository.findByIdAndFarmIdLive(pondId, farmId);
        if (pondOpt.isEmpty()) return Optional.empty();
        Pond pond = pondOpt.get();

        List<PondStock> stocks = stockRepository.findByPondId(pondId);
        if (stocks.isEmpty()) {
            return Optional.of(new CohortSnapshot(
                    pond.getId(), pond.getName(), 0L, null, null, null));
        }

        long headcount = stocks.stream()
                .mapToLong(s -> s.getQuantity() == null ? 0L : s.getQuantity())
                .sum();

        BigDecimal weightG = weightedAverageWeight(stocks);
        String dominant = stocks.stream()
                .filter(s -> s.getQuantity() != null && s.getQuantity() > 0)
                .max(Comparator.comparingLong(PondStock::getQuantity))
                .map(PondStock::getSpecies)
                .orElse(null);
        java.time.LocalDate stockedAt = stocks.stream()
                .map(PondStock::getStockedAt)
                .filter(java.util.Objects::nonNull)
                .min(java.util.Comparator.naturalOrder())
                .orElse(null);

        return Optional.of(new CohortSnapshot(
                pond.getId(), pond.getName(), headcount, weightG, dominant, stockedAt));
    }

    private static BigDecimal weightedAverageWeight(List<PondStock> stocks) {
        BigDecimal sum = BigDecimal.ZERO;
        long qty = 0L;
        for (PondStock s : stocks) {
            if (s.getAverageWeightG() != null && s.getQuantity() != null && s.getQuantity() > 0) {
                sum = sum.add(s.getAverageWeightG()
                        .multiply(BigDecimal.valueOf(s.getQuantity())));
                qty += s.getQuantity();
            }
        }
        return qty > 0
                ? sum.divide(BigDecimal.valueOf(qty), 2, RoundingMode.HALF_UP)
                : null;
    }
}