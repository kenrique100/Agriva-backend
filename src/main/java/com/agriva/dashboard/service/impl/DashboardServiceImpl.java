package com.agriva.dashboard.service.impl;

import com.agriva.dashboard.model.DashboardProductivityResponse;
import com.agriva.dashboard.model.DashboardResponse;
import com.agriva.dashboard.repository.DashboardQueryRepository;
import com.agriva.dashboard.service.DashboardService;
import com.agriva.farming.model.entity.Farm;
import com.agriva.farming.repository.FarmRepository;
import com.agriva.finance.model.entity.Expense;
import com.agriva.finance.model.entity.Income;
import com.agriva.finance.model.entity.Investment;
import com.agriva.finance.model.entity.Transaction;
import com.agriva.finance.repository.ExpenseRepository;
import com.agriva.finance.repository.IncomeRepository;
import com.agriva.finance.repository.InvestmentRepository;
import com.agriva.finance.repository.TransactionRepository;
import com.agriva.identity.models.entity.User;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.personnel.models.entity.Personnel;
import com.agriva.personnel.repository.PersonnelRepository;
import com.agriva.shared.currency.CurrencyConversionResult;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.security.RoleConstants;
import com.agriva.task.model.entity.Task;
import com.agriva.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintWriter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardServiceImpl implements DashboardService {

    private static final int DASHBOARD_TX_LIMIT = 10;

    private final DashboardQueryRepository dashboardQueryRepo;
    private final FarmRepository farmRepository;
    private final AuthRepository authRepository;
    private final IncomeRepository incomeRepo;
    private final ExpenseRepository expenseRepo;
    private final InvestmentRepository investmentRepo;
    private final TransactionRepository txRepo;
    private final PersonnelRepository personnelRepository;
    private final TaskRepository taskRepository;
    private final CurrencyConversionService conversionService;

    @Override
    @Transactional(readOnly = true)
    public DashboardResponse personalDashboard(UUID userId, UUID farmId, String role, Currency displayCurrency) {
        User user = userId != null ? authRepository.findByIdLive(userId).orElse(null) : null;
        String effectiveRole = user != null ? user.getRole() : role;
        boolean canSeeInvestments = isMasterOrAdmin(effectiveRole);
        Currency targetCurrency = resolveTarget(displayCurrency, userId);

        String farmName = farmId != null
                ? farmRepository.findByIdLive(farmId).map(Farm::getName).orElse(null)
                : null;

        DashboardQueryRepository.Totals personal = userId != null && farmId != null
                ? dashboardQueryRepo.totalsForUser(farmId, userId)
                : DashboardQueryRepository.Totals.empty();

        DashboardQueryRepository.Totals farm = farmId != null
                ? dashboardQueryRepo.totalsForFarm(farmId)
                : DashboardQueryRepository.Totals.empty();

        List<DashboardResponse.TransactionSummary> txSummaries =
                buildTransactionSummaries(farmId, canSeeInvestments, targetCurrency);

        return DashboardResponse.builder()
                .farmId(farmId)
                .farmName(farmName)
                .userId(userId)
                .username(user != null ? user.getUsername() : null)
                .role(effectiveRole)
                .personal(toTotals(personal, canSeeInvestments, targetCurrency))
                .farm(toTotals(farm, canSeeInvestments, targetCurrency))
                .users(List.of())
                .transactions(txSummaries)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardResponse farmDashboard(UUID farmId, UUID requesterUserId, Currency displayCurrency) {
        User requester = requesterUserId != null
                ? authRepository.findByIdLive(requesterUserId).orElse(null)
                : null;

        String role = requester != null ? requester.getRole() : RoleConstants.MASTER;
        boolean canSeeInvestments = isMasterOrAdmin(role);
        Currency targetCurrency = resolveTarget(displayCurrency, requesterUserId);

        String farmName = farmRepository.findByIdLive(farmId)
                .map(Farm::getName).orElse(null);

        DashboardQueryRepository.Totals farmTotals = dashboardQueryRepo.totalsForFarm(farmId);
        Map<UUID, DashboardQueryRepository.Totals> totalsByUser =
                dashboardQueryRepo.totalsByUserForFarm(farmId);

        List<User> farmUsers = authRepository.findByFarmIdLive(farmId).stream()
                .filter(u -> !RoleConstants.MASTER.equals(u.getRole()))
                .toList();

        List<DashboardResponse.UserActivity> userActivities = farmUsers.stream()
                .map(u -> {
                    DashboardQueryRepository.Totals userTotals =
                            totalsByUser.getOrDefault(u.getId(),
                                    DashboardQueryRepository.Totals.empty());
                    DashboardResponse.Totals convertedTotals =
                            toTotals(userTotals, canSeeInvestments, targetCurrency);
                    return DashboardResponse.UserActivity.builder()
                            .userId(u.getId())
                            .email(u.getEmail())
                            .username(u.getUsername())
                            .role(u.getRole())
                            .activitySummary(convertedTotals)
                            .displayCurrency(targetCurrency.name())
                            .conversionAvailable(convertedTotals.getConversionAvailable())
                            .build();
                })
                .toList();

        List<DashboardResponse.TransactionSummary> txSummaries =
                buildTransactionSummaries(farmId, canSeeInvestments, targetCurrency);

        return DashboardResponse.builder()
                .farmId(farmId)
                .farmName(farmName)
                .userId(requesterUserId)
                .username(requester != null ? requester.getUsername() : null)
                .role(role)
                .personal(toTotals(DashboardQueryRepository.Totals.empty(), canSeeInvestments, targetCurrency))
                .farm(toTotals(farmTotals, canSeeInvestments, targetCurrency))
                .users(userActivities)
                .transactions(txSummaries)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardProductivityResponse productivity(UUID userId, UUID farmId, String role) {
        boolean isMaster = isMasterOrAdmin(role);
        List<DashboardProductivityResponse.UserProductivity> rows = new ArrayList<>();

        if (isMaster) {
            Map<UUID, double[]> aggregates = new HashMap<>();
            for (Object[] r : taskRepository.aggregateProductivityByFarm(farmId)) {
                UUID pid = (UUID) r[0];
                aggregates.put(pid, new double[]{
                        ((Number) r[1]).doubleValue(),
                        ((Number) r[2]).doubleValue()
                });
            }
            for (Personnel p : personnelRepository
                    .findStaffByFarmIdLive(farmId, Pageable.unpaged()).getContent()) {
                double[] a = aggregates.getOrDefault(p.getId(), new double[]{0, 0});
                rows.add(toProductivity(p, a[0], a[1]));
            }
        } else {
            personnelRepository.findByUserIdLive(userId).ifPresent(p -> {
                List<Task> tasks = taskRepository
                        .findByPersonnelIdAndIsValidatedLive(p.getId(), true);
                double hours = tasks.stream()
                        .mapToDouble(t -> t.getActualHours() != null ? t.getActualHours() : 0.0)
                        .sum();
                double expected = tasks.stream()
                        .mapToDouble(t -> t.getExpectedHours() != null ? t.getExpectedHours() : 0)
                        .sum();
                rows.add(toProductivity(p, hours, expected));
            });
        }
        return DashboardProductivityResponse.builder().users(rows).build();
    }

    @Override
    @Transactional(readOnly = true)
    public void exportFarmToCsv(UUID farmId, PrintWriter writer, Currency displayCurrency) {
        DashboardResponse dashboard = farmDashboard(farmId, null, displayCurrency);

        writer.println("AGRIVA FARM EXPORT");
        writer.println("Farm Name," + escapeCsv(dashboard.getFarmName()));
        writer.println("Display Currency," + (dashboard.getFarm() != null
                ? dashboard.getFarm().getDisplayCurrency() : ""));
        writer.println("Export Date," + java.time.LocalDateTime.now());
        writer.println();

        if (dashboard.getFarm() != null) {
            writer.println("FARM TOTALS");
            writer.println("Total Transactions,Total Incomes,Total Expenses,Total Investments,"
                    + "Total Income,Total Expense,Total Investment,Net Position,"
                    + "Converted Total Income,Converted Total Expense,Converted Total Investment,Converted Net Position");
            DashboardResponse.Totals t = dashboard.getFarm();
            writer.printf("%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s%n",
                    csvValue(t.getTotalTransactions()),
                    csvValue(t.getTotalIncomes()),
                    csvValue(t.getTotalExpenses()),
                    csvValue(t.getTotalInvestments()),
                    csvValue(t.getTotalIncome()),
                    csvValue(t.getTotalExpense()),
                    csvValue(t.getTotalInvestment()),
                    csvValue(t.getNetPosition()),
                    csvValue(t.getConvertedTotalIncome()),
                    csvValue(t.getConvertedTotalExpense()),
                    csvValue(t.getConvertedTotalInvestment()),
                    csvValue(t.getConvertedNetPosition()));
            writer.println();
        }

        writer.println("RECENT TRANSACTIONS");
        writer.println("Reference,Date,Status,Recorded By,Income,Expense,Investment,"
                + "Net Position,Notes,Converted Income,Converted Expense,Converted Investment,Converted Net Position");
        if (dashboard.getTransactions() != null) {
            for (DashboardResponse.TransactionSummary tx : dashboard.getTransactions()) {
                writer.printf("%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s%n",
                        escapeCsv(tx.getTransactionRef()),
                        csvValue(tx.getOccurredAt()),
                        csvValue(tx.getStatus()),
                        escapeCsv(tx.getRecordedByUsername()),
                        csvValue(tx.getIncome()),
                        csvValue(tx.getExpense()),
                        csvValue(tx.getInvestment()),
                        csvValue(tx.getNetPosition()),
                        escapeCsv(tx.getNotes()),
                        csvValue(tx.getConvertedIncome()),
                        csvValue(tx.getConvertedExpense()),
                        csvValue(tx.getConvertedInvestment()),
                        csvValue(tx.getConvertedNetPosition()));
            }
        }
    }

    private Currency resolveTarget(Currency requested, UUID userId) {
        if (requested != null) return requested;
        return conversionService.getPreferredCurrency(userId);
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private static String csvValue(Object v) {
        if (v == null) return "";
        if (v instanceof BigDecimal bd) return bd.toPlainString();
        return v.toString();
    }

    private DashboardProductivityResponse.UserProductivity toProductivity(
            Personnel p, double hours, double expected) {
        double pct = expected > 0 ? (hours / expected) * 100.0 : 0.0;
        return DashboardProductivityResponse.UserProductivity.builder()
                .personnelId(p.getId())
                .name(p.getName())
                .department(p.getDepartment() != null ? p.getDepartment().name() : null)
                .totalHoursWorked(hours)
                .expectedHours(expected)
                .workingDays(p.getWorkingDaysCount() == null ? 0 : p.getWorkingDaysCount())
                .productivityPercentage(pct)
                .build();
    }

    private List<DashboardResponse.TransactionSummary> buildTransactionSummaries(
            UUID farmId, boolean canSeeInvestments, Currency displayCurrency) {

        if (farmId == null) return List.of();

        List<Transaction> transactions = txRepo.findByFarmIdLive(
                        farmId,
                        PageRequest.of(0, DASHBOARD_TX_LIMIT,
                                Sort.by(Sort.Direction.DESC, "occurredAt")))
                .getContent();

        if (transactions.isEmpty()) return List.of();

        List<UUID> txIds = transactions.stream().map(Transaction::getId).toList();

        Map<UUID, List<Income>> incomesByTx = incomeRepo.findByTransactionIdInLive(txIds)
                .stream().collect(Collectors.groupingBy(Income::getTransactionId));

        Map<UUID, List<Expense>> expensesByTx = expenseRepo.findByTransactionIdInLive(txIds)
                .stream().collect(Collectors.groupingBy(Expense::getTransactionId));

        Map<UUID, List<Investment>> investmentsByTx = canSeeInvestments
                ? investmentRepo.findByTransactionIdInLive(txIds)
                  .stream().collect(Collectors.groupingBy(Investment::getTransactionId))
                : Map.of();

        Set<UUID> creatorIds = new HashSet<>();
        incomesByTx.values().forEach(list -> list.forEach(i -> {
            if (i.getCreatedByUserId() != null) creatorIds.add(i.getCreatedByUserId());
        }));
        expensesByTx.values().forEach(list -> list.forEach(e -> {
            if (e.getCreatedByUserId() != null) creatorIds.add(e.getCreatedByUserId());
        }));
        investmentsByTx.values().forEach(list -> list.forEach(v -> {
            if (v.getCreatedByUserId() != null) creatorIds.add(v.getCreatedByUserId());
        }));
        transactions.forEach(tx -> {
            if (tx.getCreatedByUserId() != null) creatorIds.add(tx.getCreatedByUserId());
        });

        Map<UUID, User> userById = creatorIds.isEmpty()
                ? Map.of()
                : authRepository.findAllById(creatorIds).stream()
                  .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        List<DashboardResponse.TransactionSummary> out = new ArrayList<>(transactions.size());
        for (Transaction tx : transactions) {
            List<Income> incomes = incomesByTx.getOrDefault(tx.getId(), List.of());
            List<Expense> expenses = expensesByTx.getOrDefault(tx.getId(), List.of());
            List<Investment> investments = investmentsByTx.getOrDefault(tx.getId(), List.of());

            BigDecimal totalIncome = incomes.stream()
                    .map(Income::getAmountReceived)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalExpense = expenses.stream()
                    .map(Expense::getAmountPaid)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalInvestment = canSeeInvestments
                    ? investments.stream()
                      .map(Investment::getAmount)
                      .filter(Objects::nonNull)
                      .reduce(BigDecimal.ZERO, BigDecimal::add)
                    : null;

            BigDecimal netPosition = canSeeInvestments
                    ? totalIncome.subtract(totalExpense).subtract(totalInvestment)
                    : null;

            List<DashboardResponse.IncomeLine> incomeLines = incomes.stream()
                    .map(i -> {
                        CurrencyConversionResult conv = conversionService.convert(
                                i.getAmountReceived(), i.getCurrency(), displayCurrency);
                        return DashboardResponse.IncomeLine.builder()
                                .id(i.getId())
                                .amount(i.getAmountReceived())
                                .currency(i.getCurrency().name())
                                .reason(i.getReason())
                                .category(i.getCategory().name())
                                .incomeDate(i.getIncomeDate())
                                .createdByUserId(i.getCreatedByUserId())
                                .createdByUsername(usernameOrNull(i.getCreatedByUserId(), userById))
                                .displayCurrency(displayCurrency.name())
                                .convertedAmount(conv.convertedAmount())
                                .exchangeRate(conv.exchangeRate())
                                .exchangeRateDate(conv.exchangeRateDate())
                                .conversionAvailable(conv.conversionAvailable())
                                .build();
                    })
                    .toList();

            List<DashboardResponse.ExpenseLine> expenseLines = expenses.stream()
                    .map(e -> {
                        CurrencyConversionResult conv = conversionService.convert(
                                e.getAmountPaid(), e.getCurrency(), displayCurrency);
                        return DashboardResponse.ExpenseLine.builder()
                                .id(e.getId())
                                .amount(e.getAmountPaid())
                                .currency(e.getCurrency().name())
                                .reason(e.getReason())
                                .category(e.getCategory().name())
                                .expenseDate(e.getExpenseDate())
                                .createdByUserId(e.getCreatedByUserId())
                                .createdByUsername(usernameOrNull(e.getCreatedByUserId(), userById))
                                .displayCurrency(displayCurrency.name())
                                .convertedAmount(conv.convertedAmount())
                                .exchangeRate(conv.exchangeRate())
                                .exchangeRateDate(conv.exchangeRateDate())
                                .conversionAvailable(conv.conversionAvailable())
                                .build();
                    })
                    .toList();

            List<DashboardResponse.InvestmentLine> investmentLines = canSeeInvestments
                    ? investments.stream()
                      .map(v -> {
                          CurrencyConversionResult conv = conversionService.convert(
                                  v.getAmount(), v.getCurrency(), displayCurrency);
                          return DashboardResponse.InvestmentLine.builder()
                                 .id(v.getId())
                                 .amount(v.getAmount())
                                 .currency(v.getCurrency().name())
                                 .investorName(v.getInvestorName())
                                 .type(v.getType())
                                 .description(v.getDescription())
                                 .investmentDate(v.getInvestmentDate())
                                 .createdByUserId(v.getCreatedByUserId())
                                 .createdByUsername(usernameOrNull(v.getCreatedByUserId(), userById))
                                 .displayCurrency(displayCurrency.name())
                                 .convertedAmount(conv.convertedAmount())
                                 .exchangeRate(conv.exchangeRate())
                                 .exchangeRateDate(conv.exchangeRateDate())
                                 .conversionAvailable(conv.conversionAvailable())
                                 .build();
                      })
                      .toList()
                    : List.of();

            ConversionAggregate incomeAgg = aggregateLines(incomeLines);
            ConversionAggregate expenseAgg = aggregateLines(expenseLines);
            ConversionAggregate investmentAgg = aggregateLines(investmentLines);

            User txCreator = tx.getCreatedByUserId() == null
                    ? null : userById.get(tx.getCreatedByUserId());

            out.add(DashboardResponse.TransactionSummary.builder()
                    .id(tx.getId())
                    .transactionRef(tx.getTransactionRef())
                    .occurredAt(tx.getOccurredAt())
                    .status(tx.getStatus().name())
                    .notes(tx.getNotes())
                    .recordedByUserId(tx.getCreatedByUserId())
                    .recordedByUsername(usernameOrNull(tx.getCreatedByUserId(), userById))
                    .recordedByRole(txCreator == null ? null : txCreator.getRole())
                    .income(totalIncome)
                    .expense(totalExpense)
                    .investment(totalInvestment)
                    .netPosition(netPosition)
                    .incomeCount(incomes.size())
                    .expenseCount(expenses.size())
                    .investmentCount(canSeeInvestments ? investments.size() : null)
                    .displayCurrency(displayCurrency.name())
                    .convertedIncome(incomeAgg.total())
                    .convertedExpense(expenseAgg.total())
                    .convertedInvestment(canSeeInvestments ? investmentAgg.total() : null)
                    .convertedNetPosition(canSeeInvestments
                            ? computeConvertedNet(incomeAgg, expenseAgg, investmentAgg)
                            : null)
                    .exchangeRateDate(latestDate(incomeAgg, expenseAgg, investmentAgg))
                    .conversionAvailable(incomeAgg.available() && expenseAgg.available()
                            && (!canSeeInvestments || investmentAgg.available()))
                    .incomeLines(incomeLines)
                    .expenseLines(expenseLines)
                    .investmentLines(investmentLines)
                    .build());
        }
        return out;
    }

    private static class ConversionAggregate {
        private BigDecimal total = BigDecimal.ZERO;
        private boolean available = true;

        void add(BigDecimal converted, Boolean convAvailable) {
            if (Boolean.TRUE.equals(convAvailable) && converted != null) {
                total = total.add(converted);
            } else {
                available = false;
            }
        }

        BigDecimal total() {
            return available ? total : null;
        }

        boolean available() {
            return available;
        }
    }

    private static ConversionAggregate aggregateLines(List<?> lines) {
        ConversionAggregate agg = new ConversionAggregate();
        for (Object line : lines) {
            if (line instanceof DashboardResponse.IncomeLine l) {
                agg.add(l.getConvertedAmount(), l.getConversionAvailable());
            } else if (line instanceof DashboardResponse.ExpenseLine l) {
                agg.add(l.getConvertedAmount(), l.getConversionAvailable());
            } else if (line instanceof DashboardResponse.InvestmentLine l) {
                agg.add(l.getConvertedAmount(), l.getConversionAvailable());
            }
        }
        return agg;
    }

    private static BigDecimal computeConvertedNet(ConversionAggregate income,
                                                  ConversionAggregate expense,
                                                  ConversionAggregate investment) {
        if (!income.available() || !expense.available() || !investment.available()) {
            return null;
        }
        return income.total().subtract(expense.total()).subtract(investment.total());
    }

    private static LocalDate latestDate(ConversionAggregate... aggs) {
        return null;
    }

    private DashboardResponse.Totals toTotals(DashboardQueryRepository.Totals src,
                                              boolean canSeeInvestments,
                                              Currency displayCurrency) {
        if (src == null) return null;

        boolean mixed = src.hasMixedCurrency();

        BigDecimal totalIncome = singleValue(src.incomeByCurrency());
        BigDecimal totalExpense = singleValue(src.expenseByCurrency());
        BigDecimal totalInvestment = singleValue(src.investmentByCurrency());

        BigDecimal netPosition = canSeeInvestments && !mixed && totalIncome != null
                && totalExpense != null && totalInvestment != null
                ? totalIncome.subtract(totalExpense).subtract(totalInvestment)
                : null;

        BigDecimal netGain = null;
        BigDecimal netLoss = null;
        if (canSeeInvestments && netPosition != null) {
            netGain = netPosition.signum() > 0 ? netPosition : BigDecimal.ZERO;
            netLoss = netPosition.signum() < 0 ? netPosition.abs() : BigDecimal.ZERO;
        }

        Map<Currency, CurrencyConversionResult> convertedIncome =
                conversionService.convertBatch(src.incomeByCurrency(), displayCurrency);
        Map<Currency, CurrencyConversionResult> convertedExpense =
                conversionService.convertBatch(src.expenseByCurrency(), displayCurrency);
        Map<Currency, CurrencyConversionResult> convertedInvestment =
                conversionService.convertBatch(src.investmentByCurrency(), displayCurrency);

        ConversionAggregate incomeAgg = sumConverted(convertedIncome);
        ConversionAggregate expenseAgg = sumConverted(convertedExpense);
        ConversionAggregate investmentAgg = sumConverted(convertedInvestment);

        boolean conversionAvailable = incomeAgg.available()
                && expenseAgg.available()
                && (!canSeeInvestments || investmentAgg.available());

        BigDecimal convertedIncomeTotal = incomeAgg.total();
        BigDecimal convertedExpenseTotal = expenseAgg.total();
        BigDecimal convertedInvestmentTotal = canSeeInvestments ? investmentAgg.total() : null;
        BigDecimal convertedNetPosition = canSeeInvestments && conversionAvailable
                ? convertedIncomeTotal.subtract(convertedExpenseTotal).subtract(convertedInvestmentTotal)
                : null;
        BigDecimal convertedNetGain = null;
        BigDecimal convertedNetLoss = null;
        if (convertedNetPosition != null) {
            convertedNetGain = convertedNetPosition.signum() > 0
                    ? convertedNetPosition : BigDecimal.ZERO;
            convertedNetLoss = convertedNetPosition.signum() < 0
                    ? convertedNetPosition.abs() : BigDecimal.ZERO;
        }

        return DashboardResponse.Totals.builder()
                .totalTransactions(canSeeInvestments
                        ? src.incomeCount() + src.expenseCount() + src.investmentCount()
                        : src.incomeCount() + src.expenseCount())
                .totalIncomes(src.incomeCount())
                .totalExpenses(src.expenseCount())
                .totalInvestments(canSeeInvestments ? src.investmentCount() : null)
                .totalIncome(totalIncome)
                .totalExpense(totalExpense)
                .totalInvestment(canSeeInvestments ? totalInvestment : null)
                .netGain(netGain)
                .netLoss(netLoss)
                .netPosition(netPosition)
                .mixedCurrency(mixed ? Boolean.TRUE : null)
                .mixedCurrencyReason(mixed
                        ? "Totals span multiple currencies and cannot be summed"
                        : null)
                .displayCurrency(displayCurrency.name())
                .convertedTotalIncome(convertedIncomeTotal)
                .convertedTotalExpense(convertedExpenseTotal)
                .convertedTotalInvestment(convertedInvestmentTotal)
                .convertedNetGain(convertedNetGain)
                .convertedNetLoss(convertedNetLoss)
                .convertedNetPosition(convertedNetPosition)
                .exchangeRateDate(null)
                .conversionAvailable(conversionAvailable)
                .build();
    }

    private static BigDecimal singleValue(Map<Currency, BigDecimal> map) {
        if (map == null || map.isEmpty()) return BigDecimal.ZERO;
        if (map.size() > 1) return null;
        return map.values().iterator().next();
    }

    private static ConversionAggregate sumConverted(Map<Currency, CurrencyConversionResult> results) {
        ConversionAggregate agg = new ConversionAggregate();
        if (results == null) return agg;
        for (CurrencyConversionResult result : results.values()) {
            agg.add(result.convertedAmount(), result.conversionAvailable());
        }
        return agg;
    }

    private String usernameOrNull(UUID userId, Map<UUID, User> userById) {
        if (userId == null) return null;
        User u = userById.get(userId);
        return u != null ? u.getUsername() : "deleted-user";
    }

    private boolean isMasterOrAdmin(String role) {
        return RoleConstants.MASTER.equals(role) || RoleConstants.ADMIN.equals(role);
    }
}