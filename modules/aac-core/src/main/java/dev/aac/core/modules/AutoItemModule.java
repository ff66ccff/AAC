package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Decides when the game bridge should use a configured inventory item. */
public final class AutoItemModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 20.0, 1.0));
    private final Setting health = add(Setting.number("health", 12.0, 1.0, 20.0, 0.5));
    private final Setting item = add(Setting.text("item", "golden_apple"));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting minHealth = add(Setting.number("min_health", 0.0, 0.0, 20.0, 0.5));
    private final Setting onlyWhenHurt = add(Setting.bool("only_when_hurt", false));
    private final Setting allowInventory = add(Setting.bool("allow_inventory", true));
    private final Setting fallbackItem = add(Setting.text("fallback_item", ""));
    private final Setting useMode = add(Setting.mode("use_mode", 0, "HOTBAR", "OFFHAND"));

    private Rng rng = new Rng();
    private long lastUseTick = -1L;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "auto_item";
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns whether to use the configured item and starts the cooldown on success. */
    public boolean shouldUse(String heldItemName, double currentHealth, boolean hasItemInHotbar,
                             GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (!hasItemInHotbar || !(currentHealth > minHealth.asNumber())
                || currentHealth > health.asNumber()) {
            return false;
        }
        if (onlyWhenHurt.asBool() && game.playerHurtTime() <= 0) {
            return false;
        }
        String configuredItem = item.asText().toLowerCase(java.util.Locale.ROOT);
        if (heldItemName != null
                && heldItemName.toLowerCase(java.util.Locale.ROOT).contains(configuredItem)) {
            return false;
        }

        long tick = game.tickCount();
        if (lastUseTick >= 0L && tick - lastUseTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastUseTick = tick;
        return true;
    }

    /** Returns whether the item may be taken from the main inventory. */
    public boolean allowInventory() {
        return allowInventory.asBool();
    }

    /** Returns the fallback item name used when the primary item is unavailable. */
    public String fallbackItem() {
        return fallbackItem.asText();
    }

    /** Returns the configured use destination. */
    public String useMode() {
        return useMode.asModeName();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastUseTick = -1L;
    }

    @Override
    protected void onDisable() {
        lastUseTick = -1L;
    }
}
