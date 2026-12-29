package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Decides whether a healing potion or golden apple should be used. */
public final class AutoHealModule extends AacModule {
    private final Setting health = add(Setting.number("health", 12.0, 1.0, 20.0, 0.5));
    private final Setting mode = add(Setting.mode("mode", 0, "POTION", "GAPPLE"));
    private final Setting delay = add(Setting.number("delay", 4.0, 0.0, 20.0, 1.0));
    /** Display-only because GameApi does not expose the held item. */
    private final Setting onlyWhenHolding = add(Setting.bool("only_when_holding", false));
    private long lastHealTick = -1L;

    @Override
    public Category category() { return Category.INVENTORY; }

    @Override
    public String id() { return "auto_heal"; }

    /** Returns whether the selected healing item should be used. */
    public boolean shouldHeal(float playerHealth, int healingPotions, int gapples, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || playerHealth <= 0.0f
                || playerHealth > health.asNumber() || coolingDown(game)) {
            return false;
        }
        int available = mode.asMode() == 0 ? healingPotions : gapples;
        if (available <= 0) {
            return false;
        }
        lastHealTick = game.tickCount();
        return true;
    }

    private boolean coolingDown(GameApi game) {
        return lastHealTick >= 0L && game.tickCount() - lastHealTick < delay.asInt();
    }

    @Override
    protected void onDisable() { lastHealTick = -1L; }

    @Override
    public void onWorldLeave(GameApi game) { lastHealTick = -1L; }
}
