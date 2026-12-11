package com.agriva.identity.adapter;

import com.agriva.identity.models.entity.User;
import com.agriva.identity.port.FinanceUserLookupPort;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.shared.models.ref.UserRef;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class FinanceUserLookupAdapter implements FinanceUserLookupPort {

    private final AuthRepository authRepository;

    @Override
    public Map<UUID, UserRef> findUsers(Collection<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) return Map.of();
        return authRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(
                        User::getId,
                        u -> new UserRef(
                                u.getId(), u.getEmail(), u.getUsername(), u.getRole(),
                                u.getFarmId(), u.getCreatedAt(), u.getUpdatedAt()),
                        (a, b) -> a));
    }
}