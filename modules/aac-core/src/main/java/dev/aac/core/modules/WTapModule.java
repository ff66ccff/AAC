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
    private static final int MODE_SILENT = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_SPRINT_RESET,
            "WTAP", "SPRINT_RESET", "SILENT"));
    private final Setting delay = add(Setting.number("delay", 2.0, 1.0, 5.0, 1.0)
            .visibleWhen(() -> mode.asMode() == MODE_WTAP));
    private final Setting chance = add(Setting.number("chance", 0.8, 0.0, 1.0, 0.05));
    private final Setting onlyWhileSprinting = add(Setting.bool("only_while_sprinting", true));
    private final Setting onlyWhileForward = add(Setting.bool("only_while_forward", true));
    private final Setting resetDelay = add(Setting.number("reset_delay", 0.0, 0.0, 5.0, 1.0));
    private final Setting delayBetweenReset = add(Setting.number("delay_between_reset", 0.0, 0.0, 20.0, 1.0));
    private final Setting playersOnly = add(Setting.bool("players_only", false));
    private final Setting disableWhileChasing = add(Setting.bool("disable_while_chasing", false));

    /** Raven XD's default "Hittable hurt time" threshold for players-only taps. */
    private static final int HITTABLE_HURT_TIME = 3;
    private static final float CHASE_FACING_FOV = 90.0f;

    private Rng rng = new Rng();
    private int pendingTicks;
    private int preDelayTicks;
    private long lastResetTick = Long.MIN_VALUE;
    private boolean resetApplied;
    private boolean silentReset;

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
        preDelayTicks = 0;
        resetApplied = false;
        silentReset = false;
        lastResetTick = Long.MIN_VALUE;
    }

    @Override
    public void onAttack(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return;
        }
        if (pendingTicks > 0 || preDelayTicks > 0) {
            return;
        }
        if (onlyWhileForward.asBool() && !game.forwardKeyDown()) {
            return;
        }
        if (onlyWhileSprinting.asBool() && !game.isSprinting()) {
            return;
        }
        if (playersOnly.asBool()) {
            if (!game.targetIsPlayer() || game.targetHurtTime() > HITTABLE_HURT_TIME) {
                return;
            }
        } else if (!game.targetIsLiving()) {
            return;
        }
        if (disableWhileChasing.asBool()
                && game.targetDistanceSq() > 1.0
                && !game.targetFacingPlayer(CHASE_FACING_FOV)) {
            return;
        }
        if (lastResetTick != Long.MIN_VALUE
                && game.tickCount() - lastResetTick < delayBetweenReset.asInt()) {
            return;
        }
        if (!rng.chance(chance.asNumber())) {
            return;
        }
        pendingTicks = mode.asMode() == MODE_WTAP ? delay.asInt() : 1;
        preDelayTicks = resetDelay.asInt();
        resetApplied = false;
        silentReset = false;
        lastResetTick = game.tickCount();
    }

    @Override
    public void onTick(GameApi game) {
        if (!isEnabled() || pendingTicks <= 0) {
            return;
        }
        if (!resetApplied) {
            if (preDelayTicks > 0) {
                preDelayTicks--;
                return;
            }
            if (mode.asMode() == MODE_SILENT) {
                silentReset = true;
            } else {
                game.setSprinting(false);
            }
            resetApplied = true;
        }
        pendingTicks--;
    }

    /** Returns true while a sprint-reset window is pending. */
    public boolean isPending() {
        return pendingTicks > 0 || preDelayTicks > 0;
    }

    /** Consumes one pending silent packet reset for the game bridge. */
    public boolean consumeSilentReset() {
        if (!silentReset) return false;
        silentReset = false;
        return true;
    }

    /** Returns true when the selected mode is the packet-level silent reset. */
    public boolean isSilentMode() {
        return mode.asMode() == MODE_SILENT;
    }

    /** Returns true when only players should trigger the tap. */
    public boolean isPlayersOnly() {
        return playersOnly.asBool();
    }

    /** Returns true when the tap should be suppressed while chasing a target. */
    public boolean isDisabledWhileChasing() {
        return disableWhileChasing.asBool();
    }
}
