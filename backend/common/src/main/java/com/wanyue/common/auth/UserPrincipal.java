package com.wanyue.common.auth;

public record UserPrincipal(long userId, String roleType, String loginMethod, Long loginAtEpochSeconds) {
}
