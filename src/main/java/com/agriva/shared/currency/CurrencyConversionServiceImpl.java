package com.agriva.shared.currency;

import com.agriva.shared.currency.model.ExchangeRate;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CurrencyConversionServiceImpl implements CurrencyConversionService {

    private final ExchangeRateCache cache;
    private final ExchangeRateRepository exchangeRateRepository;
    private final ExchangeRateProvider provider;
    private final UserCurrencyPreferencePort userCurrencyPreferencePort;

    @Override
    public CurrencyConversionResult convert(BigDecimal amount, Currency from, Currency to) {
        if (from == null || to == null) {
            throw new BusinessException("Currency is required");
        }
        if (amount == null) {
            return new CurrencyConversionResult(null, from, null, to, null, null, null, false);
        }
        if (from == to) {
            return new CurrencyConversionResult(
                    amount,
                    from,
                    amount,
                    to,
                    BigDecimal.ONE,
                    LocalDate.now(),
                    "identity",
                    true);
        }
        try {
            ExchangeRateQuote quote = getRate(from, to);
            BigDecimal converted = amount
                    .multiply(quote.exchangeRate())
                    .setScale(4, RoundingMode.HALF_UP);
            return new CurrencyConversionResult(
                    amount,
                    from,
                    converted,
                    to,
                    quote.exchangeRate(),
                    quote.rateDate(),
                    quote.provider(),
                    true);
        } catch (Exception ex) {
            log.warn("Currency conversion failed for {}->{}: {}", from, to, ex.getMessage());
            return new CurrencyConversionResult(
                    amount,
                    from,
                    null,
                    to,
                    null,
                    null,
                    null,
                    false);
        }
    }

    @Override
    public Map<Currency, CurrencyConversionResult> convertBatch(
            Map<Currency, BigDecimal> amountsByCurrency,
            Currency target) {
        Map<Currency, CurrencyConversionResult> out = new LinkedHashMap<>();
        if (amountsByCurrency == null) {
            return out;
        }
        for (Map.Entry<Currency, BigDecimal> entry : amountsByCurrency.entrySet()) {
            out.put(entry.getKey(), convert(entry.getValue(), entry.getKey(), target));
        }
        return out;
    }

    @Override
    public Currency getPreferredCurrency(UUID userId) {
        Currency preferred = userCurrencyPreferencePort.getPreferredCurrency(userId);
        return preferred == null ? Currency.XAF : preferred;
    }

    @Override
    public ExchangeRateQuote getRate(Currency base, Currency target) {
        if (base == null || target == null) {
            throw new BusinessException("Currency is required");
        }
        if (base == target) {
            return new ExchangeRateQuote(base, target, BigDecimal.ONE, LocalDate.now(), "identity");
        }

        Optional<ExchangeRateQuote> cached = cache.get(base, target);
        if (cached.isPresent()) {
            return cached.get();
        }

        Optional<ExchangeRateQuote> persisted = exchangeRateRepository
                .findTopByBaseCurrencyAndTargetCurrencyOrderByEffectiveAtDesc(base, target)
                .map(this::toQuote);

        if (persisted.isPresent()) {
            cache.put(persisted.get());
            return persisted.get();
        }

        ExchangeRateQuote quote = provider.fetchRate(base, target);
        persist(quote);
        cache.put(quote);
        return quote;
    }

    private ExchangeRateQuote toQuote(ExchangeRate entity) {
        return new ExchangeRateQuote(
                entity.getBaseCurrency(),
                entity.getTargetCurrency(),
                entity.getExchangeRate(),
                entity.getEffectiveAt(),
                entity.getProvider());
    }

    private void persist(ExchangeRateQuote quote) {
        Optional<ExchangeRate> existing = exchangeRateRepository
                .findByBaseCurrencyAndTargetCurrencyAndEffectiveAt(
                        quote.baseCurrency(),
                        quote.targetCurrency(),
                        quote.rateDate());

        if (existing.isPresent()) {
            ExchangeRate entity = existing.get();
            entity.setExchangeRate(quote.exchangeRate());
            entity.setProvider(quote.provider());
            exchangeRateRepository.save(entity);
            return;
        }

        ExchangeRate entity = ExchangeRate.builder()
                .baseCurrency(quote.baseCurrency())
                .targetCurrency(quote.targetCurrency())
                .exchangeRate(quote.exchangeRate())
                .provider(quote.provider())
                .effectiveAt(quote.rateDate())
                .createdAt(LocalDateTime.now())
                .build();
        exchangeRateRepository.save(entity);
    }
}