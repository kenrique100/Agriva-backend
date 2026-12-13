package com.agriva.finance.utils;

import com.agriva.finance.config.FinanceProperties;
import com.agriva.finance.service.InvestmentGuard;
import com.agriva.finance.service.InvestmentGuardResult;
import com.agriva.shared.exception.InvestmentCurrencyMismatchException;
import com.agriva.shared.exception.InvestmentLimitExceededException;
import com.agriva.shared.exception.NoActiveInvestmentException;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class InvestmentAssociationResolver {

    private final InvestmentGuard investmentGuard;
    private final FinanceProperties financeProperties;

    public UUID resolve(UUID farmId, BigDecimal amount, Currency currency) {
        InvestmentGuardResult result = investmentGuard.check(farmId, amount, currency);
        boolean strict = financeProperties.getInvestmentMode() == FinanceProperties.InvestmentMode.STRICT;

        switch (result.status()) {
            case SUCCESS:
                return result.investmentId();
            case NO_ACTIVE_INVESTMENT:
                if (strict) {
                    throw new NoActiveInvestmentException(
                            "No active investment for this farm. Create and activate one first.");
                }
                return null;
            case LIMIT_EXCEEDED:
                if (strict) {
                    throw new InvestmentLimitExceededException(
                            "Investment limit exceeded. Remaining: " + result.remaining());
                }
                return result.investmentId();
            case CURRENCY_MISMATCH:
                if (strict) {
                    throw new InvestmentCurrencyMismatchException(
                            "Expense currency " + currency
                                    + " does not match active investment currency.");
                }
                return result.investmentId();
            default:
                return null;
        }
    }
}