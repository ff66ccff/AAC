package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Selects a usable tool slot and controls switching cooldowns. */
public final class AutoToolModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "ALWAYS"));
    private final Setting onlyWhileMining = add(Setting.bool("only_while_mining", true));
    private final Setting delay = add(Setting.number("delay", 1.0, 0.0, 5.0, 1.0));
    private final Setting durabilityThreshold = add(
            Setting.number("durability_threshold", 0.0, 0.0, 500.0, 5.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting swapBack = add(Setting.bool("swap_back", false));
    private final Setting checkInventory = add(Setting.bool("check_inventory", false));
    private final Setting preferEfficiency = add(Setting.bool("prefer_efficiency", false));
    private final Setting preferSilkTouch = add(Setting.bool("prefer_silk_touch", false));
    private final Setting preferFortune = add(Setting.bool("prefer_fortune", false));
    private final Setting toolTypes = add(
            Setting.text("tool_types", "pickaxe,axe,shovel,shears,sword"));

    private Rng rng = new Rng();
    private boolean rngPinned;
    private long lastSwitchTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "auto_tool";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
            rngPinned = true;
        }
    }

    /** Returns the best durable slot meeting the required material tier. */
    public int bestSlot(int[] toolTiers, int[] toolDurabilities, int currentSlot,
                        int requiredTier) {
        return bestSlot(toolTiers, toolDurabilities, currentSlot, requiredTier, null);
    }

    /** Prefer the requested enchantments among eligible tools, then remaining durability. */
    public int bestSlot(int[] toolTiers, int[] toolDurabilities, int currentSlot,
                        int requiredTier, int[] preferences) {
        if (!isEnabled() || toolTiers == null || toolDurabilities == null) {
            return currentSlot;
        }
        int minimumDurability = Math.max(0, durabilityThreshold.asInt());
        int best = currentSlot;
        int count = Math.min(toolTiers.length, toolDurabilities.length);
        int bestDurability = Integer.MIN_VALUE;
        int bestPreference = Integer.MIN_VALUE;
        boolean ranked = preferences != null && preferences.length >= count;
        if (currentSlot >= 0 && currentSlot < count
                && toolTiers[currentSlot] >= requiredTier
                && toolDurabilities[currentSlot] > minimumDurability) {
            bestDurability = toolDurabilities[currentSlot];
            bestPreference = ranked ? preferences[currentSlot] : 0;
        }
        for (int slot = 0; slot < count; slot++) {
            if (toolTiers[slot] < requiredTier || toolDurabilities[slot] <= minimumDurability) {
                continue;
            }
            int preference = ranked ? preferences[slot] : 0;
            if (preference > bestPreference || (preference == bestPreference
                    && toolDurabilities[slot] > bestDurability)) {
                bestPreference = preference;
                best = slot;
                bestDurability = toolDurabilities[slot];
            }
        }
        return best;
    }

    /** Returns whether switching to the selected slot is allowed now. */
    public boolean shouldSwitch(int bestSlot, int currentSlot, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || bestSlot == currentSlot) {
            return false;
        }
        long tick = game.tickCount();
        if (lastSwitchTick != Long.MIN_VALUE && tick - lastSwitchTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastSwitchTick = tick;
        return true;
    }

    /** Returns whether the module should switch back to the previous slot afterwards. */
    public boolean swapBack() {
        return swapBack.asBool();
    }

    /** Returns whether inventory slots (not only the hotbar) may be checked for tools. */
    public boolean checkInventory() {
        return checkInventory.asBool();
    }

    /** Returns whether efficiency enchantment should be preferred. */
    public boolean preferEfficiency() {
        return preferEfficiency.asBool();
    }

    /** Returns whether silk touch should be preferred. */
    public boolean preferSilkTouch() {
        return preferSilkTouch.asBool();
    }

    /** Returns whether fortune should be preferred. */
    public boolean preferFortune() {
        return preferFortune.asBool();
    }

    /** Returns the configured comma-separated allowed tool type names. */
    public String toolTypes() {
        return toolTypes.asText();
    }

    @Override
    protected void onEnable() {
        if (!rngPinned) {
            rng = new Rng(System.nanoTime());
        }
        lastSwitchTick = Long.MIN_VALUE;
    }

    @Override
    protected void onDisable() {
        lastSwitchTick = Long.MIN_VALUE;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastSwitchTick = Long.MIN_VALUE;
    }
}
