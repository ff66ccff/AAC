package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a pure decision for keeping sprint while using an item. */
public final class NoSlowModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final long NO_TICK = Long.MIN_VALUE;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 5.0, 1.0));

    private Rng rng = new Rng();
    private long lastTick = NO_TICK;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "no_slow";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns whether the bridge should keep sprinting during item use. */
    public boolean shouldKeepSprinting(boolean usingItem, boolean sprintKeyDown, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (!usingItem || !sprintKeyDown) {
            return false;
        }
        long tick = game.tickCount();
        if (lastTick != NO_TICK && tick - lastTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastTick = tick;
        return true;
    }

    @Override
    protected void onDisable() {
        lastTick = NO_TICK;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastTick = NO_TICK;
    }
}
