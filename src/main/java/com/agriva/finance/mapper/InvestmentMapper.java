package com.agriva.finance.mapper;

import com.agriva.finance.model.dto.response.InvestmentResponse;
import com.agriva.finance.model.entity.Investment;
import com.agriva.shared.currency.CurrencyConversionResult;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.models.ref.UserRef;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class InvestmentMapper {

    private final CurrencyConversionService conversionService;

    public InvestmentResponse toResponse(Investment inv, Map<UUID, UserRef> userById) {
        return toResponse(inv, userById, BigDecimal.ZERO, Currency.XAF);
    }

    public InvestmentResponse toResponse(Investment inv, Map<UUID, UserRef> userById, BigDecimal spentAmount) {
        return toResponse(inv, userById, spentAmount, Currency.XAF);
    }

    public InvestmentResponse toResponse(Investment inv, Map<UUID, UserRef> userById,
                                         BigDecimal spentAmount, Currency displayCurrency) {
        UserRef creator = inv.getCreatedByUserId() == null
                ? null
                : userById.get(inv.getCreatedByUserId());

        String username = creator != null ? creator.username() : null;
        String email = creator != null ? creator.email() : null;

        if (username == null && email == null && inv.getCreatedByUserId() != null) {
            username = "deleted-user";
            email = inv.getCreatedByUserId() + "@orphaned";
        }

        BigDecimal spent = spentAmount == null ? BigDecimal.ZERO : spentAmount;
        BigDecimal remaining = inv.getAmount() == null
                ? BigDecimal.ZERO
                : inv.getAmount().subtract(spent);

        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        CurrencyConversionResult amountConv = conversionService.convert(
                inv.getAmount(), inv.getCurrency(), target);
        CurrencyConversionResult spentConv = conversionService.convert(
                spent, inv.getCurrency(), target);
        CurrencyConversionResult remainingConv = conversionService.convert(
                remaining, inv.getCurrency(), target);

        boolean allAvailable = amountConv.conversionAvailable()
                && spentConv.conversionAvailable()
                && remainingConv.conversionAvailable();

        return InvestmentResponse.builder()
                .id(inv.getId())
                .farmId(inv.getFarmId())
                .transactionId(inv.getTransactionId())
                .amount(inv.getAmount())
                .currency(inv.getCurrency())
                .investorName(inv.getInvestorName())
                .type(inv.getType())
                .description(inv.getDescription())
                .investmentDate(inv.getInvestmentDate())
                .createdByUserId(inv.getCreatedByUserId())
                .createdByUsername(username)
                .createdByEmail(email)
                .createdAt(inv.getCreatedAt())
                .updatedAt(inv.getUpdatedAt())
                .active(inv.isActive())
                .activatedAt(inv.getActivatedAt())
                .spent(spent)
                .remaining(remaining)
                .displayCurrency(target.name())
                .convertedAmount(amountConv.convertedAmount())
                .convertedSpent(spentConv.convertedAmount())
                .convertedRemaining(remainingConv.convertedAmount())
                .exchangeRate(amountConv.exchangeRate())
                .exchangeRateDate(amountConv.exchangeRateDate())
                .conversionAvailable(allAvailable)
                .build();
    }
}