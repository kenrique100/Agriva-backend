package com.agriva.shared.currency;

import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class ExchangeRateCache {

    private final CurrencyProperties properties;
    private final Map<String, Entry> cache = new ConcurrentHashMap<>();

    public Optional<ExchangeRateQuote> get(Currency base, Currency target) {
        Entry entry = cache.get(key(base, target));
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.expiresAt().isBefore(Instant.now())) {
            cache.remove(key(base, target));
            return Optional.empty();
        }
        return Optional.of(entry.quote());
    }

    public void put(ExchangeRateQuote quote) {
        long ttl = properties.getCache().getTtlSeconds();
        if (ttl <= 0) {
            return;
        }
        cache.put(
                key(quote.baseCurrency(), quote.targetCurrency()),
                new Entry(quote, Instant.now().plusSeconds(ttl)));
    }

    private String key(Currency base, Currency target) {
        return base.name() + ":" + target.name();
    }

    private record Entry(ExchangeRateQuote quote, Instant expiresAt) {
    }
}