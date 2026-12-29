package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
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
    private long lastEquipTick = -1L;

    @Override
    public Category category() { return Category.INVENTORY; }

    @Override
    public String id() { return "auto_totem"; }

    /** Returns whether a totem should be moved to the offhand. */
    public boolean shouldEquipTotem(float playerHealth, int totems, boolean offhandHasTotem,
                                    GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || totems <= 0 || offhandHasTotem
                || coolingDown(game)) {
            return false;
        }
        if (mode.asMode() == 1 && (playerHealth <= 0.0f || playerHealth > health.asNumber())) {
            return false;
        }
        lastEquipTick = game.tickCount();
        return true;
    }

    private boolean coolingDown(GameApi game) {
        return lastEquipTick >= 0L && game.tickCount() - lastEquipTick < delay.asInt();
    }

    @Override
    protected void onDisable() { lastEquipTick = -1L; }

    @Override
    public void onWorldLeave(GameApi game) { lastEquipTick = -1L; }
}
