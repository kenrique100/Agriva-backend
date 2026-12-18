package com.agriva.shared.currency.controller;

import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.currency.ExchangeRateQuote;
import com.agriva.shared.currency.dto.ExchangeRateResponse;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ExchangeRateUnavailableException;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/currencies")
@RequiredArgsConstructor
public class CurrencyConversionController {

    private final CurrencyConversionService currencyConversionService;

    @GetMapping("/rates")
    public ResponseEntity<Object> getRate(
            @RequestParam String base,
            @RequestParam String target) {

        Currency baseCurrency = Currency.fromCode(base)
                .orElseThrow(() -> new BusinessException("Unsupported currency: " + base));
        Currency targetCurrency = Currency.fromCode(target)
                .orElseThrow(() -> new BusinessException("Unsupported currency: " + target));

        try {
            ExchangeRateQuote quote = currencyConversionService.getRate(baseCurrency, targetCurrency);
            return ResponseEntity.ok(new ExchangeRateResponse(
                    baseCurrency.name(),
                    targetCurrency.name(),
                    quote.exchangeRate(),
                    quote.rateDate(),
                    quote.provider()));
        } catch (ExchangeRateUnavailableException ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", ex.getMessage()));
        }
    }
}