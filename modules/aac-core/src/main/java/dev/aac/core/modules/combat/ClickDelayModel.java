package dev.aac.core.modules.combat;

import dev.aac.core.human.Rng;

/** Tracks a randomized click cooldown within a configurable clicks-per-second range. */
public final class ClickDelayModel {
    private int minClicks = 8;
    private int maxClicks = 12;
    private boolean enabled = true;
    private long lastClickNanos;
    private int nextDelayMs;
    private boolean hasClicked;
    private Rng rng = new Rng();

    /** Sets click bounds, clamping them to 1..30 and sorting the result. */
    public void setRange(int min, int max) {
        int lower = clamp(min);
        int upper = clamp(max);
        minClicks = Math.min(lower, upper);
        maxClicks = Math.max(lower, upper);
    }

    /** Returns the minimum clicks-per-second bound. */
    public int min() {
        return minClicks;
    }

    /** Returns the maximum clicks-per-second bound. */
    public int max() {
        return maxClicks;
    }

    /** Enables or disables click delay enforcement. */
    public void setEnabled(boolean value) {
        enabled = value;
    }

    /** Returns whether click delay enforcement is enabled. */
    public boolean enabled() {
        return enabled;
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Clears click history and the pending delay. */
    public void reset() {
        lastClickNanos = 0L;
        nextDelayMs = 0;
        hasClicked = false;
    }

    /** Returns the remaining cooldown in milliseconds, or zero when ready. */
    public int clicksUntilNext(long nanoTime) {
        if (!enabled || !hasClicked) {
            return 0;
        }
        long elapsed = nanoTime - lastClickNanos;
        long remainingNanos = (long) nextDelayMs * 1_000_000L - elapsed;
        if (remainingNanos <= 0L) {
            return 0;
        }
        return (int) ((remainingNanos + 999_999L) / 1_000_000L);
    }

    /** Returns whether a click is allowed at the given time. */
    public boolean canClick(long nanoTime) {
        return clicksUntilNext(nanoTime) == 0;
    }

    /** Records a click if its cooldown has elapsed. */
    public boolean onClick(long nanoTime) {
        if (!canClick(nanoTime)) {
            return false;
        }
        lastClickNanos = nanoTime;
        nextDelayMs = rng.rangeInt(minClicks, maxClicks) * 50;
        hasClicked = true;
        return true;
    }

    private static int clamp(int value) {
        return Math.max(1, Math.min(30, value));
    }
}
