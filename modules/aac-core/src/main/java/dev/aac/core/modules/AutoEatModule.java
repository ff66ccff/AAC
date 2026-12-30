package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Decides when the game bridge should start eating. */
public final class AutoEatModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 1, "LEGIT", "SMART"));
    private final Setting hunger = add(Setting.number("hunger", 14.0, 1.0, 20.0, 1.0));
    private final Setting delay = add(Setting.number("delay", 4.0, 0.0, 20.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyWhenHolding = add(Setting.bool("only_when_holding", false));
    private final Setting minHunger = add(Setting.number("min_hunger", 0.0, 0.0, 20.0, 1.0));
    private final Setting foodFilter = add(Setting.text("food_filter", ""));
    private final Setting allowInventory = add(Setting.bool("allow_inventory", true));
    private final Setting refill = add(Setting.bool("refill", false));
    private final Setting preferSaturated = add(Setting.bool("prefer_saturated", false));

    private Rng rng = new Rng();
    private long lastEatTick = -1L;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "auto_eat";
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /**
     * Returns whether to start eating and starts the cooldown on success.
     * The caller should invoke this when the player is holding food.
     */
    public boolean shouldEat(int foodLevel, int foodItems, boolean holdingFood, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (foodLevel <= minHunger.asInt() || foodLevel > hunger.asInt() || foodItems <= 0) {
            return false;
        }
        if (onlyWhenHolding.asBool() && !holdingFood) {
            return false;
        }

        long tick = game.tickCount();
        if (lastEatTick >= 0L && tick - lastEatTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastEatTick = tick;
        return true;
    }

    /** Returns the configured comma-separated food allowlist. */
    public String foodFilter() {
        return foodFilter.asText();
    }

    /** Returns whether food may be pulled from the main inventory. */
    public boolean allowInventory() {
        return allowInventory.asBool();
    }

    /** Returns whether the bridge should refill the hotbar with food. */
    public boolean refillFromInventory() {
        return refill.asBool();
    }

    /** Returns whether high-saturation food should be preferred. */
    public boolean preferSaturated() {
        return preferSaturated.asBool();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastEatTick = -1L;
    }

    @Override
    protected void onDisable() {
        lastEatTick = -1L;
    }
}
