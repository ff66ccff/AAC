package dev.aac.core.modules.world;

import java.util.Locale;

/** Provides simple screen-name and tick calculations for world modules. */
public final class DeathScreenModel {
    private DeathScreenModel() {
    }

    /** Returns whether the screen name identifies a death screen. */
    public static boolean isDeathScreen(String screenClassName) {
        if (screenClassName == null) {
            return false;
        }

        String name = screenClassName.toLowerCase(Locale.ROOT);
        return name.contains("guigameover") || name.contains("deathscreen");
    }

    /** Returns whether the screen name identifies a disconnect screen. */
    public static boolean isDisconnectScreen(String screenClassName) {
        if (screenClassName == null) {
            return false;
        }

        String name = screenClassName.toLowerCase(Locale.ROOT);
        return name.contains("guidisconnected") || name.contains("disconnected");
    }

    /** Returns the number of ticks since the given tick, or -1 for invalid input. */
    public static long ticksSince(long nowTick, long sinceTick) {
        if (sinceTick < 0L || nowTick < sinceTick) {
            return -1L;
        }
        return nowTick - sinceTick;
    }
}
