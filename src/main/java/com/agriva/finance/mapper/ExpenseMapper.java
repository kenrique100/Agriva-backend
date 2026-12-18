package com.agriva.finance.mapper;

import com.agriva.finance.model.dto.response.ExpenseResponse;
import com.agriva.finance.model.dto.response.ExpenseStagingResponse;
import com.agriva.finance.model.entity.Expense;
import com.agriva.finance.model.entity.StagedExpense;
import com.agriva.shared.currency.CurrencyConversionResult;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.models.ref.UserRef;
import com.agriva.shared.port.PondLookupPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ExpenseMapper {

    private final PondLookupPort pondLookupPort;
    private final CurrencyConversionService conversionService;

    public ExpenseResponse toResponse(Expense expense, Map<UUID, UserRef> userById, Currency displayCurrency) {
        UserRef creator = expense.getCreatedByUserId() == null
                ? null
                : userById.get(expense.getCreatedByUserId());

        String username = creator != null ? creator.username() : null;
        String email = creator != null ? creator.email() : null;

        if (username == null && email == null && expense.getCreatedByUserId() != null) {
            username = "deleted-user";
            email = expense.getCreatedByUserId() + "@orphaned";
        }

        String pondName = expense.getPondId() != null
                ? pondLookupPort.getPondName(expense.getFarmId(), expense.getPondId())
                : null;

        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        CurrencyConversionResult paidConv = conversionService.convert(
                expense.getAmountPaid(), expense.getCurrency(), target);
        CurrencyConversionResult expectedConv = conversionService.convert(
                expense.getExpectedAmount(), expense.getCurrency(), target);
        CurrencyConversionResult dueConv = conversionService.convert(
                expense.getDueBalance(), expense.getCurrency(), target);

        boolean allAvailable = paidConv.conversionAvailable()
                && expectedConv.conversionAvailable()
                && dueConv.conversionAvailable();

        return ExpenseResponse.builder()
                .id(expense.getId())
                .farmId(expense.getFarmId())
                .transactionId(expense.getTransactionId())
                .pondId(expense.getPondId())
                .reason(expense.getReason())
                .qtyPurchased(expense.getQtyPurchased())
                .amountPaid(expense.getAmountPaid())
                .expectedAmount(expense.getExpectedAmount())
                .dueBalance(expense.getDueBalance())
                .receipt(expense.getReceipt())
                .currency(expense.getCurrency())
                .category(expense.getCategory())
                .expenseDate(expense.getExpenseDate())
                .createdByUserId(expense.getCreatedByUserId())
                .createdByUsername(username)
                .createdByEmail(email)
                .createdAt(expense.getCreatedAt())
                .updatedAt(expense.getUpdatedAt())
                .investmentId(expense.getInvestmentId())
                .sourceType(expense.getSourceType())
                .sourceId(expense.getSourceId())
                .supplier(expense.getSupplier())
                .pondName(pondName)
                .displayCurrency(target.name())
                .convertedAmountPaid(paidConv.convertedAmount())
                .convertedExpectedAmount(expectedConv.convertedAmount())
                .convertedDueBalance(dueConv.convertedAmount())
                .exchangeRate(paidConv.exchangeRate())
                .exchangeRateDate(paidConv.exchangeRateDate())
                .conversionAvailable(allAvailable)
                .build();
    }

    public ExpenseResponse toResponse(Expense expense, Map<UUID, UserRef> userById) {
        return toResponse(expense, userById, Currency.XAF);
    }

    public ExpenseStagingResponse toStaging(StagedExpense s) {
        return new ExpenseStagingResponse(
                s.getId(),
                s.getFarmId(),
                s.getStatus().name(),
                s.getValidationErrors(),
                s.getPayloadJson(),
                s.getSubmittedByUserId(),
                s.getSubmittedByEmail(),
                s.getSubmittedAt(),
                s.getLastAttemptAt(),
                s.getNextRetryAt(),
                s.getProcessedAt(),
                s.getMovedExpenseId(),
                s.getRetryCount()
        );
    }
}