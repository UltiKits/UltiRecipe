package com.ultikits.plugins.recipe;

import java.lang.reflect.Field;

public final class UltiRecipeTestHelper {
    private UltiRecipeTestHelper() {
    }

    public static void setField(Object target, String fieldName, Object value) throws ReflectiveOperationException {
        for (Class<?> owner = target.getClass(); owner != null; owner = owner.getSuperclass()) {
            Field field;
            try {
                field = owner.getDeclaredField(fieldName);
            } catch (NoSuchFieldException ignored) {
                continue;
            }
            field.setAccessible(true);
            field.set(target, value);
            return;
        }
        throw new NoSuchFieldException(fieldName);
    }
}
