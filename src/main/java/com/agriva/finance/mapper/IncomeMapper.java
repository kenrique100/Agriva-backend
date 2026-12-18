package com.agriva.finance.mapper;

import com.agriva.finance.model.dto.response.IncomeResponse;
import com.agriva.finance.model.dto.response.IncomeStagingResponse;
import com.agriva.finance.model.entity.Income;
import com.agriva.finance.model.entity.StagedIncome;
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
public class IncomeMapper {

    private final PondLookupPort pondLookupPort;
    private final CurrencyConversionService conversionService;

    public IncomeResponse toResponse(Income income, Map<UUID, UserRef> userById, Currency displayCurrency) {
        UserRef creator = income.getCreatedByUserId() == null
                ? null
                : userById.get(income.getCreatedByUserId());

        String username = creator != null ? creator.username() : null;
        String email = creator != null ? creator.email() : null;

        if (username == null && email == null && income.getCreatedByUserId() != null) {
            username = "deleted-user";
            email = income.getCreatedByUserId() + "@orphaned";
        }

        String pondName = income.getPondId() != null
                ? pondLookupPort.getPondName(income.getFarmId(), income.getPondId())
                : null;

        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        CurrencyConversionResult receivedConv = conversionService.convert(
                income.getAmountReceived(), income.getCurrency(), target);
        CurrencyConversionResult expectedConv = conversionService.convert(
                income.getExpectedAmount(), income.getCurrency(), target);
        CurrencyConversionResult dueConv = conversionService.convert(
                income.getDueBalance(), income.getCurrency(), target);
        CurrencyConversionResult unitConv = conversionService.convert(
                income.getUnitPrice(), income.getCurrency(), target);

        boolean allAvailable = receivedConv.conversionAvailable()
                && expectedConv.conversionAvailable()
                && dueConv.conversionAvailable();

        return IncomeResponse.builder()
                .id(income.getId())
                .farmId(income.getFarmId())
                .transactionId(income.getTransactionId())
                .pondId(income.getPondId())
                .reason(income.getReason())
                .quantity(income.getQuantity())
                .amountReceived(income.getAmountReceived())
                .expectedAmount(income.getExpectedAmount())
                .dueBalance(income.getDueBalance())
                .receipt(income.getReceipt())
                .currency(income.getCurrency())
                .category(income.getCategory())
                .incomeDate(income.getIncomeDate())
                .createdByUserId(income.getCreatedByUserId())
                .createdByUsername(username)
                .createdByEmail(email)
                .createdAt(income.getCreatedAt())
                .updatedAt(income.getUpdatedAt())
                .sourceType(income.getSourceType())
                .sourceId(income.getSourceId())
                .customerName(income.getCustomerName())
                .unitPrice(income.getUnitPrice())
                .quantityUnit(income.getQuantityUnit())
                .quantityWeightKg(income.getQuantityWeightKg())
                .pondName(pondName)
                .displayCurrency(target.name())
                .convertedAmountReceived(receivedConv.convertedAmount())
                .convertedExpectedAmount(expectedConv.convertedAmount())
                .convertedDueBalance(dueConv.convertedAmount())
                .convertedUnitPrice(unitConv.convertedAmount())
                .exchangeRate(receivedConv.exchangeRate())
                .exchangeRateDate(receivedConv.exchangeRateDate())
                .conversionAvailable(allAvailable)
                .build();
    }

    public IncomeResponse toResponse(Income income, Map<UUID, UserRef> userById) {
        return toResponse(income, userById, Currency.XAF);
    }

    public IncomeStagingResponse toStaging(StagedIncome s) {
        return new IncomeStagingResponse(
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
                s.getMovedIncomeId(),
                s.getRetryCount()
        );
    }
}