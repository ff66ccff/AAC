package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Prevents walking beyond the edge of supported blocks. */
public final class SafeWalkModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting lookAhead = add(Setting.number("look_ahead", 0.5, 0.1, 1.5, 0.1));
    private final Setting sneak = add(Setting.bool("sneak", true));
    private final Setting minPitch = add(Setting.number("min_pitch", -90.0, -90.0, 90.0, 5.0));
    private final Setting onlyWhileSneaking = add(Setting.bool("only_while_sneaking", false));
    private final Setting disableOnForward = add(Setting.bool("disable_on_forward", false));
    private final Setting onlyWhileUsing = add(Setting.bool("only_while_using", false));
    private final Setting keepSneakTicks = add(Setting.number("keep_sneak_ticks", 0.0, 0.0, 10.0, 1.0));
    private final Setting blocksOnly = add(Setting.bool("blocks_only", false));

    private boolean hasSneakTick;
    private long lastSneakTick;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "safe_walk";
    }

    /** Returns whether the player should sneak to avoid stepping off a ledge. */
    public boolean shouldSneak(boolean onGround, double x, double y, double z, float yaw,
                               SafeWalkModel.SolidCheck check, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || !sneak.asBool()) {
            return false;
        }
        if (game.pitch() < minPitch.asNumber()) {
            return false;
        }
        if (onlyWhileSneaking.asBool() && !game.isSneaking()) {
            return false;
        }
        if (disableOnForward.asBool() && game.forwardKeyDown()) {
            return false;
        }
        if (onlyWhileUsing.asBool() && !game.useKeyDown()) {
            return false;
        }
        boolean edge = SafeWalkModel.shouldSneak(onGround, x, y, z, yaw, lookAhead.asNumber(), check);
        if (edge) {
            lastSneakTick = game.tickCount();
            hasSneakTick = true;
            return true;
        }
        int keep = keepSneakTicks.asInt();
        if (keep > 0 && hasSneakTick && onGround && game.tickCount() - lastSneakTick < keep) {
            return true;
        }
        return false;
    }

    /** Returns whether the bridge should only apply safe walk while holding blocks. */
    public boolean blocksOnly() {
        return blocksOnly.asBool();
    }

    @Override
    protected void onDisable() {
        hasSneakTick = false;
        lastSneakTick = 0L;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        hasSneakTick = false;
        lastSneakTick = 0L;
    }
}
