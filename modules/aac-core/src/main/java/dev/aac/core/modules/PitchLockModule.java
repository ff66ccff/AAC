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
    private final Setting lockPitch = add(Setting.number("lock_pitch", 0.0, -90.0, 90.0, 5.0)
            .visibleWhen(() -> mode.asMode() == MODE_LOCK));
    private final Setting smooth = add(Setting.bool("smooth", false));
    private final Setting smoothSpeed = add(Setting.number("smooth_speed", 0.5, 0.05, 1.0, 0.05)
            .visibleWhen(() -> smooth.asBool()));
    private final Setting invert = add(Setting.bool("invert", false));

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
        float target = targetPitch(currentPitch);
        return invert.asBool() ? -target : target;
    }

    /** Returns pitch adjusted with optional smoothing from the previous tick value. */
    public float applySmoothPitch(float currentPitch, float previousPitch) {
        float target = applyPitch(currentPitch);
        if (!isEnabled() || !smooth.asBool()) {
            return target;
        }
        float speed = (float) smoothSpeed.asNumber();
        return previousPitch + (target - previousPitch) * speed;
    }

    /** Returns the unsmoothed target pitch before optional inversion. */
    public float targetPitch(float currentPitch) {
        if (!isEnabled() || mode.asMode() == MODE_OFF) {
            return Math.max(-90.0f, Math.min(90.0f, currentPitch));
        }
        if (mode.asMode() == MODE_LOCK) {
            return (float) lockPitch.asNumber();
        }
        float a = (float) min.asNumber();
        float b = (float) max.asNumber();
        float lower = Math.min(a, b);
        float upper = Math.max(a, b);
        return Math.max(lower, Math.min(upper, currentPitch));
    }

    /** Returns whether smoothed pitch transitions are enabled. */
    public boolean smooth() {
        return smooth.asBool();
    }

    /** Returns whether pitch inversion is enabled. */
    public boolean inverted() {
        return invert.asBool();
    }

    /** Returns the configured fixed pitch for LOCK mode. */
    public float lockPitch() {
        return (float) lockPitch.asNumber();
    }
}
