package com.agriva.finance.service;

import com.agriva.finance.model.entity.Investment;
import com.agriva.finance.repository.InvestmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class InvestmentGuard {

    private final InvestmentRepository investmentRepo;

    public InvestmentGuardResult check(UUID farmId, BigDecimal amountToSpend) {
        var activeOpt = investmentRepo.findActiveForUpdate(farmId);
        if (activeOpt.isEmpty()) {
            return new InvestmentGuardResult(InvestmentGuardResult.Status.NO_ACTIVE_INVESTMENT, BigDecimal.ZERO);
        }

        Investment active = activeOpt.get();
        BigDecimal spent = investmentRepo.sumExpensesByInvestmentIdOrZero(active.getId());
        BigDecimal remaining = active.getAmount().subtract(spent);

        if (amountToSpend.compareTo(remaining) > 0) {
            return new InvestmentGuardResult(InvestmentGuardResult.Status.LIMIT_EXCEEDED, remaining);
        }

        return new InvestmentGuardResult(InvestmentGuardResult.Status.SUCCESS, remaining.subtract(amountToSpend));
    }
}