package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a pure decision for a movement jump reset. */
public final class JumpResetModule extends AacModule {
    private static final int MODE_LEGIT = 0;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 10.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyWhileMoving = add(Setting.bool("only_while_moving", true));

    private Rng rng = new Rng();
    private long lastJumpTick = -1L;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "jump_reset";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns whether the bridge should send a jump at the current tick. */
    public boolean shouldJump(boolean forwardPressed, boolean onGround, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || !onGround) {
            return false;
        }
        if (onlyWhileMoving.asBool() && !forwardPressed) {
            return false;
        }
        if (lastJumpTick >= 0L && game.tickCount() - lastJumpTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastJumpTick = game.tickCount();
        return true;
    }

    @Override
    protected void onDisable() {
        lastJumpTick = -1L;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastJumpTick = -1L;
    }
}
