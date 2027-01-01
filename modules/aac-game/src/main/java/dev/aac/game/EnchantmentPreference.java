package dev.aac.game;

import dev.aac.core.modules.AutoToolModule;

import java.lang.reflect.Method;

/** Optional mapped 1.8.9 EnchantmentHelper lookups. Missing members leave ranking unchanged. */
final class EnchantmentPreference {
    private static final int PROTECTION = 0, EFFICIENCY = 32, SILK_TOUCH = 33, FORTUNE = 35;

    private EnchantmentPreference() {}

    static int tool(AutoToolModule tool, Method lookup, Object stack) {
        return (tool.preferEfficiency() ? level(lookup, EFFICIENCY, stack) : 0)
                + (tool.preferSilkTouch() ? level(lookup, SILK_TOUCH, stack) : 0)
                + (tool.preferFortune() ? level(lookup, FORTUNE, stack) : 0);
    }

    static int protection(Method lookup, Object stack) {
        return level(lookup, PROTECTION, stack);
    }

    static boolean better(boolean prefer, int protection, double score, int oldProtection, double oldScore) {
        return prefer && protection != oldProtection ? protection > oldProtection : score > oldScore;
    }

    private static int level(Method lookup, int id, Object stack) {
        if (lookup == null || stack == null) return 0;
        try {
            int level = (Integer) lookup.invoke(null, id, stack);
            return Math.max(0, Math.min(255, level));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return 0;
        }
    }
}
