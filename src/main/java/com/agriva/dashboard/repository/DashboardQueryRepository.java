package com.agriva.dashboard.repository;

import com.agriva.shared.models.enums.Currency;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

public interface DashboardQueryRepository {

    Totals totalsForFarm(UUID farmId);

    Totals totalsForUser(UUID farmId, UUID userId);

    Map<UUID, Totals> totalsByUserForFarm(UUID farmId);

    record Totals(
            long incomeCount,
            long expenseCount,
            long investmentCount,
            Map<Currency, BigDecimal> incomeByCurrency,
            Map<Currency, BigDecimal> expenseByCurrency,
            Map<Currency, BigDecimal> investmentByCurrency
    ) {
        public static Totals empty() {
            return new Totals(
                    0, 0, 0,
                    Map.of(),
                    Map.of(),
                    Map.of());
        }

        public boolean hasMixedCurrency() {
            return incomeByCurrency.size() > 1
                    || expenseByCurrency.size() > 1
                    || investmentByCurrency.size() > 1;
        }
    }
}