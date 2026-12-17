package com.testlum.testing.framework.util;

public class WebhookUrlUtil {

    /**
     * Leading slash, no trailing slash (except the root path).
     */
    public static String normalizePath(final String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        String normalized = path.startsWith("/") ? path : "/" + path;
        while (normalized.length() > 1 && normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }
}
