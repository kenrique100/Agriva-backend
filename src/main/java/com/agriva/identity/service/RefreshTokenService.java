package com.agriva.identity.service;

import java.util.UUID;

public interface RefreshTokenService {

    String issue(UUID userId);

    UUID consumeAndRotate(String rawToken);

    void revokeAllForUser(UUID userId);
}