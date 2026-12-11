package com.agriva.identity.utils;

public final class IdentityConstants {

    public static final String LOGIN_FAIL_KEY_PREFIX = "agriva:auth:loginfail:";
    public static final String DELETION_CONFIRMATION = "DELETE_MY_ACCOUNT";
    public static final String DUMMY_HASH =
            "$2a$12$C6UzMDM.H6dfI/f/IKcEeO7ZBvnpCL6VgIi89oBW3eZ6y2r6WJZWi";
    public static final long LOCKOUT_MINUTES = 15L;

    private IdentityConstants() {
    }
}