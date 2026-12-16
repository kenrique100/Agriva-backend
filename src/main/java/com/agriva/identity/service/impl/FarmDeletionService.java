package com.agriva.identity.service.impl;

import com.agriva.identity.events.UserDeletedEvent;
import com.agriva.identity.models.entity.User;
import com.agriva.identity.port.FarmDeletionPort;
import com.agriva.identity.port.UserFarmPort;
import com.agriva.identity.port.UserPersonnelPort;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.identity.service.RefreshTokenService;
import com.agriva.identity.service.TokenBlacklistService;
import com.agriva.shared.events.FarmDeletedEvent;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FarmDeletionService {

    private final AuthRepository authRepository;
    private final UserFarmPort farmPort;
    private final List<FarmDeletionPort> farmDeletionPorts;
    private final UserPersonnelPort personnelPort;
    private final TokenBlacklistService tokenBlacklistService;
    private final RefreshTokenService refreshTokenService;
    private final JwtUtil jwtUtil;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void deleteFarm(UUID farmId) {
        farmPort.getFarmName(farmId)
                .orElseThrow(() -> new BusinessException("Farm not found with ID: " + farmId));

        List<User> farmUsers = authRepository.findByFarmIdLive(farmId);

        for (FarmDeletionPort port : farmDeletionPorts) {
            port.deleteFarmData(farmId);
        }

        LocalDateTime now = LocalDateTime.now();
        for (User u : farmUsers) {
            softDeleteUser(u, now);
        }

        farmPort.softDeleteFarm(farmId);
        eventPublisher.publishEvent(new FarmDeletedEvent(farmId));

        log.info("Deleted farm {} with {} users", farmId, farmUsers.size());
    }

    @Transactional
    public void deleteUser(User user) {
        softDeleteUser(user, LocalDateTime.now());
        log.info("Soft-deleted user {}", user.getId());
    }

    private void softDeleteUser(User user, LocalDateTime now) {
        personnelPort.deactivatePersonnelForUser(user.getId());
        user.setDeletedAt(now);
        authRepository.save(user);
        tokenBlacklistService.blacklistAllForUser(user.getId(), jwtUtil.getAccessTtlSeconds());
        refreshTokenService.revokeAllForUser(user.getId());
        eventPublisher.publishEvent(new UserDeletedEvent(user.getId(), user.getFarmId()));
    }
}