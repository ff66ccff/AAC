package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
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
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting itemFilter = add(Setting.text("item_filter", ""));
    private final Setting blacklist = add(Setting.text("blacklist", ""));
    private final Setting swapBack = add(Setting.bool("swap_back", true));
    private final Setting preferFullStacks = add(Setting.bool("prefer_full_stacks", true));
    private final Setting includeOffhand = add(Setting.bool("include_offhand", false));
    private final Setting autoSort = add(Setting.bool("auto_sort", false));

    private Rng rng = new Rng();
    private long lastRefillTick = NO_REFILL_TICK;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "refill";
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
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
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastRefillTick = tick;
        return true;
    }

    /** Returns the configured comma-separated item filter. */
    public String itemFilter() {
        return itemFilter.asText();
    }

    /** Returns the configured comma-separated item blacklist. */
    public String blacklist() {
        return blacklist.asText();
    }

    /** Returns whether the selected slot should be swapped back afterwards. */
    public boolean swapBack() {
        return swapBack.asBool();
    }

    /** Returns whether full stacks should be preferred over partial stacks. */
    public boolean preferFullStacks() {
        return preferFullStacks.asBool();
    }

    /** Returns whether the offhand slot may be included in refill counts. */
    public boolean includeOffhand() {
        return includeOffhand.asBool();
    }

    /** Returns whether the inventory should be auto-sorted while refilling. */
    public boolean autoSort() {
        return autoSort.asBool();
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
