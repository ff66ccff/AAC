package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a knockback scaling decision for the game bridge. */
public final class VelocityModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;

    private final Setting horizontal = add(Setting.number("horizontal", 75.0, 0.0, 100.0, 5.0));
    private final Setting vertical = add(Setting.number("vertical", 100.0, 0.0, 100.0, 5.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));

    private Rng rng = new Rng();

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "velocity";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns whether the bridge should apply the configured velocity scaling. */
    public boolean shouldModify(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        return rng.chance(chance.asNumber() / 100.0);
    }

    /** Returns scaled motion as {@code {x, z, y}} without changing the input values. */
    public double[] modify(double motionX, double motionZ, double motionY) {
        double[] multiplier = currentMultiplier();
        return new double[] {
                motionX * multiplier[0],
                motionZ * multiplier[0],
                motionY * multiplier[1]
        };
    }

    /** Returns the current horizontal and vertical multipliers. */
    public double[] currentMultiplier() {
        double horizontalFactor = horizontal.asNumber() / 100.0;
        if (mode.asMode() == MODE_LEGIT) {
            horizontalFactor += rng.range(-0.03, 0.03);
        }
        horizontalFactor = clamp(horizontalFactor, 0.0, 1.0);
        return new double[] {horizontalFactor, vertical.asNumber() / 100.0};
    }

    @Override
    public void onWorldLeave(GameApi game) {
        rng = new Rng(System.nanoTime());
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }
}
