package dev.aac.core.modules.combat;

import dev.aac.core.human.Rng;

/** Decides whether to jump after damage based on elapsed time, hurt time and chance. */
public final class JumpResetTimingModel {
    private int delayMs;
    private int minHurtTime;
    private int maxHurtTime;
    private double chance;

    /** Creates a model with the default jump conditions. */
    public JumpResetTimingModel() {
        reset();
    }

    /** Sets the delay after damage, clamped to 0..1000 milliseconds. */
    public void setDelayMs(int ms) {
        delayMs = Math.max(0, Math.min(1000, ms));
    }

    /** Clamps both hurt times to 0..10 and orders the inclusive bounds. */
    public void setHurtRange(int min, int max) {
        int first = Math.max(0, Math.min(10, min));
        int second = Math.max(0, Math.min(10, max));
        minHurtTime = Math.min(first, second);
        maxHurtTime = Math.max(first, second);
    }

    /** Sets the jump chance as a percentage from 0 to 100. */
    public void setChance(double pct) {
        chance = Double.isNaN(pct) ? 0.0 : Math.max(0.0, Math.min(100.0, pct));
    }

    /** Checks timing before rolling the chance. A null random source always passes the roll. */
    public boolean shouldJump(long damageMillis, long nowMillis, int hurtTime, Rng rng) {
        if (nowMillis < damageMillis || nowMillis - damageMillis < delayMs) {
            return false;
        }
        if (hurtTime < minHurtTime || hurtTime > maxHurtTime) {
            return false;
        }
        return rng == null || rng.chance(chance / 100.0);
    }

    /** Restores the default delay, hurt time range and chance. */
    public void reset() {
        delayMs = 100;
        minHurtTime = 0;
        maxHurtTime = 10;
        chance = 100.0;
    }
}
