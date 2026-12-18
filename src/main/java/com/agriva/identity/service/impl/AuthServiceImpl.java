package com.agriva.identity.service.impl;

import com.agriva.farming.model.dto.response.FarmDetailsResponse;
import com.agriva.farming.model.dto.response.FarmListResponse;
import com.agriva.identity.events.UserRegisteredEvent;
import com.agriva.identity.mapper.UserMapper;
import com.agriva.identity.models.dto.request.*;
import com.agriva.identity.models.dto.response.*;
import com.agriva.identity.models.entity.User;
import com.agriva.identity.port.UserFarmPort;
import com.agriva.identity.port.UserPersonnelPort;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.identity.security.IdentityAuthorization;
import com.agriva.identity.service.AuthService;
import com.agriva.identity.service.PasswordResetService;
import com.agriva.identity.service.RefreshTokenService;
import com.agriva.identity.service.TokenBlacklistService;
import com.agriva.identity.utils.*;
import com.agriva.personnel.models.enums.Department;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.InvalidCredentialsException;
import com.agriva.shared.exception.InvalidTokenException;
import com.agriva.shared.exception.RateLimitExceededException;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.security.AuthenticatedUser;
import com.agriva.shared.security.JwtUtil;
import com.agriva.shared.security.LoginAttemptTracker;
import com.agriva.shared.security.RoleConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final AuthRepository authRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final RefreshTokenService refreshTokenService;
    private final PasswordResetService passwordResetService;
    private final TokenBlacklistService tokenBlacklistService;
    private final UserMapper userMapper;
    private final PasswordValidator passwordValidator;
    private final LoginAttemptTracker loginAttemptTracker;
    private final LoginLockoutService loginLockoutService;
    private final UserValidator userValidator;
    private final IdentityAuthorization identityAuthorization;
    private final ApplicationEventPublisher eventPublisher;
    private final UserFarmPort farmPort;
    private final UserPersonnelPort personnelPort;
    private final FarmDeletionService farmDeletionService;

    @Value("${agriva.security.password-reset.expose-token:false}")
    private boolean exposeResetToken;

    @Value("${agriva.security.password-reset.ttl-seconds:900}")
    private long resetTokenTtlSeconds;

    private static String normalizeCurrency(String value) {
        if (value == null) {
            return null;
        }
        String normalized = Currency.normalize(value);
        return normalized != null ? normalized : value;
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        String identity = request.getEmailOrUsername().toLowerCase(Locale.ROOT).trim();

        if (loginLockoutService.isLocked(identity)) {
            loginAttemptTracker.recordFailure();
            log.warn("Login attempt for locked identity: {}", identity);
            throw new RateLimitExceededException(
                    "Too many failed login attempts. Try again later.",
                    loginLockoutService.getLockoutSeconds());
        }

        Optional<User> userOpt = authRepository.findByEmailOrUsernameLive(identity);
        String storedHash = userOpt.map(User::getPassword).orElse(IdentityConstants.DUMMY_HASH);
        boolean matches = passwordEncoder.matches(request.getPassword(), storedHash);

        if (userOpt.isEmpty() || !matches) {
            loginLockoutService.recordFailure(identity);
            loginAttemptTracker.recordFailure();
            log.warn("Failed login for {}", identity);
            throw new InvalidCredentialsException("Invalid username or password");
        }

        loginLockoutService.clear(identity);
        loginAttemptTracker.clear();

        User user = userOpt.get();
        String farmName = user.getFarmId() != null
                ? farmPort.getFarmName(user.getFarmId()).orElse(null)
                : null;
        String jti = UUID.randomUUID().toString();
        String accessToken = jwtUtil.generateToken(UserHelper.toRef(user), jti);
        String refreshToken = refreshTokenService.issue(user.getId());

        log.info("Successful login for {} role={}", user.getEmail(), user.getRole());

        return new AuthResponse(
                user.getId(),
                accessToken,
                refreshToken,
                jwtUtil.getAccessTtlSeconds(),
                user.getEmail(),
                user.getUsername(),
                user.getRole(),
                user.getFarmId(),
                farmName,
                normalizeCurrency(user.getPreferredCurrency()));
    }

    @Override
    public AuthResponse refresh(String refreshToken) {
        UUID userId = refreshTokenService.consumeAndRotate(refreshToken);
        User user = authRepository.findByIdLive(userId)
                .orElseThrow(() -> new InvalidTokenException("Refresh token refers to a deleted user"));

        String farmName = user.getFarmId() != null
                ? farmPort.getFarmName(user.getFarmId()).orElse(null)
                : null;
        String jti = UUID.randomUUID().toString();
        String newAccess = jwtUtil.generateToken(UserHelper.toRef(user), jti);
        String newRefresh = refreshTokenService.issue(user.getId());

        return new AuthResponse(
                user.getId(),
                newAccess,
                newRefresh,
                jwtUtil.getAccessTtlSeconds(),
                user.getEmail(),
                user.getUsername(),
                user.getRole(),
                user.getFarmId(),
                farmName,
                normalizeCurrency(user.getPreferredCurrency()));
    }

    @Override
    @Transactional(readOnly = true)
    public AuthenticatedUserInfo whoAmI() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AuthenticatedUser u)) {
            throw new InvalidCredentialsException("Not authenticated");
        }
        User user = authRepository.findByIdLive(u.userId())
                .orElseThrow(() -> new InvalidCredentialsException("Authenticated user no longer exists"));
        return new AuthenticatedUserInfo(
                user.getId(),
                user.getFarmId(),
                user.getEmail(),
                user.getUsername(),
                user.getRole(),
                normalizeCurrency(user.getPreferredCurrency()));
    }

    @Override
    public void logout(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new InvalidCredentialsException("Missing or invalid Authorization header");
        }
        String token = authHeader.substring(7);
        String jti = jwtUtil.extractJti(token);
        long ttl = jwtUtil.getSecondsUntilExpiry(token);
        if (jti != null && ttl > 0) {
            tokenBlacklistService.blacklist(jti, ttl);
        }
        UUID userId = jwtUtil.extractUserId(token);
        if (userId != null) {
            refreshTokenService.revokeAllForUser(userId);
        }
    }

    @Override
    @Transactional
    public AuthResponse registerMaster(MasterRegisterRequest request) {
        passwordValidator.validatePasswordStrength(request.getPassword());
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        String username = UserHelper.trimToNull(request.getUsername());

        userValidator.validateEmailNotExists(email);
        userValidator.validateUsernameNotExists(username);
        userValidator.validateMinimumAge(request.getDateOfBirth(), 18, "Master user");

        String preferredCurrency = request.getCurrency() == null
                ? "XAF"
                : normalizeCurrency(request.getCurrency());

        try {
            UUID farmId = farmPort.createFarmForMaster(request.getFarmName());

            User master = authRepository.save(User.builder()
                    .email(email)
                    .username(username)
                    .password(passwordEncoder.encode(request.getPassword()))
                    .role(RoleConstants.MASTER)
                    .farmId(farmId)
                    .gender(request.getGender())
                    .dateOfBirth(request.getDateOfBirth())
                    .phoneNumber(request.getPhoneNumber())
                    .address(request.getAddress())
                    .city(request.getCity())
                    .state(request.getState())
                    .country(request.getCountry())
                    .postalCode(request.getPostalCode())
                    .preferredCurrency(preferredCurrency)
                    .build());

            farmPort.assignMaster(farmId, master.getId());

            personnelPort.createPersonnelForRegisteredUser(
                    master.getId(),
                    farmId,
                    UserHelper.resolveDisplayName(master, request.getName()),
                    master.getEmail(),
                    master.getPhoneNumber(),
                    master.getDateOfBirth(),
                    master.getGender(),
                    request.getNationalId(),
                    Department.ADMINISTRATION,
                    true);

            eventPublisher.publishEvent(new UserRegisteredEvent(
                    master.getId(),
                    farmId,
                    master.getEmail(),
                    master.getRole()));

            log.info("Master registered: {} for farm {}", master.getEmail(), request.getFarmName());

            String jti = UUID.randomUUID().toString();
            return new AuthResponse(
                    master.getId(),
                    jwtUtil.generateToken(UserHelper.toRef(master), jti),
                    refreshTokenService.issue(master.getId()),
                    jwtUtil.getAccessTtlSeconds(),
                    master.getEmail(),
                    master.getUsername(),
                    master.getRole(),
                    master.getFarmId(),
                    request.getFarmName(),
                    normalizeCurrency(master.getPreferredCurrency()));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException("Email, username or farm name is already taken");
        }
    }

    @Override
    @Transactional
    public SubUserRegisteredResponse registerSubUser(
            SubUserRegisterRequest request,
            UUID farmId,
            String callerRole) {
        if (farmId == null) {
            throw new BusinessException("Caller has no farm context");
        }
        if (!RoleConstants.MASTER.equals(callerRole) && !RoleConstants.ADMIN.equals(callerRole)) {
            throw new BusinessException("Only MASTER or ADMIN can register sub-users");
        }

        passwordValidator.validatePasswordStrength(request.getPassword());
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        String username = UserHelper.trimToNull(request.getUsername());

        userValidator.validateEmailNotExists(email);
        userValidator.validateUsernameNotExists(username);
        userValidator.validateMinimumAge(request.getDateOfBirth(), 18, "Sub-user");

        try {
            User subUser = authRepository.save(User.builder()
                    .email(email)
                    .username(username)
                    .password(passwordEncoder.encode(request.getPassword()))
                    .role(RoleConstants.SUB_USER)
                    .farmId(farmId)
                    .gender(request.getGender())
                    .dateOfBirth(request.getDateOfBirth())
                    .phoneNumber(request.getPhoneNumber())
                    .address(request.getAddress())
                    .build());

            personnelPort.createPersonnelForRegisteredUser(
                    subUser.getId(),
                    farmId,
                    UserHelper.resolveDisplayName(subUser, request.getName()),
                    subUser.getEmail(),
                    subUser.getPhoneNumber(),
                    subUser.getDateOfBirth(),
                    subUser.getGender(),
                    request.getNationalId(),
                    request.getDepartment() != null
                            ? request.getDepartment()
                            : Department.ADMINISTRATION,
                    false);

            eventPublisher.publishEvent(new UserRegisteredEvent(
                    subUser.getId(),
                    farmId,
                    subUser.getEmail(),
                    subUser.getRole()));

            log.info("Sub-user registered: {} for farm {}", subUser.getEmail(), farmId);
            return new SubUserRegisteredResponse(subUser.getId(), subUser.getEmail(), farmId);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException("Email, username or national ID is already in use");
        }
    }

    @Override
    public UserResponse getUserById(UUID userId, AuthenticatedUser requester) {
        User target = userValidator.loadUser(userId);
        identityAuthorization.assertCanAccessUser(requester, target);
        return userMapper.toResponse(target);
    }

    @Override
    public List<UserListResponse> getUsersByFarmId(UUID farmId) {
        return userMapper.toListResponse(authRepository.findByFarmIdLive(farmId));
    }

    @Override
    public List<UserListResponse> getAllUsers() {
        return userMapper.toListResponse(authRepository.findAllLive());
    }

    @Override
    public FarmDetailsResponse getFarmDetails(UUID farmId) {
        return farmPort.getFarmDetails(farmId);
    }

    @Override
    public FarmListResponse getAllFarms() {
        return farmPort.getAllFarmDetails();
    }

    @Override
    @Transactional
    public UserResponse updateUser(UUID userId, UpdateUserRequest request, String requesterRole) {
        User user = userValidator.loadUser(userId);
        userValidator.applyProfileUpdates(user, request, userId);
        userValidator.applyRoleChange(user, request.getRole(), requesterRole);
        return userMapper.toResponse(authRepository.save(user));
    }

    @Override
    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = userValidator.loadUser(userId);
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new InvalidCredentialsException("Current password is incorrect");
        }
        if (request.getCurrentPassword().equals(request.getNewPassword())) {
            throw new BusinessException("New password must be different from the current one");
        }
        passwordValidator.validatePasswordStrength(request.getNewPassword());
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        authRepository.save(user);

        tokenBlacklistService.blacklistAllForUser(userId, jwtUtil.getAccessTtlSeconds());
        refreshTokenService.revokeAllForUser(userId);
    }

    @Override
    @Transactional
    public UserResponse updateSubUserByMaster(
            UUID masterFarmId,
            UUID subUserId,
            UpdateUserRequest request) {
        User subUser = userValidator.loadUser(subUserId);
        if (!identityAuthorization.canManageFarmUsers(masterFarmId, subUser)) {
            throw new AccessDeniedException("You can only update users from your own farm");
        }
        if (RoleConstants.MASTER.equals(subUser.getRole())) {
            throw new BusinessException("Cannot perform this action on MASTER user");
        }
        if (request.getRole() != null && !request.getRole().equals(subUser.getRole())) {
            throw new BusinessException("Master cannot change user role");
        }
        userValidator.applyProfileUpdates(subUser, request, subUserId);
        return userMapper.toResponse(authRepository.save(subUser));
    }

    @Override
    @Transactional
    public UserResponse updateUserByAdmin(UUID userId, UpdateUserRequest request) {
        User user = userValidator.loadUser(userId);
        userValidator.applyProfileUpdates(user, request, userId);
        userValidator.applyRoleChange(user, request.getRole(), RoleConstants.ADMIN);
        return userMapper.toResponse(authRepository.save(user));
    }

    @Override
    @Transactional
    public void deleteUserByAdmin(UUID userId) {
        User user = userValidator.loadUser(userId);
        if (RoleConstants.ADMIN.equals(user.getRole())) {
            long adminCount = authRepository.countByRoleLive(RoleConstants.ADMIN);
            if (adminCount <= 1) {
                throw new BusinessException("Cannot delete the only ADMIN user");
            }
            farmDeletionService.deleteUser(user);
        } else if (RoleConstants.MASTER.equals(user.getRole()) && user.getFarmId() != null) {
            farmDeletionService.deleteFarm(user.getFarmId());
        } else {
            farmDeletionService.deleteUser(user);
        }
    }

    @Override
    @Transactional
    public void deleteSubUserByMaster(UUID masterFarmId, UUID subUserId) {
        User subUser = userValidator.loadUser(subUserId);
        if (!identityAuthorization.canManageFarmUsers(masterFarmId, subUser)) {
            throw new AccessDeniedException("You can only delete users from your own farm");
        }
        if (RoleConstants.MASTER.equals(subUser.getRole())) {
            throw new BusinessException("Cannot delete MASTER user");
        }
        farmDeletionService.deleteUser(subUser);
    }

    @Override
    @Transactional
    public void deleteFarmByAdmin(UUID farmId) {
        farmDeletionService.deleteFarm(farmId);
    }

    @Override
    @Transactional
    public int deleteAllSubUsers() {
        List<User> subUsers = authRepository.findByRoleLive(RoleConstants.SUB_USER);
        subUsers.forEach(farmDeletionService::deleteUser);
        log.info("Admin deleted {} sub-users", subUsers.size());
        return subUsers.size();
    }

    @Override
    @Transactional
    public void deleteOwnAccount(UUID userId, String confirmationPhrase) {
        if (!IdentityConstants.DELETION_CONFIRMATION.equals(confirmationPhrase)) {
            throw new BusinessException(
                    "Confirmation phrase is required: ?confirmation="
                            + IdentityConstants.DELETION_CONFIRMATION);
        }
        User user = userValidator.loadUser(userId);

        if (RoleConstants.MASTER.equals(user.getRole()) && user.getFarmId() != null) {
            farmDeletionService.deleteFarm(user.getFarmId());
        } else if (RoleConstants.ADMIN.equals(user.getRole())) {
            long adminCount = authRepository.countByRoleLive(RoleConstants.ADMIN);
            if (adminCount <= 1) {
                throw new BusinessException("Cannot delete the only ADMIN user");
            }
            farmDeletionService.deleteUser(user);
        } else {
            farmDeletionService.deleteUser(user);
        }

        log.info("Account {} deleted by self-service", userId);
    }

    @Override
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        String token = passwordResetService.initiateReset(request.getEmail());
        String msg = "If an account exists for " + request.getEmail()
                + ", a password reset link has been sent.";
        if (!exposeResetToken || token == null) {
            return new ForgotPasswordResponse(msg, null, null);
        }
        return new ForgotPasswordResponse(msg, token, resetTokenTtlSeconds);
    }

    @Override
    public void resetPassword(ResetPasswordRequest request) {
        passwordResetService.resetPassword(request.getToken(), request.getNewPassword());
    }
}