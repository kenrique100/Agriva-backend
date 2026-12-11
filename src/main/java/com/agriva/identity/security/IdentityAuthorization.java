package com.agriva.identity.security;

import com.agriva.identity.models.entity.User;
import com.agriva.shared.security.AuthenticatedUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class IdentityAuthorization {

    public boolean canAccessUser(AuthenticatedUser principal, User target) {
        if (principal == null || target == null) return false;
        if (principal.isAdmin()) return true;
        if (principal.userId().equals(target.getId())) return true;
        return principal.isMaster()
                && target.getFarmId() != null
                && target.getFarmId().equals(principal.farmId());
    }

    public boolean canManageFarmUsers(UUID callerFarmId, User target) {
        if (callerFarmId == null || target == null) return false;
        return callerFarmId.equals(target.getFarmId());
    }

    public void assertCanAccessUser(AuthenticatedUser principal, User target) {
        if (!canAccessUser(principal, target)) {
            throw new AccessDeniedException("You cannot access this user");
        }
    }
}