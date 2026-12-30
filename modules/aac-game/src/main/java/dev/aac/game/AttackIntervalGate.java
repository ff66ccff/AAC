package dev.aac.game;

import dev.aac.core.human.Rng;

/**
 * SilentAura attack cadence helper: enforces the configured delay and occasionally adds one
 * extra jitter tick so consecutive attacks do not land on a perfectly periodic grid.
 */
final class AttackIntervalGate {
    private final Rng rng;
    private final double jitterChance;
    private long nextAllowedTick = Long.MIN_VALUE;

    AttackIntervalGate() {
        this(new Rng(), 0.35);
    }

    AttackIntervalGate(Rng rng, double jitterChance) {
        this.rng = rng == null ? new Rng() : rng;
        this.jitterChance = Math.max(0.0, Math.min(1.0, jitterChance));
    }

    boolean ready(long tick) {
        return nextAllowedTick == Long.MIN_VALUE || tick >= nextAllowedTick;
    }

    void accept(long tick, int baseDelayTicks) {
        int base = Math.max(0, baseDelayTicks);
        int jitter = base > 0 && rng.chance(jitterChance) ? 1 : 0;
        nextAllowedTick = tick + base + jitter;
    }

    void reset() {
        nextAllowedTick = Long.MIN_VALUE;
    }

    long nextAllowedTickForTests() {
        return nextAllowedTick;
    }
}
