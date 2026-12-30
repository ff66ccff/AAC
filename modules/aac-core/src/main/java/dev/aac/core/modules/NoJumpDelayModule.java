package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Applies a configurable tick delay between jump requests. */
public final class NoJumpDelayModule extends AacModule {
    private static final int MODE_FIXED = 0;
    private static final int MODE_RANDOM = 1;

    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 10.0, 1.0));
    private final Setting mode = add(Setting.mode("mode", MODE_FIXED, "FIXED", "RANDOM"));
    private final Setting maxDelay = add(Setting.number("max_delay", 0.0, 0.0, 10.0, 1.0)
            .visibleWhen(() -> mode.asMode() == MODE_RANDOM));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyWhileForward = add(Setting.bool("only_while_forward", false));
    private final Setting pauseOnSneak = add(Setting.bool("pause_on_sneak", false));

    private Rng rng = new Rng();
    private long lastJumpTick = Long.MIN_VALUE;
    private int nextDelayTicks = -1;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "no_jump_delay";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns whether a jump request is allowed and records accepted requests. */
    public boolean canJump(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || !game.jumpKeyDown()) {
            return true;
        }
        if (pauseOnSneak.asBool() && game.isSneaking()) {
            return true;
        }
        if (onlyWhileForward.asBool() && !game.forwardKeyDown()) {
            return true;
        }
        if (chance.asNumber() < 100.0 && !rng.chance(chance.asNumber() / 100.0)) {
            return true;
        }
        int effectiveDelay;
        if (mode.asMode() == MODE_RANDOM) {
            if (nextDelayTicks < 0) {
                nextDelayTicks = sampleDelayTicks();
            }
            effectiveDelay = nextDelayTicks;
        } else {
            effectiveDelay = delay.asInt();
        }
        if (ticksSinceJump(game) < effectiveDelay) {
            return false;
        }
        recordJump(game.tickCount());
        return true;
    }

    /** Records a jump that the game bridge has confirmed. */
    public void onJump(GameApi game) {
        if (isEnabled() && game != null && game.inWorld()) {
            recordJump(game.tickCount());
        }
    }

    private void recordJump(long tick) {
        lastJumpTick = tick;
        nextDelayTicks = mode.asMode() == MODE_RANDOM ? sampleDelayTicks() : -1;
    }

    private int sampleDelayTicks() {
        int low = Math.min(delay.asInt(), maxDelay.asInt());
        int high = Math.max(delay.asInt(), maxDelay.asInt());
        return rng.rangeInt(low, high);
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
        nextDelayTicks = -1;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastJumpTick = Long.MIN_VALUE;
        nextDelayTicks = -1;
    }
}
