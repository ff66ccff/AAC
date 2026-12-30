package dev.aac.game;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Optional snapshot reads. Never retain world objects or invent a stack size. */
final class RenderFacts {
    private RenderFacts() { }

    static double yawTo(double dx, double dz) {
        if (!Double.isFinite(dx) || !Double.isFinite(dz) || dx == 0.0 && dz == 0.0) return Double.NaN;
        return Math.toDegrees(Math.atan2(-dx, dz));
    }

    static int count(Field size, Object stack) {
        if (size == null || stack == null) return -1;
        try {
            return size.getInt(stack);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return -1;
        }
    }

    static boolean visible(Method sight, Object viewer, Object entity) {
        if (sight == null || viewer == null || entity == null) return false;
        try {
            return Boolean.TRUE.equals(sight.invoke(viewer, entity));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    static Object read(Method getter, Object target) {
        if (getter == null || target == null) return null;
        try {
            return getter.invoke(target);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    static double number(Method getter, Object target, double fallback) {
        Object value = read(getter, target);
        if (!(value instanceof Number)) return fallback;
        double result = ((Number) value).doubleValue();
        return Double.isFinite(result) ? result : fallback;
    }

    static String itemLabel(EspTarget target, boolean name, boolean count) {
        String label = name && target.name != null ? target.name.trim() : "";
        if (!count || target.count < 1) return label;
        return (label.isEmpty() ? "" : label + " ") + "x" + target.count;
    }
}
