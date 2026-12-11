package com.agriva.finance.api;

import com.agriva.shared.models.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface FinancePostingPort {

    PostingResult postExpense(ExpenseCommand cmd);

    PostingResult postIncome(IncomeCommand cmd);

    void reverse(UUID farmId, String sourceType, UUID sourceId);

    Optional<UUID> find(UUID farmId, String sourceType, UUID sourceId);

    void updateIncomePayment(UUID farmId, String sourceType, UUID sourceId, BigDecimal newAmountReceived);

    record PostingResult(Status status, UUID id) {
        public enum Status { BOOKED, ALREADY_BOOKED, UNBOOKED }
    }

    record ExpenseCommand(
            UUID farmId, UUID userId, UUID pondId, String reason,
            BigDecimal amountPaid, BigDecimal expectedAmount, Currency currency,
            String sourceType, UUID sourceId, String supplier, LocalDate date
    ) {}

    record IncomeCommand(
            UUID farmId, UUID userId, UUID pondId, String reason,
            BigDecimal amountReceived, BigDecimal expectedAmount, Currency currency,
            String sourceType, UUID sourceId, String customerName,
            BigDecimal unitPrice, String quantityUnit, BigDecimal quantityWeightKg, LocalDate date
    ) {}
}