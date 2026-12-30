package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Decides when the game bridge should start eating a golden apple. */
public final class AutoGapModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting health = add(Setting.number("health", 8.0, 1.0, 20.0, 0.5));
    private final Setting delay = add(Setting.number("delay", 3.0, 0.0, 20.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting minHealth = add(Setting.number("min_health", 0.0, 0.0, 20.0, 0.5));
    private final Setting onlyWhenHurt = add(Setting.bool("only_when_hurt", false));
    private final Setting gappleFilter = add(Setting.text("gapple_filter", ""));
    private final Setting allowInventory = add(Setting.bool("allow_inventory", true));
    private final Setting refill = add(Setting.bool("refill", false));
    private final Setting swapToHotbar = add(Setting.bool("swap_to_hotbar", true));

    private Rng rng = new Rng();
    private long lastEatTick = -1L;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "auto_gap";
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns whether to eat a golden apple and starts the cooldown on success. */
    public boolean shouldEat(float currentHealth, int gapples, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (!(currentHealth > minHealth.asNumber()
                && currentHealth <= health.asNumber()) || gapples <= 0) {
            return false;
        }
        if (onlyWhenHurt.asBool() && game.playerHurtTime() <= 0) {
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

    /** Returns the configured comma-separated golden apple filter. */
    public String gappleFilter() {
        return gappleFilter.asText();
    }

    /** Returns whether golden apples may be taken from the main inventory. */
    public boolean allowInventory() {
        return allowInventory.asBool();
    }

    /** Returns whether the bridge should refill the hotbar with golden apples. */
    public boolean refillFromInventory() {
        return refill.asBool();
    }

    /** Returns whether the golden apple should be swapped into the hotbar. */
    public boolean swapToHotbar() {
        return swapToHotbar.asBool();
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
