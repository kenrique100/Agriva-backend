package com.agriva.identity.utils;

import com.agriva.identity.models.entity.User;
import com.agriva.shared.models.ref.UserRef;

public final class UserHelper {

    private UserHelper() {
    }

    public static UserRef toRef(User u) {
        return new UserRef(
                u.getId(), u.getEmail(), u.getUsername(), u.getRole(), u.getFarmId(),
                u.getCreatedAt(), u.getUpdatedAt());
    }

    public static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    public static String resolveDisplayName(User user, String preferredName) {
        if (preferredName != null && !preferredName.isBlank()) return preferredName.trim();
        if (user.getUsername() != null && !user.getUsername().isBlank()) return user.getUsername();
        return user.getEmail().split("@")[0];
    }
}