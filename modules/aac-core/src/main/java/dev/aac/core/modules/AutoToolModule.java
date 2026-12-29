package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Selects a usable tool slot and controls switching cooldowns. */
public final class AutoToolModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "ALWAYS"));
    private final Setting onlyWhileMining = add(Setting.bool("only_while_mining", true));
    private final Setting delay = add(Setting.number("delay", 1.0, 0.0, 5.0, 1.0));
    private long lastSwitchTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "auto_tool";
    }

    /** Returns the best durable slot meeting the required material tier. */
    public int bestSlot(int[] toolTiers, int[] toolDurabilities, int currentSlot,
                        int requiredTier) {
        if (!isEnabled() || toolTiers == null || toolDurabilities == null) {
            return currentSlot;
        }
        int best = currentSlot;
        int bestDurability = Integer.MIN_VALUE;
        int count = Math.min(toolTiers.length, toolDurabilities.length);
        for (int slot = 0; slot < count; slot++) {
            if (toolTiers[slot] < requiredTier || toolDurabilities[slot] <= 0) {
                continue;
            }
            if (toolDurabilities[slot] > bestDurability) {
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
        lastSwitchTick = tick;
        return true;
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
