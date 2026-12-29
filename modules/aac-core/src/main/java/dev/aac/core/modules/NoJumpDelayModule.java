package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Applies a configurable tick delay between jump requests. */
public final class NoJumpDelayModule extends AacModule {
    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 10.0, 1.0));
    private long lastJumpTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "no_jump_delay";
    }

    /** Returns whether a jump request is allowed and records accepted requests. */
    public boolean canJump(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || !game.jumpKeyDown()) {
            return true;
        }
        if (ticksSinceJump(game) < delay.asInt()) {
            return false;
        }
        lastJumpTick = game.tickCount();
        return true;
    }

    /** Records a jump that the game bridge has confirmed. */
    public void onJump(GameApi game) {
        if (isEnabled() && game != null && game.inWorld()) {
            lastJumpTick = game.tickCount();
        }
    }

    /** Returns the number of ticks since a recorded jump, or a large value if none. */
    public long ticksSinceJump(GameApi game) {
        if (lastJumpTick == Long.MIN_VALUE || game == null) {
            return Long.MAX_VALUE;
        }
        return game.tickCount() - lastJumpTick;
    }

    @Override
    protected void onDisable() {
        lastJumpTick = Long.MIN_VALUE;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastJumpTick = Long.MIN_VALUE;
    }
}
