package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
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
    private static final int BOOST_STRAFE = 0;
    private static final int BOOST_FORWARD = 1;
    private static final int BOOST_BOTH = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_ADAPTIVE, "NORMAL", "ADAPTIVE"));
    private final Setting factor = add(Setting.number("factor", 1.0, 0.5, 1.5, 0.05));
    private final Setting adaptiveBoost = add(Setting.number("adaptive_boost", 0.25, 0.0, 1.0, 0.05)
            .visibleWhen(() -> mode.asMode() == MODE_ADAPTIVE));
    private final Setting boostMode = add(Setting.mode("boost_mode", BOOST_STRAFE, "STRAFE", "FORWARD", "BOTH")
            .visibleWhen(() -> mode.asMode() == MODE_ADAPTIVE));
    private final Setting airStrength = add(Setting.number("air_strength", 1.0, 0.0, 1.5, 0.05));
    private final Setting groundStrength = add(Setting.number("ground_strength", 1.0, 0.0, 1.5, 0.05));
    private final Setting onlyWhileAirborne = add(Setting.bool("only_while_airborne", false));
    private final Setting strictMovement = add(Setting.bool("strict_movement", false));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));

    private Rng rng = new Rng();

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "strafe";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /**
     * Adjusts the given raw input. When the module is disabled the input is returned unchanged.
     *
     * @param forwardPressed forward movement component (0 when not pressed)
     * @param strafePressed  sideways movement component (0 when not pressed)
     * @return a new {@code {forward, strafe}} pair
     */
    public double[] adjustMotion(double forwardPressed, double strafePressed) {
        return adjustMotion(forwardPressed, strafePressed, false);
    }

    /**
     * Adjusts input while taking the airborne/ground context into account.
     *
     * @param forwardPressed forward movement component
     * @param strafePressed  sideways movement component
     * @param onGround       whether the player is on the ground
     * @return a new {@code {forward, strafe}} pair
     */
    public double[] adjustMotion(double forwardPressed, double strafePressed, boolean onGround) {
        if (!isEnabled()) {
            return new double[] {forwardPressed, strafePressed};
        }
        if (onlyWhileAirborne.asBool() && onGround) {
            return new double[] {forwardPressed, strafePressed};
        }
        if (chance.asNumber() < 100.0 && !rng.chance(chance.asNumber() / 100.0)) {
            return new double[] {forwardPressed, strafePressed};
        }
        double strength = onGround ? groundStrength.asNumber() : airStrength.asNumber();
        double f = factor.asNumber() * strength;
        double forward = forwardPressed * f;
        double strafe = strafePressed * f;
        if (mode.asMode() == MODE_ADAPTIVE && forwardPressed != 0.0 && strafePressed != 0.0) {
            double boost = adaptiveBoost.asNumber();
            if (boostMode.asMode() == BOOST_STRAFE || boostMode.asMode() == BOOST_BOTH) {
                strafe = strafePressed * (strength + boost * f);
            }
            if (boostMode.asMode() == BOOST_FORWARD || boostMode.asMode() == BOOST_BOTH) {
                forward = forwardPressed * (strength + boost * f);
            }
        }
        return new double[] {forward, strafe};
    }

    /** Clears horizontal motion when strict movement is enabled and no keys are pressed. */
    public double[] applyStrictMovement(double motionX, double motionZ, boolean moving) {
        if (isEnabled() && strictMovement.asBool() && !moving) {
            return new double[] {0.0, 0.0};
        }
        return new double[] {motionX, motionZ};
    }

    /** Returns whether strict movement is enabled. */
    public boolean strictMovementEnabled() {
        return strictMovement.asBool();
    }
}
