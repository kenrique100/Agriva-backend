package com.agriva.identity.utils;

import com.agriva.shared.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PasswordValidator {

    private final HibpService hibpService;
    private final PasswordPolicy passwordPolicy;

    public void validatePasswordStrength(String password) {
        if (password == null || password.length() < passwordPolicy.getMinLength()) {
            throw new BusinessException(
                    "Password must be at least " + passwordPolicy.getMinLength() + " characters long");
        }
        if (password.length() > passwordPolicy.getMaxLength()) {
            throw new BusinessException(
                    "Password must not exceed " + passwordPolicy.getMaxLength() + " characters");
        }

        boolean hasUpper = false, hasLower = false, hasDigit = false, hasSymbol = false;
        for (char c : password.toCharArray()) {
            if (Character.isUpperCase(c))      hasUpper = true;
            else if (Character.isLowerCase(c)) hasLower = true;
            else if (Character.isDigit(c))     hasDigit = true;
            else                               hasSymbol = true;
        }

        StringBuilder missing = new StringBuilder();
        if (!hasUpper) missing.append("uppercase, ");
        if (!hasLower) missing.append("lowercase, ");
        if (!hasDigit) missing.append("digit, ");
        if (passwordPolicy.isRequireSymbol() && !hasSymbol) missing.append("symbol, ");
        if (!missing.isEmpty()) {
            String list = missing.substring(0, missing.length() - 2);
            throw new BusinessException("Password must contain at least one " + list);
        }

        if (passwordPolicy.isCheckHibp() && hibpService.isPwned(password)) {
            throw new BusinessException(
                    "This password has appeared in a known data breach. " +
                            "Please choose a different one.");
        }
    }
}