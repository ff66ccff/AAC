package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Controls switching to armor with higher durability. */
public final class ArmorSwitchModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 20.0, 1.0));
    private final Setting durabilityThreshold = add(
            Setting.number("durability_threshold", 50.0, 0.0, 100.0, 5.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyWhenLow = add(Setting.bool("only_while_low", false));
    private final Setting minGain = add(
            Setting.number("min_gain", 0.0, 0.0, 100.0, 5.0));
    private final Setting preferProtection = add(Setting.bool("prefer_protection", false));
    private final Setting equipBeforeDamage = add(Setting.bool("equip_before_damage", false));
    private final Setting swapBack = add(Setting.bool("swap_back", false));
    private final Setting onlyInventory = add(Setting.bool("only_inventory", true));

    private Rng rng = new Rng();
    private long lastSwitchTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "armor_switch";
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Apply the gain constraint before a preference can displace an eligible spare. */
    public boolean gainsEnough(int current, int candidate) {
        return candidate > current && candidate - current >= minGain.asInt();
    }

    /** Returns whether the candidate armor may replace the current armor now. */
    public boolean shouldSwitch(int currentDurabilityPercent, int candidateDurabilityPercent,
                                boolean hasCandidate, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || !hasCandidate) {
            return false;
        }
        if (onlyWhenLow.asBool() && !(game.playerHealth() < 10.0F)) {
            return false;
        }
        if (!gainsEnough(currentDurabilityPercent, candidateDurabilityPercent)) {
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

    /** Returns whether protection should be preferred over raw durability. */
    public boolean preferProtection() {
        return preferProtection.asBool();
    }

    /** Returns whether armor should be equipped before damage is taken. */
    public boolean equipBeforeDamage() {
        return equipBeforeDamage.asBool();
    }

    /** Returns whether the previous armor should be swapped back afterwards. */
    public boolean swapBack() {
        return swapBack.asBool();
    }

    /** Returns whether only inventory slots may be used as armor sources. */
    public boolean onlyInventory() {
        return onlyInventory.asBool();
    }

    @Override
    protected void onEnable() {
        resetCooldown();
    }

    @Override
    protected void onDisable() {
        resetCooldown();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        resetCooldown();
    }

    private void resetCooldown() {
        lastSwitchTick = Long.MIN_VALUE;
    }
}
