package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/**
 * "W-tap" sprint reset performed on attack. Because {@code GameApi} only lets the module call
 * {@code setSprinting}, the reset is implemented as a short window in which sprinting is cleared
 * ({@link #onTick(GameApi)} calls {@code setSprinting(false)} once); afterwards the module
 * releases the reset so the Sprint module can re-enable sprinting.
 *
 * <p>In {@code WTAP} mode the window lasts {@code delay} ticks, in {@code SPRINT_RESET} mode a
 * single tick. A tap only starts on attack while the forward key is held and the player is
 * sprinting, and passes the configured {@code chance} roll.</p>
 */
public final class WTapModule extends AacModule {
    private static final int MODE_WTAP = 0;
    private static final int MODE_SPRINT_RESET = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_SPRINT_RESET, "WTAP", "SPRINT_RESET"));
    private final Setting delay = add(Setting.number("delay", 2.0, 1.0, 5.0, 1.0)
            .visibleWhen(() -> mode.asMode() == MODE_WTAP));
    private final Setting chance = add(Setting.number("chance", 0.8, 0.0, 1.0, 0.05));

    private Rng rng = new Rng();
    private int pendingTicks;
    private boolean resetApplied;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "w_tap";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    @Override
    protected void onEnable() {
        clear();
    }

    @Override
    protected void onDisable() {
        clear();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        clear();
    }

    private void clear() {
        pendingTicks = 0;
        resetApplied = false;
    }

    @Override
    public void onAttack(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return;
        }
        if (pendingTicks > 0 || !game.forwardKeyDown() || !game.isSprinting()) {
            return;
        }
        if (!rng.chance(chance.asNumber())) {
            return;
        }
        pendingTicks = mode.asMode() == MODE_WTAP ? delay.asInt() : 1;
        resetApplied = false;
    }

    @Override
    public void onTick(GameApi game) {
        if (!isEnabled() || pendingTicks <= 0) {
            return;
        }
        if (!resetApplied) {
            game.setSprinting(false);
            resetApplied = true;
        }
        pendingTicks--;
    }

    /** Returns true while a sprint-reset window is pending. */
    public boolean isPending() {
        return pendingTicks > 0;
    }
}
