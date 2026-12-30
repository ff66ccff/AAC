package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Stores the desired brightness behavior without changing the game directly. */
public final class FullbrightModule extends AacModule {
    private static final int MODE_GAMMA = 0;
    private static final int MODE_NIGHT_VISION = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_GAMMA, "GAMMA", "NIGHT_VISION"));
    private final Setting gamma = add(Setting.number("gamma", 10.0, 1.0, 16.0, 0.5)
            .visibleWhen(() -> mode.asMode() == MODE_GAMMA));
    private final Setting nightVision = add(Setting.bool("night_vision", true)
            .visibleWhen(() -> mode.asMode() == MODE_NIGHT_VISION));
    private final Setting smooth = add(Setting.bool("smooth", false));
    private final Setting transitionSpeed = add(Setting.number("transition_speed", 0.5, 0.05, 2.0, 0.05)
            .visibleWhen(() -> smooth.asBool()));
    private final Setting restoreGamma = add(Setting.bool("restore_gamma", true));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "fullbright";
    }

    @Override
    protected void onDisable() {
        // This module has no retained runtime state; settings remain user-controlled.
    }

    @Override
    public void onWorldLeave(GameApi game) {
        // This module has no retained runtime state; settings remain user-controlled.
    }

    /** Returns the gamma value requested by the current enabled mode. */
    public float targetGamma() {
        if (!isEnabled()) {
            return 1.0f;
        }
        return mode.asMode() == MODE_NIGHT_VISION ? 16.0f : (float) gamma.asNumber();
    }

    /** Returns the gamma value a game adapter should apply to the original value. */
    public float gammaToApply(float originalGamma) {
        if (!isEnabled()) {
            return originalGamma;
        }
        if (mode.asMode() == MODE_NIGHT_VISION) {
            return 16.0f;
        }
        return Math.max(originalGamma, (float) gamma.asNumber());
    }

    /**
     * Advances gamma from the current value toward the configured target using the
     * transition speed as a fraction of the remaining distance per call.
     */
    public float applySmoothGamma(float currentGamma, float originalGamma) {
        float target = mode.asMode() == MODE_NIGHT_VISION ? 16.0f : (float) gamma.asNumber();
        if (!smooth.asBool()) {
            return target;
        }
        float speed = (float) transitionSpeed.asNumber();
        float next = currentGamma + (target - currentGamma) * Math.min(1.0f, speed);
        if (Math.abs(target - next) < 0.001f) {
            return target;
        }
        return Math.max(originalGamma, next);
    }

    /** Returns whether smoothed gamma transitions are requested. */
    public boolean smoothGamma() {
        return smooth.asBool();
    }

    /** Returns the smoothing responsiveness between 0.05 and 2.0. */
    public float transitionSpeed() {
        return (float) transitionSpeed.asNumber();
    }

    /** Returns whether the bridge should restore the original gamma after disabling. */
    public boolean restoreGamma() {
        return restoreGamma.asBool();
    }

    /** Returns whether night vision is requested by the enabled mode and setting. */
    public boolean wantsNightVision() {
        return isEnabled() && mode.asMode() == MODE_NIGHT_VISION && nightVision.asBool();
    }
}
