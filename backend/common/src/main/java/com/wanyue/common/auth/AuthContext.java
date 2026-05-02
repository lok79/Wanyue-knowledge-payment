package com.wanyue.common.auth;

public final class AuthContext {
    private static final ThreadLocal<UserPrincipal> CURRENT = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(UserPrincipal principal) {
        CURRENT.set(principal);
    }

    public static UserPrincipal current() {
        return CURRENT.get();
    }

    public static long currentUserId() {
        UserPrincipal principal = CURRENT.get();
        if (principal == null) {
            throw new IllegalStateException("No authenticated principal in current request");
        }
        return principal.userId();
    }

    public static Long currentUserIdOrNull() {
        UserPrincipal principal = CURRENT.get();
        return principal == null ? null : principal.userId();
    }

    public static String currentRoleTypeOrNull() {
        UserPrincipal principal = CURRENT.get();
        return principal == null ? null : principal.roleType();
    }

    public static String currentLoginMethodOrNull() {
        UserPrincipal principal = CURRENT.get();
        return principal == null ? null : principal.loginMethod();
    }

    public static Long currentLoginAtEpochSecondsOrNull() {
        UserPrincipal principal = CURRENT.get();
        return principal == null ? null : principal.loginAtEpochSeconds();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
