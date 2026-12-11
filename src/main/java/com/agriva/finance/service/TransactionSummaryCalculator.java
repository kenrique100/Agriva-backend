package com.agriva.finance.service;

import com.agriva.finance.repository.ExpenseRepository;
import com.agriva.finance.repository.IncomeRepository;
import com.agriva.finance.repository.InvestmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class TransactionSummaryCalculator {

    private final IncomeRepository incomeRepo;
    private final ExpenseRepository expenseRepo;
    private final InvestmentRepository investmentRepo;

    public Map<UUID, Totals> forTransactions(Collection<UUID> txIds) {
        if (txIds == null || txIds.isEmpty()) return Map.of();
        Map<UUID, BigDecimal> incomes = toMap(incomeRepo.sumAmountByTransactionIdIn(txIds));
        Map<UUID, BigDecimal> expenses = toMap(expenseRepo.sumAmountByTransactionIdIn(txIds));
        Map<UUID, BigDecimal> investments = toMap(investmentRepo.sumAmountByTransactionIdIn(txIds));

        Map<UUID, Totals> out = new HashMap<>();
        for (UUID id : txIds) {
            BigDecimal i = incomes.getOrDefault(id, BigDecimal.ZERO);
            BigDecimal e = expenses.getOrDefault(id, BigDecimal.ZERO);
            BigDecimal v = investments.getOrDefault(id, BigDecimal.ZERO);
            out.put(id, new Totals(i, e, v));
        }
        return out;
    }

    public Totals forTransaction(UUID txId) {
        return forTransactions(java.util.List.of(txId)).getOrDefault(txId, new Totals());
    }

    private static Map<UUID, BigDecimal> toMap(java.util.List<Object[]> rows) {
        Map<UUID, BigDecimal> m = new HashMap<>();
        for (Object[] r : rows) {
            if (r[0] != null && r[1] != null) {
                m.put((UUID) r[0], (BigDecimal) r[1]);
            }
        }
        return m;
    }

    public record Totals(BigDecimal income, BigDecimal expense, BigDecimal investment) {

        public Totals() {
            this(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        public BigDecimal total() {
            return income.add(expense).add(investment);
        }

        public BigDecimal netPosition() {
            return income.subtract(expense).subtract(investment);
        }

        public String primaryType() {
            boolean i = income.signum() > 0;
            boolean e = expense.signum() > 0;
            boolean v = investment.signum() > 0;
            if (i && !e && !v) return "INCOME";
            if (!i && e && !v) return "EXPENSE";
            if (!i && !e && v) return "INVESTMENT";
            return "MIXED";
        }
    }
}