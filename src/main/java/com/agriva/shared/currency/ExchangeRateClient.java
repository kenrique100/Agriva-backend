package com.agriva.shared.currency;

import com.agriva.shared.exception.ExchangeRateUnavailableException;
import com.agriva.shared.models.enums.Currency;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.Map;

@Component
public class ExchangeRateClient implements ExchangeRateProvider {

    private final RestClient restClient;
    private final CurrencyProperties properties;

    public ExchangeRateClient(RestClient.Builder restClientBuilder, CurrencyProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getHttp().getConnectTimeoutMs());
        factory.setReadTimeout(properties.getHttp().getReadTimeoutMs());
        this.restClient = restClientBuilder.requestFactory(factory).build();
    }

    @Override
    public ExchangeRateQuote fetchRate(Currency base, Currency target) {
        if (base == target) {
            return new ExchangeRateQuote(base, target, BigDecimal.ONE, LocalDate.now(), "identity");
        }

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(properties.getProvider().getBaseUrl())
                .path(properties.getProvider().getLatestPath())
                .queryParam("base", base.name())
                .queryParam("symbols", target.name());

        String apiKey = properties.getProvider().getApiKey();
        if (apiKey != null && !apiKey.isBlank()) {
            builder.queryParam(properties.getProvider().getApiKeyParam(), apiKey);
        }

        URI uri = builder.build(true).toUri();
        Map<String, Object> body = restClient.get()
                .uri(uri)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });

        if (body == null) {
            throw new ExchangeRateUnavailableException(
                    "Exchange rate provider returned an empty response");
        }

        Object ratesObj = body.get("rates");
        if (!(ratesObj instanceof Map<?, ?> rates)) {
            throw new ExchangeRateUnavailableException(
                    "Exchange rate provider response did not contain rates");
        }

        Object value = rates.get(target.name());
        if (value == null) {
            throw new ExchangeRateUnavailableException(
                    "Exchange rate unavailable for " + base.name() + "->" + target.name());
        }

        BigDecimal rate;
        if (value instanceof Number number) {
            rate = BigDecimal.valueOf(number.doubleValue());
        } else {
            try {
                rate = new BigDecimal(value.toString());
            } catch (NumberFormatException ex) {
                throw new ExchangeRateUnavailableException(
                        "Invalid exchange rate value for " + base.name() + "->" + target.name(), ex);
            }
        }

        LocalDate rateDate = parseDate(body.get("date"));
        return new ExchangeRateQuote(
                base,
                target,
                rate,
                rateDate,
                properties.getProvider().getName());
    }

    private LocalDate parseDate(Object value) {
        if (value == null) {
            return LocalDate.now();
        }
        String raw = value.toString();
        if (raw.length() < 10) {
            return LocalDate.now();
        }
        try {
            return LocalDate.parse(raw.substring(0, 10));
        } catch (Exception ex) {
            return LocalDate.now();
        }
    }
}