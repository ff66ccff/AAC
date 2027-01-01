package dev.aac.core.modules.hud;

import java.util.Locale;

/** Stores the latest attack reach and exposes it as a fading HUD line. */
public final class ReachDisplayModel {
    private static final long NANOS_PER_SECOND = 1000000000L;

    private double distance;
    private long lastAttackNanos;
    private boolean showSeconds = true;
    private boolean showLabel = true;
    private int decimals = 2;
    private double fadeSeconds = 2.0;

    /** Records the distance and time of the latest attack. */
    public void onAttack(double distance, long nanoTime) {
        this.distance = distance;
        this.lastAttackNanos = nanoTime;
    }

    /** Clears the displayed attack after the configured fade duration. */
    public void tick(long nanoTime) {
        if (lastAttackNanos > 0L
                && (double) (nanoTime - lastAttackNanos) > fadeSeconds * NANOS_PER_SECOND) {
            distance = 0.0;
            lastAttackNanos = 0L;
        }
    }

    public double distance() { return distance; }

    /** Fraction of the lifetime remaining. Idle placeholder text stays readable. */
    public double opacity(long nanoTime) {
        if (distance <= 0 || lastAttackNanos <= 0 || nanoTime <= lastAttackNanos) return 1;
        return Math.max(0, 1 - (nanoTime - lastAttackNanos) / (fadeSeconds * NANOS_PER_SECOND));
    }

    /** Builds the current reach line at the supplied time. */
    public String line(long nanoTime) {
        if (distance <= 0.0) {
            return showLabel ? "Reach --" : "--";
        }
        String result = String.format(Locale.ROOT, "%." + decimals + "f",
                Double.valueOf(distance));
        if (showSeconds && lastAttackNanos > 0L) {
            double elapsed = (double) (nanoTime - lastAttackNanos) / NANOS_PER_SECOND;
            result += String.format(Locale.ROOT, " %.2fs", Double.valueOf(elapsed));
        }
        return showLabel ? "Reach " + result : result;
    }

    /** Clears the current attack measurement. */
    public void reset() {
        distance = 0.0;
        lastAttackNanos = 0L;
    }

    public void setShowSeconds(boolean value) {
        showSeconds = value;
    }

    public boolean showSeconds() {
        return showSeconds;
    }

    /** Controls whether the Reach label is included. */
    public void setShowLabel(boolean value) {
        showLabel = value;
    }

    public boolean showLabel() {
        return showLabel;
    }

    /** Sets decimal places used for the distance, clamped to 0..4. */
    public void setDecimals(int value) {
        decimals = Math.max(0, Math.min(4, value));
    }

    public int decimals() {
        return decimals;
    }

    /** Sets the fade duration in seconds, clamped to zero for invalid values. */
    public void setFadeSeconds(double value) {
        fadeSeconds = Double.isNaN(value) || value < 0.0 ? 0.0 : value;
    }

    public double fadeSeconds() {
        return fadeSeconds;
    }
}
