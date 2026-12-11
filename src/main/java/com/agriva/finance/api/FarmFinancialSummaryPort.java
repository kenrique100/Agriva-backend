package com.agriva.finance.api;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

public interface FarmFinancialSummaryPort {

    FarmTotals getFarmTotals(UUID farmId);

    Map<UUID, UserActivity> getUserActivity(UUID farmId);

    record FarmTotals(
            long incomeCount,
            long expenseCount,
            long investmentCount,
            long transactionCount,
            BigDecimal incomeSum,
            BigDecimal expenseSum,
            BigDecimal investmentSum
    ) {}

    record UserActivity(
            long incomeCount,
            long expenseCount,
            long investmentCount,
            BigDecimal incomeSum,
            BigDecimal expenseSum,
            BigDecimal investmentSum
    ) {}
}