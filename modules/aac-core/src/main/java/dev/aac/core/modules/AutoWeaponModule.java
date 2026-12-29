package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Selects the strongest allowed sword or axe and controls switching cooldowns. */
public final class AutoWeaponModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting sword = add(Setting.bool("sword", true));
    private final Setting axe = add(Setting.bool("axe", true));
    private final Setting delay = add(Setting.number("delay", 1.0, 0.0, 5.0, 1.0));
    private long lastSwitchTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "auto_weapon";
    }

    /** Returns the allowed weapon slot with the highest positive damage. */
    public int bestSlot(int[] weaponKind, double[] weaponDamage, int currentSlot) {
        if (!isEnabled() || weaponKind == null || weaponDamage == null) {
            return currentSlot;
        }
        int best = currentSlot;
        double bestDamage = 0.0;
        int count = Math.min(weaponKind.length, weaponDamage.length);
        for (int slot = 0; slot < count; slot++) {
            int kind = weaponKind[slot];
            if ((kind != 1 || !sword.asBool()) && (kind != 2 || !axe.asBool())) {
                continue;
            }
            double damage = weaponDamage[slot];
            if (damage > bestDamage) {
                best = slot;
                bestDamage = damage;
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
