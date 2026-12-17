package com.agriva.fishery.service.impl;

import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.repository.FeedBatchRepository;
import com.agriva.feeding.repository.FeedingEventRepository;
import com.agriva.fishery.model.dto.response.FisheryEconomicsResponse;
import com.agriva.fishery.model.entity.Harvest;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.repository.FisheryHarvestRepository;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.service.FisheryEconomicsService;
import com.agriva.finance.repository.ExpenseRepository;
import com.agriva.finance.repository.IncomeRepository;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PondNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FisheryEconomicsServiceImpl implements FisheryEconomicsService {

    private static final int SCALE = 4;

    private final PondRepository pondRepository;
    private final FisheryHarvestRepository harvestRepository;
    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;
    private final FeedingEventRepository feedingEventRepository;
    private final FeedBatchRepository feedBatchRepository;

    @Override
    @Transactional(readOnly = true)
    public FisheryEconomicsResponse compute(UUID pondId, UUID farmId,
                                            LocalDate from, LocalDate to) {
        Pond pond = pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));

        if (from == null || to == null) {
            throw new BusinessException("from and to dates are required");
        }
        if (from.isAfter(to)) {
            throw new BusinessException("from must be on or before to");
        }

        FisheryEconomicsResponse.FisheryEconomicsResponseBuilder b =
                FisheryEconomicsResponse.builder()
                        .pondId(pond.getId()).pondName(pond.getName())
                        .from(from).to(to);

        List<Harvest> harvests = harvestRepository
                .findByFarmAndPondInRange(farmId, pondId, from, to, Pageable.unpaged())
                .getContent();
        long harvestedCount = harvests.stream()
                .mapToLong(h -> h.getQuantity() == null ? 0L : h.getQuantity())
                .sum();
        BigDecimal harvestedKg = harvests.stream()
                .map(h -> h.getTotalWeightKg() == null ? BigDecimal.ZERO : h.getTotalWeightKg())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        b.harvestedCount(harvestedCount);
        b.harvestedKg(harvestedKg);

        BigDecimal incomeTotal = Optional.ofNullable(
                        incomeRepository.sumAmountReceivedByFarmAndPondInRange(farmId, pondId, from, to))
                .orElse(BigDecimal.ZERO);
        long incomeRecords = incomeRepository.countByFarmAndPondInRange(farmId, pondId, from, to);
        b.incomeTotal(incomeTotal);
        b.incomeRecords(incomeRecords);

        BigDecimal expenseTotal = Optional.ofNullable(
                        expenseRepository.sumAmountPaidByFarmAndPondInRange(farmId, pondId, from, to))
                .orElse(BigDecimal.ZERO);
        long expenseRecords = expenseRepository.countByFarmAndPondInRange(farmId, pondId, from, to);
        b.expenseTotal(expenseTotal);
        b.expenseRecords(expenseRecords);

        BigDecimal feedKg = Optional.ofNullable(
                        feedingEventRepository.sumQuantityKgInRange(
                                farmId, ConsumerType.FISHERY, pondId, from, to))
                .orElse(BigDecimal.ZERO);
        BigDecimal avgCostPerKg = Optional.ofNullable(
                        feedBatchRepository.averageCostPerKgInRange(farmId, from, to))
                .orElse(BigDecimal.ZERO);
        BigDecimal feedCost = feedKg.multiply(avgCostPerKg).setScale(SCALE, RoundingMode.HALF_UP);
        b.feedKg(feedKg);
        b.feedCost(feedCost);

        String incomeCurrency = incomeRepository
                .findFirstCurrencyForFarmAndPond(farmId, pondId).orElse(null);
        String expenseCurrency = expenseRepository
                .findFirstCurrencyForFarmAndPond(farmId, pondId).orElse(null);
        String reportingCurrency = incomeCurrency != null ? incomeCurrency : expenseCurrency;
        b.currency(reportingCurrency);

        boolean mixed = incomeCurrency != null && expenseCurrency != null
                && !incomeCurrency.equals(expenseCurrency);

        if (mixed) {
            b.mixedCurrency(true);
            b.note("Income and expenses are recorded in different currencies ("
                    + incomeCurrency + " vs " + expenseCurrency
                    + "). Combined profit and cost-per-kg are not computed.");
            log.info("Economics for pond {} is mixed-currency ({} vs {}) — skipping combined totals",
                    pondId, incomeCurrency, expenseCurrency);
            return b.build();
        }

        BigDecimal totalCost = expenseTotal.add(feedCost).setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal profit = incomeTotal.subtract(totalCost).setScale(SCALE, RoundingMode.HALF_UP);
        b.totalCost(totalCost);
        b.profit(profit);

        if (harvestedKg.signum() > 0) {
            b.costPerKgHarvested(totalCost.divide(harvestedKg, SCALE, RoundingMode.HALF_UP));
        }

        if (feedKg.signum() == 0 && harvestedKg.signum() == 0
                && incomeTotal.signum() == 0 && expenseTotal.signum() == 0) {
            b.note("No activity recorded for this pond in the selected range");
        } else if (avgCostPerKg.signum() == 0 && feedKg.signum() > 0) {
            b.note("Feed cost not included: no production batches carry a cost-per-kg in the range");
        }

        log.info("Economics computed for pond {} farm {} ({}..{}): harvest={} kg, "
                        + "income={}, expense={}, feedKg={}, feedCost={}, profit={}",
                pondId, farmId, from, to, harvestedKg,
                incomeTotal, expenseTotal, feedKg, feedCost, profit);
        return b.build();
    }
}