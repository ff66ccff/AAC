package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a configurable placement timing decision for the game bridge. */
public final class FastPlaceModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;
    private static final long NO_USE_TICK = Long.MIN_VALUE;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 4.0, 1.0)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));

    private long lastUseTick = NO_USE_TICK;

    @Override
    public Category category() {
        return Category.WORLD;
    }

    @Override
    public String id() {
        return "fast_place";
    }

    /** Records the tick when the player uses an item. */
    public void onUse(GameApi game) {
        if (isEnabled() && game != null) {
            lastUseTick = game.tickCount();
        }
    }

    /** Returns whether the bridge may place at the current tick. */
    public boolean canPlace(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return true;
        }
        if (mode.asMode() == MODE_STATIC) {
            return true;
        }
        return ticksSinceUse(game) >= delay.asInt();
    }

    /** Returns the number of ticks since the last recorded use. */
    public long ticksSinceUse(GameApi game) {
        if (lastUseTick == NO_USE_TICK || game == null) {
            return Long.MAX_VALUE;
        }
        return game.tickCount() - lastUseTick;
    }

    @Override
    protected void onDisable() {
        lastUseTick = NO_USE_TICK;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastUseTick = NO_USE_TICK;
    }
}
