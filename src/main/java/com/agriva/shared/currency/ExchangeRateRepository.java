package com.agriva.shared.currency;

import com.agriva.shared.currency.model.ExchangeRate;
import com.agriva.shared.models.enums.Currency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, UUID> {

    Optional<ExchangeRate> findTopByBaseCurrencyAndTargetCurrencyOrderByEffectiveAtDesc(
            Currency baseCurrency,
            Currency targetCurrency);

    Optional<ExchangeRate> findByBaseCurrencyAndTargetCurrencyAndEffectiveAt(
            Currency baseCurrency,
            Currency targetCurrency,
            LocalDate effectiveAt);
}