package dev.aac.core.modules.combat;

import dev.aac.core.human.Rng;

/**
 * Scales horizontal and vertical motion with one chance check per vector.
 * All percentages are clamped to [0, 100] and default to 100 for NaN.
 */
public final class VelocityMathModel {
    private double horizontal = 100.0;
    private double vertical = 100.0;
    private double chance = 100.0;

    /** Sets the percentage of X and Z motion to retain. */
    public void setHorizontal(double pct) {
        horizontal = clampPercent(pct);
    }

    /** Sets the percentage of Y motion to retain. */
    public void setVertical(double pct) {
        vertical = clampPercent(pct);
    }

    /** Sets the percentage chance of applying both scaling factors. */
    public void setChance(double pct) {
        chance = clampPercent(pct);
    }

    public double horizontal() { return horizontal; }

    public double vertical() { return vertical; }

    public double chance() { return chance; }

    /** Returns false without a random source. Only intermediate chances consume a draw. */
    public boolean shouldApply(Rng rng) {
        return rng != null && rng.chance(chance / 100.0);
    }

    /** Returns motion in X, Y, Z order, unchanged if the chance check fails. */
    public double[] apply(double motionX, double motionY, double motionZ, Rng rng) {
        if (!shouldApply(rng)) {
            return new double[] {motionX, motionY, motionZ};
        }
        return new double[] {
                motionX * horizontal / 100.0,
                motionY * vertical / 100.0,
                motionZ * horizontal / 100.0
        };
    }

    private static double clampPercent(double pct) {
        return Double.isNaN(pct) ? 100.0 : Math.max(0.0, Math.min(100.0, pct));
    }
}
