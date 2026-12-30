package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Selects the strongest allowed sword or axe and controls switching cooldowns. */
public final class AutoWeaponModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting sword = add(Setting.bool("sword", true));
    private final Setting axe = add(Setting.bool("axe", true));
    private final Setting delay = add(Setting.number("delay", 1.0, 0.0, 5.0, 1.0));
    private final Setting minDamage = add(Setting.number("min_damage", 0.0, 0.0, 20.0, 0.5));
    private final Setting minSlot = add(Setting.number("min_slot", 0.0, 0.0, 8.0, 1.0));
    private final Setting maxSlot = add(Setting.number("max_slot", 8.0, 0.0, 8.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyWhileTargeting = add(Setting.bool("only_while_targeting", false));

    private Rng rng = new Rng();
    private long lastSwitchTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "auto_weapon";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns the allowed weapon slot with the highest positive damage. */
    public int bestSlot(int[] weaponKind, double[] weaponDamage, int currentSlot) {
        if (!isEnabled() || weaponKind == null || weaponDamage == null) {
            return currentSlot;
        }
        int best = currentSlot;
        int low = Math.min(minSlot.asInt(), maxSlot.asInt());
        int high = Math.max(minSlot.asInt(), maxSlot.asInt());
        double threshold = minDamage.asNumber();
        int count = Math.min(weaponKind.length, weaponDamage.length);
        double bestDamage = 0.0;
        if (currentSlot >= low && currentSlot <= high && currentSlot < count
                && allowedKind(weaponKind[currentSlot])
                && Double.isFinite(weaponDamage[currentSlot])
                && weaponDamage[currentSlot] > bestDamage
                && weaponDamage[currentSlot] >= threshold) {
            bestDamage = weaponDamage[currentSlot];
        }
        for (int slot = 0; slot < count; slot++) {
            if (slot < low || slot > high) {
                continue;
            }
            if (!allowedKind(weaponKind[slot])) {
                continue;
            }
            double damage = weaponDamage[slot];
            if (!Double.isFinite(damage) || damage <= 0.0 || damage < threshold) {
                continue;
            }
            if (damage > bestDamage) {
                best = slot;
                bestDamage = damage;
            }
        }
        return best;
    }

    private boolean allowedKind(int kind) {
        return (kind == 1 && sword.asBool()) || (kind == 2 && axe.asBool());
    }

    /** Returns whether switching to the selected slot is allowed now. */
    public boolean shouldSwitch(int bestSlot, int currentSlot, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || bestSlot == currentSlot) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        long tick = game.tickCount();
        if (lastSwitchTick != Long.MIN_VALUE && tick - lastSwitchTick < delay.asInt()) {
            return false;
        }
        lastSwitchTick = tick;
        return true;
    }

    /** Returns true when weapon switching should only happen while targeting an entity. */
    public boolean isOnlyWhileTargeting() {
        return onlyWhileTargeting.asBool();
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
