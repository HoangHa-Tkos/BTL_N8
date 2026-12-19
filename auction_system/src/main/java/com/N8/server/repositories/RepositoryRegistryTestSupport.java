package com.N8.server.repositories;

import java.lang.reflect.Field;

/**
 * Reset RepositoryRegistry chỉ phục vụ kiểm thử.
 * Không thay đổi code production.
 */
public final class RepositoryRegistryTestSupport {

    private RepositoryRegistryTestSupport() {
    }

    public static void reset() throws ReflectiveOperationException {

        Class<?> registry = Class.forName(
                "com.N8.server.repositories.RepositoryRegistry"
        );

        resetField(registry, "sharedIdentityMap");
        resetField(registry, "bidderRepository");
        resetField(registry, "sellerRepository");
    }

    private static void resetField(
            Class<?> type,
            String fieldName
    ) throws ReflectiveOperationException {

        Field field = type.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(null, null);
    }
}
