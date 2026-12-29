package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/**
 * Movement helper that adjusts raw sideways/forward input before it is fed to the game. Since
 * {@code GameApi} exposes no strafe control yet, the module is a pure function: in
 * {@code ADAPTIVE} mode the perpendicular component is boosted slightly while the player is
 * also moving forward, and scaled by {@code factor}; {@code NORMAL} mode returns the input
 * scaled by {@code factor} unchanged.
 */
public final class StrafeModule extends AacModule {
    private static final int MODE_NORMAL = 0;
    private static final int MODE_ADAPTIVE = 1;
    /** Fraction of the factor applied as an extra boost when both axes are pressed. */
    private static final double ADAPTIVE_BOOST = 0.25;

    private final Setting mode = add(Setting.mode("mode", MODE_ADAPTIVE, "NORMAL", "ADAPTIVE"));
    private final Setting factor = add(Setting.number("factor", 1.0, 0.5, 1.5, 0.05));

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "strafe";
    }

    /**
     * Adjusts the given raw input. When the module is disabled the input is returned unchanged.
     *
     * @param forwardPressed forward movement component (0 when not pressed)
     * @param strafePressed  sideways movement component (0 when not pressed)
     * @return a new {@code {forward, strafe}} pair
     */
    public double[] adjustMotion(double forwardPressed, double strafePressed) {
        if (!isEnabled()) {
            return new double[] {forwardPressed, strafePressed};
        }
        double f = factor.asNumber();
        double forward = forwardPressed * f;
        double strafe = strafePressed * f;
        if (mode.asMode() == MODE_ADAPTIVE && forwardPressed != 0.0 && strafePressed != 0.0) {
            strafe = strafePressed * (1.0 + ADAPTIVE_BOOST * f);
        }
        return new double[] {forward, strafe};
    }
}
