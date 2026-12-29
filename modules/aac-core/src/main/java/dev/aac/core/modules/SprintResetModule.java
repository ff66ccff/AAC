package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a pure decision for a sprint reset during an attack. */
public final class SprintResetModule extends AacModule {
    private static final int MODE_LEGIT = 0;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting delay = add(Setting.number("delay", 1.0, 0.0, 5.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));

    private Rng rng = new Rng();
    private long lastResetTick = -1L;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "sprint_reset";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns whether the bridge should reset sprinting for the current attack. */
    public boolean shouldReset(boolean sprinting, boolean forwardPressed, boolean attacking, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (!sprinting || !forwardPressed || !attacking) {
            return false;
        }
        if (lastResetTick >= 0L && game.tickCount() - lastResetTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastResetTick = game.tickCount();
        return true;
    }

    @Override
    protected void onDisable() {
        lastResetTick = -1L;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastResetTick = -1L;
    }
}
