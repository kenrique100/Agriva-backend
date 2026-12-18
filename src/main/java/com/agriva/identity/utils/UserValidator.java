package com.agriva.identity.utils;

import com.agriva.identity.models.dto.request.UpdateUserRequest;
import com.agriva.identity.models.entity.User;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.security.RoleConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class UserValidator {

    private final AuthRepository authRepository;

    public User loadUser(UUID userId) {
        if (userId == null) {
            throw new BusinessException("User ID cannot be null");
        }
        return authRepository.findByIdLive(userId)
                .orElseThrow(() -> new BusinessException("User not found with ID: " + userId));
    }

    public void validateEmailNotExists(String email) {
        if (email != null && authRepository.existsByEmailLive(email)) {
            throw new BusinessException("Email already in use");
        }
    }

    public void validateUsernameNotExists(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        if (authRepository.findByUsernameLive(username).isPresent()) {
            throw new BusinessException("Username already taken");
        }
    }

    public void validateEmailUniqueness(String email, UUID currentUserId) {
        authRepository.findByEmailLive(email).ifPresent(existing -> {
            if (!existing.getId().equals(currentUserId)) {
                throw new BusinessException("Email already in use");
            }
        });
    }

    public void validateUsernameUniqueness(String username, UUID currentUserId) {
        if (username == null || username.isBlank()) {
            return;
        }
        authRepository.findByUsernameLive(username).ifPresent(existing -> {
            if (!existing.getId().equals(currentUserId)) {
                throw new BusinessException("Username already taken");
            }
        });
    }

    public void validateMinimumAge(LocalDate dateOfBirth, int years, String label) {
        if (dateOfBirth == null || dateOfBirth.plusYears(years).isAfter(LocalDate.now())) {
            throw new BusinessException(label + " must be at least " + years + " years old.");
        }
    }

    public String validateAndNormalizePreferredCurrency(String raw) {
        if (raw == null) {
            throw new BusinessException("Preferred currency is required");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (normalized.isEmpty() || !Currency.isSupported(normalized)) {
            throw new BusinessException("Unsupported preferred currency: " + raw);
        }
        return normalized;
    }

    public void applyProfileUpdates(User user, UpdateUserRequest request, UUID currentUserId) {
        if (request.getEmail() != null && !request.getEmail().equals(user.getEmail())) {
            validateEmailUniqueness(request.getEmail(), currentUserId);
            user.setEmail(request.getEmail());
        }
        if (request.getUsername() != null && !request.getUsername().equals(user.getUsername())) {
            validateUsernameUniqueness(request.getUsername(), currentUserId);
            user.setUsername(request.getUsername());
        }
        if (request.getGender() != null) {
            user.setGender(request.getGender());
        }
        if (request.getDateOfBirth() != null) {
            validateMinimumAge(request.getDateOfBirth(), 18, "User");
            user.setDateOfBirth(request.getDateOfBirth());
        }
        if (request.getPhoneNumber() != null) {
            user.setPhoneNumber(request.getPhoneNumber());
        }
        if (request.getAddress() != null) {
            user.setAddress(request.getAddress());
        }
        if (request.getCity() != null) {
            user.setCity(request.getCity());
        }
        if (request.getState() != null) {
            user.setState(request.getState());
        }
        if (request.getCountry() != null) {
            user.setCountry(request.getCountry());
        }
        if (request.getPostalCode() != null) {
            user.setPostalCode(request.getPostalCode());
        }
        if (request.getPreferredCurrency() != null) {
            user.setPreferredCurrency(
                    validateAndNormalizePreferredCurrency(request.getPreferredCurrency()));
        }
    }

    public void applyRoleChange(User user, String newRole, String requesterRole) {
        if (newRole == null || newRole.equals(user.getRole())) {
            return;
        }
        if (!RoleConstants.ADMIN.equals(requesterRole)) {
            throw new BusinessException("Only ADMIN can change user role");
        }
        String normalized = RoleConstants.normalizeRole(newRole);
        if (!RoleConstants.ALLOWED_ROLES.contains(normalized)) {
            throw new BusinessException("Invalid role: " + newRole);
        }
        user.setRole(normalized);
    }
}