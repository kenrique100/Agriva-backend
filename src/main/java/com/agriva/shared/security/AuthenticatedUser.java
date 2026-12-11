package com.agriva.shared.security;

import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        UUID farmId,
        String email,
        String username,
        String role,
        String jti
) {
    public boolean isMaster() { return RoleConstants.MASTER.equals(role); }
    public boolean isAdmin()  { return RoleConstants.ADMIN.equals(role); }
    public boolean isMasterOrAdmin() { return isMaster() || isAdmin(); }
    public boolean isSubUser() { return RoleConstants.SUB_USER.equals(role); }
}