package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Decides when a healing potion should be thrown. */
public final class ThrowPotModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 1, "PREDICT", "SMART"));
    private final Setting health = add(Setting.number("health", 14.0, 1.0, 20.0, 0.5));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 10.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting minHealth = add(Setting.number("min_health", 0.0, 0.0, 20.0, 0.5));
    private final Setting minPotions = add(Setting.number("min_potions", 1.0, 1.0, 8.0, 1.0));
    private final Setting onlyWhenHurt = add(Setting.bool("only_when_hurt", false));
    private final Setting potionFilter = add(
            Setting.text("potion_filter", "healing,regeneration,instant_health"));
    private final Setting allowInventory = add(Setting.bool("allow_inventory", true));
    private final Setting swapMode = add(Setting.mode("swap_mode", 0, "HOTBAR", "OFFHAND"));

    private Rng rng = new Rng();
    private boolean rngPinned;
    private long lastUseTick = -1L;

    @Override
    public Category category() { return Category.INVENTORY; }

    @Override
    public String id() { return "throw_pot"; }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
            rngPinned = true;
        }
    }

    /** Returns whether a potion can be thrown under the current settings. */
    public boolean shouldThrow(float playerHealth, int slotHealingPotions, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()
                || !(playerHealth > minHealth.asNumber())
                || playerHealth > health.asNumber()
                || slotHealingPotions < minPotions.asInt()
                || (onlyWhenHurt.asBool() && game.playerHurtTime() <= 0)
                || coolingDown(game)) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        markUsed(game);
        return true;
    }

    /** Records a potion use at the current game tick. */
    public void markUsed(GameApi game) {
        if (game != null) {
            lastUseTick = game.tickCount();
        }
    }

    /** Returns the configured comma-separated potion name filter. */
    public String potionFilter() {
        return potionFilter.asText();
    }

    /** Returns whether potions may also be taken from the main inventory. */
    public boolean allowInventory() {
        return allowInventory.asBool();
    }

    /** Returns the configured swap destination. */
    public String swapMode() {
        return swapMode.asModeName();
    }

    private boolean coolingDown(GameApi game) {
        return lastUseTick >= 0L && game.tickCount() - lastUseTick < delay.asInt();
    }

    @Override
    protected void onEnable() {
        if (!rngPinned) {
            rng = new Rng(System.nanoTime());
        }
        lastUseTick = -1L;
    }

    @Override
    protected void onDisable() { lastUseTick = -1L; }

    @Override
    public void onWorldLeave(GameApi game) { lastUseTick = -1L; }
}
