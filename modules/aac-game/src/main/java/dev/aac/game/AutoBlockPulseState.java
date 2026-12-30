package dev.aac.game;

/**
 * Small packet rhythm state machine for AutoBlock INTERACT/DUAL modes. After the initial
 * blocking burst it schedules a few spaced interact/swing pulses, then returns to idle.
 */
final class AutoBlockPulseState {
    private final int maxPulses;
    private final int intervalTicks;
    private int remaining;
    private long nextTick = Long.MIN_VALUE;

    AutoBlockPulseState() {
        this(3, 2);
    }

    AutoBlockPulseState(int maxPulses, int intervalTicks) {
        this.maxPulses = Math.max(0, maxPulses);
        this.intervalTicks = Math.max(1, intervalTicks);
    }

    void arm(long tick, boolean continuous) {
        if (!continuous) {
            reset();
            return;
        }
        remaining = maxPulses;
        nextTick = maxPulses > 0 ? tick + intervalTicks : Long.MIN_VALUE;
    }

    boolean due(long tick) {
        return remaining > 0 && nextTick != Long.MIN_VALUE && tick >= nextTick;
    }

    void consume(long tick) {
        if (remaining <= 0) return;
        remaining--;
        nextTick = remaining > 0 ? tick + intervalTicks : Long.MIN_VALUE;
    }

    boolean active() {
        return remaining > 0;
    }

    void reset() {
        remaining = 0;
        nextTick = Long.MIN_VALUE;
    }

    int remainingForTests() {
        return remaining;
    }
}
