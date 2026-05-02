package com.wanyue.common.web;

import java.util.UUID;

public final class RequestIdHolder {
    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private RequestIdHolder() {
    }

    public static void set(String requestId) {
        CURRENT.set(requestId);
    }

    public static String get() {
        String requestId = CURRENT.get();
        if (requestId == null) {
            requestId = UUID.randomUUID().toString();
            CURRENT.set(requestId);
        }
        return requestId;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
