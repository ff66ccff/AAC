package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Selects the next eligible container slot for the game bridge to take. */
public final class ChestStealerModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "FAST"));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 20.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyValuable = add(Setting.bool("only_valuable", false));
    private final Setting minValue = add(Setting.number("min_value", 1.0, 0.0, 100.0, 1.0));
    private final Setting itemFilter = add(Setting.text("item_filter", ""));
    private final Setting onlyChests = add(Setting.bool("only_chests", true));
    private final Setting enderChest = add(Setting.bool("ender_chest", false));
    private final Setting autoClose = add(Setting.bool("auto_close", true));
    private final Setting containerRange = add(
            Setting.number("container_range", 4.5, 1.0, 8.0, 0.5));

    private Rng rng = new Rng();
    private long lastTakeTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "chest_stealer";
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns the first eligible slot at or after startSlot, wrapping once. */
    public int nextSlot(int[] itemValues, int startSlot, GameApi game) {
        if (!isEnabled() || itemValues == null || itemValues.length == 0 || game == null) {
            return -1;
        }

        int length = itemValues.length;
        int first = startSlot % length;
        if (first < 0) {
            first += length;
        }
        int minimum = Math.max(1, minValue.asInt());
        int selected = -1;
        for (int offset = 0; offset < length; offset++) {
            int slot = (first + offset) % length;
            int value = itemValues[slot];
            if (value > 0 && value >= minimum && (!onlyValuable.asBool() || value >= 10)) {
                selected = slot;
                break;
            }
        }
        if (selected < 0 || isCoolingDown(game.tickCount())) {
            return -1;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return -1;
        }

        lastTakeTick = game.tickCount();
        return selected;
    }

    /** Returns the configured comma-separated item name filter. */
    public String itemFilter() {
        return itemFilter.asText();
    }

    /** Returns whether only standard chests should be opened. */
    public boolean onlyChests() {
        return onlyChests.asBool();
    }

    /** Returns whether ender chests are supported. */
    public boolean enderChest() {
        return enderChest.asBool();
    }

    /** Returns whether the container screen should be closed after looting. */
    public boolean autoClose() {
        return autoClose.asBool();
    }

    /** Returns the maximum container interaction range in blocks. */
    public double containerRange() {
        return containerRange.asNumber();
    }

    @Override
    protected void onDisable() {
        resetCooldown();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        resetCooldown();
    }

    private boolean isCoolingDown(long tick) {
        return lastTakeTick != Long.MIN_VALUE && tick - lastTakeTick < delay.asInt();
    }

    private void resetCooldown() {
        lastTakeTick = Long.MIN_VALUE;
    }
}
