package dev.aac.game;

import dev.aac.core.AacLog;
import java.lang.reflect.Field;

/** Reset the last applied multiplier even if the world or normal tick path is unavailable. */
final class PanicCleanup {
    private PanicCleanup() { }

    static void resetTimer(Object client, Field timerField, Field speed) {
        if (client == null || timerField == null || speed == null) return;
        try {
            Object timer = timerField.get(client);
            if (timer != null) speed.setFloat(timer, 1.0f);
        } catch (IllegalAccessException | RuntimeException ignored) {
            AacLog.warn("Could not restore timer on panic");
        }
    }
}
