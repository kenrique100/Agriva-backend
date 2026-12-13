package com.agriva.fishery.util;

import com.agriva.shared.port.PersonnelLookupPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class FisheryPersonnelResolver {

    private final PersonnelLookupPort personnelLookupPort;

    public String resolveName(UUID userId) {
        if (userId == null) return "N/A";
        return personnelLookupPort.findByUserId(userId)
                .map(PersonnelLookupPort.PersonnelInfo::name)
                .orElse("deleted-user");
    }

    public Map<UUID, String> resolveNames(Collection<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) return Map.of();
        Set<UUID> distinct = userIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, String> out = new HashMap<>();
        for (UUID uid : distinct) {
            personnelLookupPort.findByUserId(uid).ifPresent(p -> out.put(uid, p.name()));
        }
        return out;
    }
}