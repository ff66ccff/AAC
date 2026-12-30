package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Decides whether a healing potion or golden apple should be used. */
public final class AutoHealModule extends AacModule {
    private final Setting health = add(Setting.number("health", 12.0, 1.0, 20.0, 0.5));
    private final Setting mode = add(Setting.mode("mode", 0, "POTION", "GAPPLE"));
    private final Setting delay = add(Setting.number("delay", 4.0, 0.0, 20.0, 1.0));
    /** Display-only because GameApi does not expose the held item. */
    private final Setting onlyWhenHolding = add(Setting.bool("only_when_holding", false));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting minHealth = add(Setting.number("min_health", 0.0, 0.0, 20.0, 0.5));
    private final Setting allowFallback = add(Setting.bool("allow_fallback", false));
    private final Setting minCount = add(Setting.number("min_count", 1.0, 1.0, 64.0, 1.0));
    private final Setting swapToHotbar = add(Setting.bool("swap_to_hotbar", true));
    private final Setting allowInventory = add(Setting.bool("allow_inventory", true));

    private Rng rng = new Rng();
    private long lastHealTick = -1L;

    @Override
    public Category category() { return Category.INVENTORY; }

    @Override
    public String id() { return "auto_heal"; }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns whether the selected healing item should be used. */
    public boolean shouldHeal(float playerHealth, int healingPotions, int gapples, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()
                || !(playerHealth > minHealth.asNumber())
                || playerHealth > health.asNumber() || coolingDown(game)) {
            return false;
        }
        int available = mode.asMode() == 0 ? healingPotions : gapples;
        if (available < minCount.asInt() && allowFallback.asBool()) {
            available = mode.asMode() == 0 ? gapples : healingPotions;
        }
        if (available < minCount.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastHealTick = game.tickCount();
        return true;
    }

    /** Returns whether the other healing item type may be used as a fallback. */
    public boolean allowFallback() {
        return allowFallback.asBool();
    }

    /** Returns whether healing items should be swapped into the hotbar. */
    public boolean swapToHotbar() {
        return swapToHotbar.asBool();
    }

    /** Returns whether healing items may be taken from the main inventory. */
    public boolean allowInventory() {
        return allowInventory.asBool();
    }

    private boolean coolingDown(GameApi game) {
        return lastHealTick >= 0L && game.tickCount() - lastHealTick < delay.asInt();
    }

    @Override
    protected void onDisable() { lastHealTick = -1L; }

    @Override
    public void onWorldLeave(GameApi game) { lastHealTick = -1L; }
}
