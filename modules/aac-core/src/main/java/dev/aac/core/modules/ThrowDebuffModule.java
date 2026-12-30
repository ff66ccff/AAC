package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Locale;

/** Decides when to throw a debuff potion at a nearby enemy. */
public final class ThrowDebuffModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting delay = add(Setting.number("delay", 4, 0, 20, 1));
    private final Setting health = add(Setting.number("health", 16.0, 1.0, 20.0, 0.5));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting range = add(Setting.number("range", 12.0, 1.0, 30.0, 1.0));
    private final Setting minRange = add(Setting.number("min_range", 0.0, 0.0, 10.0, 0.5));
    private final Setting potionTypes = add(
            Setting.text("potion_types", "poison,slowness,weakness,harming,wither"));
    private final Setting onlyWhenHolding = add(Setting.bool("only_when_holding", false));
    private final Setting swapToHotbar = add(Setting.bool("swap_to_hotbar", true));
    private final Setting allowInventory = add(Setting.bool("allow_inventory", true));
    private Rng rng = new Rng();
    private long lastThrowTick = -1L;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "throw_debuff";
    }

    /** Supplies a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns true for an approved throw and starts its cooldown at the current tick. */
    public boolean shouldThrow(String potionName, double enemyDistance, double ownHealth,
                               boolean enemyHasDebuff, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || enemyHasDebuff
                || !Double.isFinite(enemyDistance) || !Double.isFinite(ownHealth)
                || enemyDistance <= minRange.asNumber()
                || enemyDistance > range.asNumber() || ownHealth < health.asNumber()
                || potionName == null) {
            return false;
        }
        long tick = game.tickCount();
        if (lastThrowTick >= 0L && tick - lastThrowTick < delay.asInt()) {
            return false;
        }
        if (!isDebuff(potionName) || !rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastThrowTick = tick;
        return true;
    }

    /** Returns the configured comma-separated potion keyword allowlist. */
    public String potionTypes() {
        return potionTypes.asText();
    }

    /** Returns whether the module should only act while holding a debuff potion. */
    public boolean onlyWhenHolding() {
        return onlyWhenHolding.asBool();
    }

    /** Returns whether a debuff potion should be swapped into the hotbar. */
    public boolean swapToHotbar() {
        return swapToHotbar.asBool();
    }

    /** Returns whether debuff potions may be taken from the main inventory. */
    public boolean allowInventory() {
        return allowInventory.asBool();
    }

    private boolean isDebuff(String potionName) {
        String name = potionName.toLowerCase(Locale.ROOT);
        String configured = potionTypes.asText();
        for (String debuff : configured.toLowerCase(Locale.ROOT).split("[,\\s]+")) {
            if (!debuff.isEmpty() && name.contains(debuff)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastThrowTick = -1L;
    }

    @Override
    protected void onDisable() {
        lastThrowTick = -1L;
    }
}
