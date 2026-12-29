package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides refill threshold and slot selection decisions for the game bridge. */
public final class RefillModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_SMART = 1;
    private static final long NO_REFILL_TICK = -1000L;

    private final Setting mode = add(Setting.mode("mode", MODE_SMART, "LEGIT", "SMART"));
    private final Setting threshold = add(Setting.number("threshold", 8.0, 1.0, 64.0, 1.0));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 20.0, 1.0));

    private long lastRefillTick = NO_REFILL_TICK;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "refill";
    }

    /** Returns the configured refill mode. */
    public String mode() {
        return mode.asModeName();
    }

    /** Returns the first occupied slot at or after startSlot, wrapping around the array. */
    public int nextSlot(int[] itemCounts, int startSlot, GameApi game) {
        if (itemCounts == null || itemCounts.length == 0) {
            return -1;
        }
        int start = startSlot % itemCounts.length;
        if (start < 0) {
            start += itemCounts.length;
        }
        for (int offset = 0; offset < itemCounts.length; offset++) {
            int slot = (start + offset) % itemCounts.length;
            if (itemCounts[slot] > 0) {
                if (game != null) {
                    lastRefillTick = game.tickCount();
                }
                return slot;
            }
        }
        return -1;
    }

    /** Returns whether the current item count is below threshold and the delay has elapsed. */
    public boolean shouldRefill(int totalItems, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || totalItems >= threshold.asInt()) {
            return false;
        }
        long tick = game.tickCount();
        if (lastRefillTick != NO_REFILL_TICK && tick - lastRefillTick < delay.asInt()) {
            return false;
        }
        lastRefillTick = tick;
        return true;
    }

    @Override
    protected void onDisable() {
        lastRefillTick = NO_REFILL_TICK;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastRefillTick = NO_REFILL_TICK;
    }
}
