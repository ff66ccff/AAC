package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Controls the tick delay used by the game bridge when mining blocks. */
public final class FastBreakModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;
    private static final long NO_MINE_TICK = Long.MIN_VALUE;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 4.0, 1.0)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));

    private long lastMineTick = NO_MINE_TICK;

    @Override
    public Category category() {
        return Category.WORLD;
    }

    @Override
    public String id() {
        return "fastbreak";
    }

    /** Records the current tick when the enabled module mines a block. */
    public void onMine(GameApi game) {
        if (isEnabled() && game != null) {
            lastMineTick = game.tickCount();
        }
    }

    /** Returns whether the bridge may mine a block at the current tick. */
    public boolean canMine(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return true;
        }
        if (mode.asMode() == MODE_STATIC) {
            return true;
        }
        return ticksSinceMine(game) >= delay.asInt();
    }

    /** Returns the number of ticks since the last recorded mine action. */
    public long ticksSinceMine(GameApi game) {
        if (lastMineTick == NO_MINE_TICK || game == null) {
            return Long.MAX_VALUE;
        }
        return game.tickCount() - lastMineTick;
    }

    @Override
    protected void onDisable() {
        lastMineTick = NO_MINE_TICK;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastMineTick = NO_MINE_TICK;
    }
}
