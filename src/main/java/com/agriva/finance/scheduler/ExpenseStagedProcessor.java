package com.agriva.finance.scheduler;

import com.agriva.finance.model.dto.request.ExpenseRequest;
import com.agriva.finance.model.entity.Expense;
import com.agriva.finance.model.entity.StagedExpense;
import com.agriva.finance.repository.ExpenseRepository;
import com.agriva.finance.repository.StagedExpenseRepository;
import com.agriva.finance.utils.ExpenseValidator;
import com.agriva.finance.utils.InvestmentAssociationResolver;
import com.agriva.shared.lock.DistributedLockService;
import com.agriva.shared.models.enums.StagedStatus;
import com.agriva.shared.exception.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Component
public class ExpenseStagedProcessor extends AbstractStagedProcessor<StagedExpense, ExpenseRequest> {

    private final StagedExpenseRepository stagedRepo;
    private final ExpenseRepository expenseRepo;
    private final ExpenseValidator expenseValidator;
    private final InvestmentAssociationResolver investmentResolver;

    @Value("${agriva.expense.validator.batch-size:100}") private int batchSize;
    @Value("${agriva.expense.validator.max-attempts:4}") private int maxAttempts;
    @Value("${agriva.expense.validator.retry-delay-minutes:1}") private long retryDelayMinutes;

    public ExpenseStagedProcessor(ObjectMapper objectMapper,
                                  TransactionTemplate transactionTemplate,
                                  DistributedLockService lock,
                                  StagedExpenseRepository stagedRepo,
                                  ExpenseRepository expenseRepo,
                                  ExpenseValidator expenseValidator,
                                  InvestmentAssociationResolver investmentResolver) {
        super(objectMapper, transactionTemplate, lock);
        this.stagedRepo = stagedRepo;
        this.expenseRepo = expenseRepo;
        this.expenseValidator = expenseValidator;
        this.investmentResolver = investmentResolver;
    }

    @Override protected int getBatchSize() { return batchSize; }
    @Override protected int getMaxAttempts() { return maxAttempts; }
    @Override protected long getRetryDelayMinutes() { return retryDelayMinutes; }
    @Override protected String typeName() { return "expense"; }
    @Override protected String getLockKey() { return "staged-expense-processor"; }
    @Override protected Class<ExpenseRequest> requestType() { return ExpenseRequest.class; }

    @Override
    protected List<String> validateRequest(ExpenseRequest request, UUID farmId) {
        return expenseValidator.validate(request, farmId);
    }

    @Override
    protected List<StagedExpense> fetchDueRows(int batchSize) {
        return stagedRepo.findDueForProcessing(
                LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING,
                PageRequest.of(0, batchSize));
    }

    @Override
    protected StagedExpense findForUpdate(UUID stagedId) {
        return stagedRepo.findByIdForUpdate(stagedId).orElse(null);
    }

    @Override protected void saveStaged(StagedExpense staged) { stagedRepo.save(staged); }
    @Override protected void setMovedReference(StagedExpense staged, UUID movedId) {
        staged.setMovedExpenseId(movedId);
    }

    @Override
    protected PromotionResult promote(StagedExpense staged, ExpenseRequest request) {
        UUID investmentId;
        try {
            investmentId = investmentResolver.resolve(
                    staged.getFarmId(), request.getAmountPaid(), request.getCurrency());
        } catch (BusinessException e) {
            return PromotionResult.terminal(e.getMessage());
        }

        Expense expense = Expense.builder()
                .farmId(staged.getFarmId())
                .transactionId(request.getTransactionId())
                .pondId(request.getPondId())
                .investmentId(investmentId)
                .reason(request.getReason())
                .qtyPurchased(request.getQtyPurchased())
                .amountPaid(request.getAmountPaid())
                .expectedAmount(request.getExpectedAmount())
                .receipt(request.getReceipt())
                .currency(request.getCurrency())
                .category(request.getCategory())
                .expenseDate(request.getExpenseDate())
                .createdByUserId(staged.getSubmittedByUserId())
                .sourceType(request.getSourceType())
                .sourceId(request.getSourceId())
                .supplier(request.getSupplier())
                .build();
        expense.calculateDueBalance();
        Expense saved = expenseRepo.save(expense);
        return PromotionResult.moved(saved.getId());
    }
}