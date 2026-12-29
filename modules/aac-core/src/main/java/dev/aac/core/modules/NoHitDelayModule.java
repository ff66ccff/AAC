package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a pure attack cooldown decision for the game bridge. */
public final class NoHitDelayModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_ALWAYS = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "ALWAYS"));
    private final Setting delayTicks = add(Setting.number("delay_ticks", 0.0, 0.0, 4.0, 1.0)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));

    private long lastAttackTick = -1000L;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "no_hit_delay";
    }

    @Override
    public void onAttack(GameApi game) {
        if (isEnabled() && game != null) {
            lastAttackTick = game.tickCount();
        }
    }

    /** Returns whether the bridge may send an attack at the current tick. */
    public boolean canAttack(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return true;
        }
        if (mode.asMode() == MODE_ALWAYS) {
            return true;
        }
        return ticksSinceAttack(game) >= delayTicks.asInt();
    }

    /** Returns the number of ticks since the last recorded attack. */
    public long ticksSinceAttack(GameApi game) {
        if (lastAttackTick == -1000L || game == null) {
            return Long.MAX_VALUE;
        }
        return game.tickCount() - lastAttackTick;
    }

    @Override
    protected void onDisable() {
        lastAttackTick = -1000L;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastAttackTick = -1000L;
    }
}
