package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Decides whether a totem should be equipped in the offhand. */
public final class AutoTotemModule extends AacModule {
    private final Setting health = add(Setting.number("health", 6.0, 1.0, 20.0, 0.5));
    private final Setting mode = add(Setting.mode("mode", 1, "ALWAYS", "SMART"));
    private final Setting delay = add(Setting.number("delay", 1.0, 0.0, 10.0, 1.0));
    /** Display-only because GameApi does not expose the held item. */
    private final Setting onlyWhileHolding = add(Setting.bool("only_while_holding", false));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting minTotems = add(Setting.number("min_totems", 1.0, 1.0, 8.0, 1.0));
    private final Setting swapMode = add(
            Setting.mode("swap_mode", 0, "SWAP", "INVENTORY", "PICKUP"));
    private final Setting swapBack = add(Setting.bool("swap_back", false));
    private final Setting allowInventory = add(Setting.bool("allow_inventory", true));
    private final Setting predictFall = add(Setting.bool("predict_fall", false));

    private Rng rng = new Rng();
    private long lastEquipTick = -1L;

    @Override
    public Category category() { return Category.INVENTORY; }

    @Override
    public String id() { return "auto_totem"; }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns whether a totem should be moved to the offhand. */
    public boolean shouldEquipTotem(float playerHealth, int totems, boolean offhandHasTotem,
                                    GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || offhandHasTotem
                || totems < minTotems.asInt() || coolingDown(game)) {
            return false;
        }
        if (mode.asMode() == 1 && !(playerHealth > 0.0f
                && playerHealth <= health.asNumber())) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastEquipTick = game.tickCount();
        return true;
    }

    /** Returns the configured offhand swap method. */
    public String swapMode() {
        return swapMode.asModeName();
    }

    /** Returns whether the previous offhand item should be restored later. */
    public boolean swapBack() {
        return swapBack.asBool();
    }

    /** Returns whether totems may be pulled from the main inventory. */
    public boolean allowInventory() {
        return allowInventory.asBool();
    }

    /** Returns whether fall damage should be predicted before equipping a totem. */
    public boolean predictFall() {
        return predictFall.asBool();
    }

    private boolean coolingDown(GameApi game) {
        return lastEquipTick >= 0L && game.tickCount() - lastEquipTick < delay.asInt();
    }

    @Override
    protected void onDisable() { lastEquipTick = -1L; }

    @Override
    public void onWorldLeave(GameApi game) { lastEquipTick = -1L; }
}
