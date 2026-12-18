package com.agriva.identity.port;

import com.agriva.identity.models.entity.User;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.shared.currency.UserCurrencyPreferencePort;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class UserCurrencyPreferenceAdapter implements UserCurrencyPreferencePort {

    private final AuthRepository authRepository;

    @Override
    public Currency getPreferredCurrency(UUID userId) {
        if (userId == null) {
            return Currency.XAF;
        }
        return authRepository.findByIdLive(userId)
                .map(User::getPreferredCurrency)
                .flatMap(Currency::fromCode)
                .orElse(Currency.XAF);
    }
}