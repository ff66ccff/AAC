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

    /** Returns whether night vision is requested by the enabled mode and setting. */
    public boolean wantsNightVision() {
        return isEnabled() && mode.asMode() == MODE_NIGHT_VISION && nightVision.asBool();
    }
}
