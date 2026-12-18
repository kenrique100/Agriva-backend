package com.agriva.dashboard.repository;

import com.agriva.finance.repository.ExpenseRepository;
import com.agriva.finance.repository.IncomeRepository;
import com.agriva.finance.repository.InvestmentRepository;
import com.agriva.shared.models.enums.Currency;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Repository
public class DashboardQueryRepositoryImpl implements DashboardQueryRepository {

    private final IncomeRepository incomeRepo;
    private final ExpenseRepository expenseRepo;
    private final InvestmentRepository investmentRepo;
    private final EntityManager em;

    public DashboardQueryRepositoryImpl(IncomeRepository incomeRepo,
                                        ExpenseRepository expenseRepo,
                                        InvestmentRepository investmentRepo,
                                        EntityManager em) {
        this.incomeRepo = incomeRepo;
        this.expenseRepo = expenseRepo;
        this.investmentRepo = investmentRepo;
        this.em = em;
    }

    @Override
    public Totals totalsForFarm(UUID farmId) {
        return new Totals(
                incomeRepo.countByFarmId(farmId),
                expenseRepo.countByFarmId(farmId),
                investmentRepo.countByFarmId(farmId),
                toCurrencyMap(incomeRepo.sumAmountGroupedByCurrency(farmId)),
                toCurrencyMap(expenseRepo.sumAmountGroupedByCurrency(farmId)),
                toCurrencyMap(investmentRepo.sumAmountGroupedByCurrency(farmId))
        );
    }

    @Override
    public Totals totalsForUser(UUID farmId, UUID userId) {
        return new Totals(
                incomeRepo.countByFarmIdAndCreatedByUserId(farmId, userId),
                expenseRepo.countByFarmIdAndCreatedByUserId(farmId, userId),
                investmentRepo.countByFarmIdAndCreatedByUserId(farmId, userId),
                toCurrencyMap(incomeRepo.sumAmountGroupedByCurrencyAndCreatedByUserId(farmId, userId)),
                toCurrencyMap(expenseRepo.sumAmountGroupedByCurrencyAndCreatedByUserId(farmId, userId)),
                toCurrencyMap(investmentRepo.sumAmountGroupedByCurrencyAndCreatedByUserId(farmId, userId))
        );
    }

    @Override
    public Map<UUID, Totals> totalsByUserForFarm(UUID farmId) {
        Map<UUID, List<Object[]>> incomeByUser = groupByUser(aggregateByUser(
                "SELECT created_by_user_id, currency, COUNT(*), SUM(amount_received) " +
                        "FROM income " +
                        "WHERE farm_id = :farmId AND deleted_at IS NULL " +
                        "  AND created_by_user_id IS NOT NULL " +
                        "GROUP BY created_by_user_id, currency",
                farmId));

        Map<UUID, List<Object[]>> expenseByUser = groupByUser(aggregateByUser(
                "SELECT created_by_user_id, currency, COUNT(*), SUM(amount_paid) " +
                        "FROM expense " +
                        "WHERE farm_id = :farmId AND deleted_at IS NULL " +
                        "  AND created_by_user_id IS NOT NULL " +
                        "GROUP BY created_by_user_id, currency",
                farmId));

        Map<UUID, List<Object[]>> investmentByUser = groupByUser(aggregateByUser(
                "SELECT created_by_user_id, currency, COUNT(*), SUM(amount) " +
                        "FROM investment " +
                        "WHERE farm_id = :farmId AND deleted_at IS NULL " +
                        "  AND created_by_user_id IS NOT NULL " +
                        "GROUP BY created_by_user_id, currency",
                farmId));

        Set<UUID> allUserIds = new HashSet<>();
        allUserIds.addAll(incomeByUser.keySet());
        allUserIds.addAll(expenseByUser.keySet());
        allUserIds.addAll(investmentByUser.keySet());

        Map<UUID, Totals> result = new HashMap<>(allUserIds.size());
        for (UUID userId : allUserIds) {
            result.put(userId, new Totals(
                    sumCounts(incomeByUser.get(userId)),
                    sumCounts(expenseByUser.get(userId)),
                    sumCounts(investmentByUser.get(userId)),
                    toCurrencyMapFromGrouped(incomeByUser.get(userId)),
                    toCurrencyMapFromGrouped(expenseByUser.get(userId)),
                    toCurrencyMapFromGrouped(investmentByUser.get(userId))
            ));
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> aggregateByUser(String sql, UUID farmId) {
        return em.createNativeQuery(sql)
                .setParameter("farmId", farmId)
                .getResultList();
    }

    private static Map<UUID, List<Object[]>> groupByUser(List<Object[]> rows) {
        Map<UUID, List<Object[]>> byUser = new HashMap<>();
        for (Object[] row : rows) {
            UUID userId = toUuid(row[0]);
            if (userId == null) continue;
            String currency = row[1] == null ? null : row[1].toString();
            Object count = row[2];
            Object sum = row[3];
            byUser.computeIfAbsent(userId, k -> new ArrayList<>())
                    .add(new Object[]{currency, count, sum});
        }
        return byUser;
    }

    private static long sumCounts(List<Object[]> rows) {
        if (rows == null) return 0L;
        long total = 0L;
        for (Object[] row : rows) {
            Object c = row[1];
            if (c instanceof Number n) total += n.longValue();
        }
        return total;
    }

    private Map<Currency, BigDecimal> toCurrencyMap(List<Object[]> rows) {
        Map<Currency, BigDecimal> out = new LinkedHashMap<>();
        if (rows == null) return out;
        for (Object[] row : rows) {
            if (row[0] == null) continue;
            Currency currency = Currency.fromCode(row[0].toString()).orElse(null);
            if (currency == null) continue;
            out.merge(currency, toBigDecimal(row[1]), BigDecimal::add);
        }
        return out;
    }

    private Map<Currency, BigDecimal> toCurrencyMapFromGrouped(List<Object[]> rows) {
        Map<Currency, BigDecimal> out = new LinkedHashMap<>();
        if (rows == null) return out;
        for (Object[] row : rows) {
            if (row[0] == null) continue;
            Currency currency = Currency.fromCode(row[0].toString()).orElse(null);
            if (currency == null) continue;
            out.merge(currency, toBigDecimal(row[2]), BigDecimal::add);
        }
        return out;
    }

    private static BigDecimal toBigDecimal(Object v) {
        return switch (v) {
            case BigDecimal bd -> bd;
            case Number n -> new BigDecimal(n.toString());
            case null, default -> BigDecimal.ZERO;
        };
    }

    private static UUID toUuid(Object v) {
        if (v == null) return null;
        if (v instanceof UUID u) return u;
        try {
            return UUID.fromString(v.toString());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}