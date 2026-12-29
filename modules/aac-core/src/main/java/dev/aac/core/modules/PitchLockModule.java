package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Locks the view to the horizon or limits pitch to a configurable range. */
public final class PitchLockModule extends AacModule {
    private static final int MODE_OFF = 0;
    private static final int MODE_LOCK = 1;
    private static final int MODE_RANGE = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_OFF, "OFF", "LOCK", "RANGE"));
    private final Setting min = add(Setting.number("min", -90.0, -90.0, 90.0, 5.0)
            .visibleWhen(() -> mode.asMode() == MODE_RANGE));
    private final Setting max = add(Setting.number("max", 90.0, -90.0, 90.0, 5.0)
            .visibleWhen(() -> mode.asMode() == MODE_RANGE));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "pitch_lock";
    }

    /**
     * Returns the adjusted pitch in degrees. The game bridge calls this method
     * every tick and writes the result back to the player's view.
     */
    public float applyPitch(float currentPitch) {
        if (!isEnabled() || mode.asMode() == MODE_OFF) {
            return Math.max(-90.0f, Math.min(90.0f, currentPitch));
        }
        if (mode.asMode() == MODE_LOCK) {
            return 0.0f;
        }
        float a = (float) min.asNumber();
        float b = (float) max.asNumber();
        float lower = Math.min(a, b);
        float upper = Math.max(a, b);
        return Math.max(lower, Math.min(upper, currentPitch));
    }
}
