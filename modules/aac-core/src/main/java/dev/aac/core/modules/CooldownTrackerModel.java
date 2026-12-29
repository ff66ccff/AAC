package dev.aac.core.modules;

import java.util.HashMap;
import java.util.Map;

/** Tracks per-key cooldowns using client tick values. */
public final class CooldownTrackerModel {
    private final Map<String, Long> lastTick = new HashMap<String, Long>();

    /**
     * Returns whether the key is ready and records the current tick when it is.
     * A null or blank key is invalid and returns false. Non-positive cooldowns are
     * treated as no cooldown, but a valid key is still recorded.
     */
    public boolean ready(String key, long nowTick, int cooldownTicks) {
        if (!isValidKey(key)) {
            return false;
        }
        if (cooldownTicks <= 0) {
            lastTick.put(key, Long.valueOf(nowTick));
            return true;
        }
        Long previous = lastTick.get(key);
        if (previous != null && isCooling(previous.longValue(), nowTick, cooldownTicks)) {
            return false;
        }
        lastTick.put(key, Long.valueOf(nowTick));
        return true;
    }

    /** Returns whether a valid key has remaining cooldown ticks. */
    public boolean isOnCooldown(String key, long nowTick, int cooldownTicks) {
        if (!isValidKey(key) || cooldownTicks <= 0) {
            return false;
        }
        Long previous = lastTick.get(key);
        return previous != null && isCooling(previous.longValue(), nowTick, cooldownTicks);
    }

    /** Returns remaining cooldown ticks, or zero for an invalid or ready key. */
    public long remaining(String key, long nowTick, int cooldownTicks) {
        if (!isValidKey(key) || cooldownTicks <= 0) {
            return 0L;
        }
        Long previous = lastTick.get(key);
        if (previous == null) {
            return 0L;
        }
        long last = previous.longValue();
        if (nowTick < last) {
            return (long) cooldownTicks;
        }
        long elapsed = nowTick - last;
        if (elapsed < 0L || elapsed >= (long) cooldownTicks) {
            return 0L;
        }
        return (long) cooldownTicks - elapsed;
    }

    /** Removes the tracked tick for a key. Invalid keys are ignored. */
    public void reset(String key) {
        if (key != null) {
            lastTick.remove(key);
        }
    }

    /** Removes all tracked keys. */
    public void clear() {
        lastTick.clear();
    }

    /** Returns the number of tracked keys. */
    public int size() {
        return lastTick.size();
    }

    private static boolean isValidKey(String key) {
        return key != null && !key.trim().isEmpty();
    }

    private static boolean isCooling(long lastTick, long nowTick, int cooldownTicks) {
        if (nowTick < lastTick) {
            return true;
        }
        long elapsed = nowTick - lastTick;
        return elapsed >= 0L && elapsed < (long) cooldownTicks;
    }
}
