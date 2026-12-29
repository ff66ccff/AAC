package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a pure decision for whether the bridge should block. */
public final class AutoBlockModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting range = add(Setting.number("range", 3.5, 1.0, 6.0, 0.1));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting delay = add(Setting.number("delay", 1.0, 0.0, 10.0, 1.0));

    private Rng rng = new Rng();
    private long lastBlockTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "auto_block";
    }

    /** Sets the random source used by deterministic tests. */
    public void setRngForTests(Rng source) {
        if (source == null) {
            throw new IllegalArgumentException("Random source must not be null");
        }
        rng = source;
    }

    /** Returns whether the bridge should block for the current target. */
    public boolean shouldBlock(boolean holdingSword, double targetDistance, boolean useKeyDown,
                               GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (!holdingSword || targetDistance <= 0.0D || targetDistance > range.asNumber()) {
            return false;
        }
        if (useKeyDown) {
            return false;
        }

        long tick = game.tickCount();
        if (lastBlockTick != Long.MIN_VALUE && tick - lastBlockTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0D)) {
            return false;
        }
        lastBlockTick = tick;
        return true;
    }

    @Override
    protected void onDisable() {
        lastBlockTick = Long.MIN_VALUE;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastBlockTick = Long.MIN_VALUE;
    }
}
