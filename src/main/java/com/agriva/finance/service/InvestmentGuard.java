package com.agriva.finance.service;

import com.agriva.finance.model.entity.Investment;
import com.agriva.finance.repository.InvestmentRepository;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class InvestmentGuard {

    private final InvestmentRepository investmentRepo;

    public InvestmentGuardResult check(UUID farmId, BigDecimal amountToSpend, Currency currency) {
        Investment active = investmentRepo.findActiveForUpdate(farmId).orElse(null);
        if (active == null) {
            return new InvestmentGuardResult(
                    InvestmentGuardResult.Status.NO_ACTIVE_INVESTMENT,
                    BigDecimal.ZERO,
                    null);
        }

        if (currency != null && active.getCurrency() != currency) {
            return new InvestmentGuardResult(
                    InvestmentGuardResult.Status.CURRENCY_MISMATCH,
                    BigDecimal.ZERO,
                    active.getId());
        }

        BigDecimal spent = investmentRepo.sumExpensesByInvestmentIdOrZero(active.getId());
        BigDecimal remaining = active.getAmount().subtract(spent);

        if (amountToSpend.compareTo(remaining) > 0) {
            return new InvestmentGuardResult(
                    InvestmentGuardResult.Status.LIMIT_EXCEEDED,
                    remaining,
                    active.getId());
        }

        return new InvestmentGuardResult(
                InvestmentGuardResult.Status.SUCCESS,
                remaining.subtract(amountToSpend),
                active.getId());
    }
}