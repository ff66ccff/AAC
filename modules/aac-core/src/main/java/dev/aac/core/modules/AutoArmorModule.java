package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Locale;

/** Provides pure armor selection and swap timing decisions. */
public final class AutoArmorModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "SWAP"));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 10.0, 1.0));
    private final Setting onlyWhileLow = add(Setting.bool("only_while_low", false));
    private final Setting durabilityThreshold = add(
            Setting.number("durability_threshold", 0.0, 0.0, 100.0, 5.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting blacklist = add(Setting.text("blacklist", ""));
    private final Setting preferEnchanted = add(Setting.bool("prefer_enchanted", false));
    private final Setting equipBeforeDamage = add(Setting.bool("equip_before_damage", false));
    private final Setting swapBack = add(Setting.bool("swap_back", false));
    private final Setting onlyInventory = add(Setting.bool("only_inventory", true));

    private Rng rng = new Rng();
    private boolean rngPinned;
    private long lastSwapTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "auto_armor";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
            rngPinned = true;
        }
    }

    /** Returns the quality score using the shared armor evaluator weights. */
    public static double score(int defensePoints, int materialTier, int durability,
                               int maxDurability, boolean unbreakable) {
        double ratio = maxDurability <= 0 ? 1.0D
                : clamp((double) durability / (double) maxDurability, 0.0D, 1.0D);
        return defensePoints * 10.0D + materialTier * 6.0D + ratio * 8.0D
                + (unbreakable ? 20.0D : 0.0D);
    }

    /** Exclude unsuitable candidates before comparing their enchantments. */
    public boolean accepts(String itemName, int durability, int maxDurability) {
        return !isBlacklisted(itemName) && (maxDurability <= 0
                || clamp((double) durability / maxDurability, 0.0D, 1.0D) * 100.0D >= durabilityThreshold.asNumber());
    }

    /** Checks whether an armor candidate should be equipped. */
    public boolean shouldEquip(String itemName, int materialTier, int defensePoints,
                               int durability, int maxDurability, boolean unbreakable,
                               int equippedDefense, int equippedDurability,
                               int equippedMaxDurability, boolean equippedUnbreakable,
                               GameApi game) {
        if (onlyWhileLow.asBool() && (game == null || !(game.playerHealth() < 10.0F))) {
            return false;
        }
        if (!accepts(itemName, durability, maxDurability)) return false;
        double candidate = score(defensePoints, materialTier, durability, maxDurability,
                unbreakable);
        double current = score(equippedDefense, 0, equippedDurability,
                equippedMaxDurability, equippedUnbreakable);
        return shouldSwap(candidate, current, game);
    }

    /** Returns whether a better-scoring item may be swapped in at this tick. */
    public boolean shouldSwap(double candidateScore, double currentScore, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (candidateScore <= currentScore + 1.0e-9D) {
            return false;
        }
        long tick = game.tickCount();
        if (lastSwapTick != Long.MIN_VALUE && tick - lastSwapTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastSwapTick = tick;
        return true;
    }

    /** Returns whether enchantment quality should be preferred when scoring candidates. */
    public boolean preferEnchanted() {
        return preferEnchanted.asBool();
    }

    /** Returns whether armor should be equipped preemptively before taking damage. */
    public boolean equipBeforeDamage() {
        return equipBeforeDamage.asBool();
    }

    /** Returns whether the previous armor should be swapped back after combat. */
    public boolean swapBack() {
        return swapBack.asBool();
    }

    /** Returns whether only inventory slots may be used as armor sources. */
    public boolean onlyInventory() {
        return onlyInventory.asBool();
    }

    /** Returns the configured comma-separated armor blacklist. */
    public String blacklist() {
        return blacklist.asText();
    }

    @Override
    protected void onEnable() {
        if (!rngPinned) {
            rng = new Rng(System.nanoTime());
        }
    }

    @Override
    protected void onDisable() {
        lastSwapTick = Long.MIN_VALUE;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastSwapTick = Long.MIN_VALUE;
    }

    private boolean isBlacklisted(String itemName) {
        if (itemName == null) {
            return false;
        }
        String value = blacklist.asText();
        if (value.trim().isEmpty()) {
            return false;
        }
        String name = itemName.toLowerCase(Locale.ROOT);
        for (String token : value.toLowerCase(Locale.ROOT).split("[,\\s]+")) {
            if (!token.isEmpty() && name.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
