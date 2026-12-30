package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a pure decision for whether the bridge should block. */
public final class AutoBlockModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;
    private static final int MODE_INTERACT = 2;
    private static final int MODE_SWAP = 3;
    private static final int MODE_DUAL = 4;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT,
            "LEGIT", "STATIC", "INTERACT", "SWAP", "DUAL"));
    private final Setting range = add(Setting.number("range", 3.5, 1.0, 6.0, 0.1));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting delay = add(Setting.number("delay", 1.0, 0.0, 10.0, 1.0));
    private final Setting maxHurtTime = add(Setting.number("max_hurt_time", 10.0, 0.0, 10.0, 1.0));
    private final Setting minRange = add(Setting.number("min_range", 0.0, 0.0, 3.0, 0.1));
    private final Setting onlyWhileLeftClicking = add(Setting.bool("only_while_left_clicking", false));
    private final Setting onlyWhileHurt = add(Setting.bool("only_while_hurt", false));
    private final Setting playersOnly = add(Setting.bool("players_only", false));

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
        if (!holdingSword || !Double.isFinite(targetDistance) || targetDistance <= 0.0D
                || targetDistance > range.asNumber()) {
            return false;
        }
        if (targetDistance < minRange.asNumber()) {
            return false;
        }
        if (onlyWhileLeftClicking.asBool() && !game.attackKeyDown()) {
            return false;
        }
        if (onlyWhileHurt.asBool() && game.playerHurtTime() <= 0) {
            return false;
        }
        if (game.playerHurtTime() > maxHurtTime.asInt()) {
            return false;
        }
        if (useKeyDown && !isDualMode()) {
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

    /** Returns true when auto block should ignore non-player targets. */
    public boolean isPlayersOnly() {
        return playersOnly.asBool();
    }

    /** Returns true when the INTERACT packet-style mode is selected. */
    public boolean isInteractMode() {
        return mode.asMode() == MODE_INTERACT;
    }

    /** Returns true when SWAP mode should switch to a sword before blocking. */
    public boolean isSwapMode() {
        return mode.asMode() == MODE_SWAP;
    }

    /** Returns true when DUAL mode allows blocking while the use key is held. */
    public boolean isDualMode() {
        return mode.asMode() == MODE_DUAL;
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
