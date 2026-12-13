package com.agriva.finance.service.impl;

import com.agriva.finance.api.FinancePostingPort;
import com.agriva.finance.model.dto.request.ExpenseRequest;
import com.agriva.finance.model.dto.request.IncomeRequest;
import com.agriva.finance.model.entity.Expense;
import com.agriva.finance.model.entity.Income;
import com.agriva.finance.model.enums.ExpenseCategory;
import com.agriva.finance.model.enums.IncomeCategory;
import com.agriva.finance.repository.ExpenseRepository;
import com.agriva.finance.repository.IncomeRepository;
import com.agriva.finance.service.ExpenseService;
import com.agriva.finance.service.IncomeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FinancePostingServiceImpl implements FinancePostingPort {

    private final ExpenseService expenseService;
    private final IncomeService incomeService;
    private final ExpenseRepository expenseRepository;
    private final IncomeRepository incomeRepository;

    @Override
    @Transactional
    public PostingResult postExpense(ExpenseCommand cmd) {
        Optional<UUID> existing = find(cmd.farmId(), cmd.sourceType(), cmd.sourceId());
        if (existing.isPresent()) {
            return new PostingResult(PostingResult.Status.ALREADY_BOOKED, existing.get());
        }

        ExpenseRequest req = new ExpenseRequest();
        req.setReason(cmd.reason());
        req.setExpenseDate(cmd.date());
        req.setAmountPaid(cmd.amountPaid());
        req.setExpectedAmount(cmd.expectedAmount());
        req.setCurrency(cmd.currency());
        req.setCategory(ExpenseCategory.MISCELLANEOUS);
        req.setPondId(cmd.pondId());
        req.setSourceType(cmd.sourceType());
        req.setSourceId(cmd.sourceId());
        req.setSupplier(cmd.supplier());

        var resp = expenseService.createLinked(req, cmd.farmId(), cmd.userId());
        return new PostingResult(PostingResult.Status.BOOKED, resp.getId());
    }

    @Override
    @Transactional
    public PostingResult postIncome(IncomeCommand cmd) {
        Optional<UUID> existing = find(cmd.farmId(), cmd.sourceType(), cmd.sourceId());
        if (existing.isPresent()) {
            return new PostingResult(PostingResult.Status.ALREADY_BOOKED, existing.get());
        }

        IncomeRequest req = new IncomeRequest();
        req.setReason(cmd.reason());
        req.setIncomeDate(cmd.date());
        req.setAmountReceived(cmd.amountReceived());
        req.setExpectedAmount(cmd.expectedAmount());
        req.setCurrency(cmd.currency());
        req.setCategory(IncomeCategory.MISCELLANEOUS);
        req.setPondId(cmd.pondId());
        req.setSourceType(cmd.sourceType());
        req.setSourceId(cmd.sourceId());
        req.setCustomerName(cmd.customerName());
        req.setUnitPrice(cmd.unitPrice());
        req.setQuantityUnit(cmd.quantityUnit());
        req.setQuantityWeightKg(cmd.quantityWeightKg());

        var resp = incomeService.createLinked(req, cmd.farmId(), cmd.userId());
        return new PostingResult(PostingResult.Status.BOOKED, resp.getId());
    }

    @Override
    @Transactional
    public void updateIncomePayment(UUID farmId, String sourceType, UUID sourceId, BigDecimal newAmountReceived) {
        incomeRepository.findByFarmIdAndSourceTypeAndSourceIdAndDeletedAtIsNull(farmId, sourceType, sourceId)
                .ifPresentOrElse(income -> {
                    income.setAmountReceived(newAmountReceived);
                    income.calculateDueBalance();
                    incomeRepository.save(income);
                    log.info("Updated income payment farmId={} sourceType={} sourceId={} newAmount={}",
                            farmId, sourceType, sourceId, newAmountReceived);
                }, () -> log.warn("No income record for farmId={} sourceType={} sourceId={}",
                        farmId, sourceType, sourceId));
    }

    @Override
    @Transactional
    public void reverse(UUID farmId, String sourceType, UUID sourceId) {
        incomeRepository.findByFarmIdAndSourceTypeAndSourceIdAndDeletedAtIsNull(farmId, sourceType, sourceId)
                .ifPresent(income -> {
                    income.markDeleted(LocalDateTime.now());
                    incomeRepository.save(income);
                    log.info("Reversed income {} for farm {} source {}:{}",
                            income.getId(), farmId, sourceType, sourceId);
                });

        expenseRepository.findByFarmIdAndSourceTypeAndSourceIdAndDeletedAtIsNull(farmId, sourceType, sourceId)
                .ifPresent(expense -> {
                    expense.markDeleted(LocalDateTime.now());
                    expenseRepository.save(expense);
                    log.info("Reversed expense {} for farm {} source {}:{}",
                            expense.getId(), farmId, sourceType, sourceId);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> find(UUID farmId, String sourceType, UUID sourceId) {
        if (farmId == null || sourceType == null || sourceId == null) return Optional.empty();

        Optional<Income> income = incomeRepository
                .findByFarmIdAndSourceTypeAndSourceIdAndDeletedAtIsNull(farmId, sourceType, sourceId);
        if (income.isPresent()) {
            return Optional.of(income.get().getId());
        }

        Optional<Expense> expense = expenseRepository
                .findByFarmIdAndSourceTypeAndSourceIdAndDeletedAtIsNull(farmId, sourceType, sourceId);
        return expense.map(Expense::getId);
    }
}