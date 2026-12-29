package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides pure armor selection and swap timing decisions. */
public final class AutoArmorModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "SWAP"));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 10.0, 1.0));
    private final Setting onlyWhileLow = add(Setting.bool("only_while_low", false));
    private long lastSwapTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "auto_armor";
    }

    /** Returns the quality score using the shared armor evaluator weights. */
    public static double score(int defensePoints, int materialTier, int durability,
                               int maxDurability, boolean unbreakable) {
        double ratio = maxDurability <= 0 ? 1.0D
                : clamp((double) durability / (double) maxDurability, 0.0D, 1.0D);
        return defensePoints * 10.0D + materialTier * 6.0D + ratio * 8.0D
                + (unbreakable ? 20.0D : 0.0D);
    }

    /** Checks whether an armor candidate should be equipped. */
    public boolean shouldEquip(String itemName, int materialTier, int defensePoints,
                               int durability, int maxDurability, boolean unbreakable,
                               int equippedDefense, int equippedDurability,
                               int equippedMaxDurability, boolean equippedUnbreakable,
                               GameApi game) {
        if (onlyWhileLow.asBool() && (game == null || game.playerHealth() >= 10.0F)) {
            return false;
        }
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
        lastSwapTick = tick;
        return true;
    }

    @Override
    protected void onDisable() {
        lastSwapTick = Long.MIN_VALUE;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastSwapTick = Long.MIN_VALUE;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
