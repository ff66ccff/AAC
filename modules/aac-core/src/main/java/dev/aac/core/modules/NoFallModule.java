package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a pure decision for resetting fall damage. */
public final class NoFallModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final long NO_TICK = -1L;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting minHeight = add(Setting.number("min_height", 3.0, 1.0, 10.0, 0.5));
    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 10.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting pauseOnSneak = add(Setting.bool("pause_on_sneak", false));
    private final Setting pauseOnUse = add(Setting.bool("pause_on_use", false));
    private final Setting minFallTicks = add(Setting.number("min_fall_ticks", 0.0, 0.0, 20.0, 1.0));
    private final Setting mlgFallback = add(Setting.bool("mlg_fallback", false));
    private final Setting ignoreElytra = add(Setting.bool("ignore_elytra", false));

    private Rng rng = new Rng();
    private long lastResetTick = NO_TICK;
    private int fallTicks;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "no_fall";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns whether the bridge should reset fall damage at the current tick. */
    public boolean shouldReset(boolean onGround, double fallDistance, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (onGround) {
            fallTicks = 0;
            return false;
        }
        fallTicks++;
        if (!Double.isFinite(fallDistance) || fallDistance < minHeight.asNumber()) {
            return false;
        }
        if (fallTicks < minFallTicks.asInt()) {
            return false;
        }
        if (pauseOnSneak.asBool() && game.isSneaking()) {
            return false;
        }
        if (pauseOnUse.asBool() && game.useKeyDown()) {
            return false;
        }
        long tick = game.tickCount();
        if (lastResetTick != NO_TICK && tick - lastResetTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastResetTick = tick;
        return true;
    }

    /** Returns whether the bridge should fall back to an MLG water bucket. */
    public boolean mlgFallback() {
        return mlgFallback.asBool();
    }

    /** Returns whether fall resets should be skipped while gliding. */
    public boolean ignoreElytra() {
        return ignoreElytra.asBool();
    }

    @Override
    protected void onDisable() {
        lastResetTick = NO_TICK;
        fallTicks = 0;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastResetTick = NO_TICK;
        fallTicks = 0;
    }
}
