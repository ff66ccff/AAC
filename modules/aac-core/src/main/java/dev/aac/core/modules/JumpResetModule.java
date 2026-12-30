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
    private final Setting onlyWhileHurt = add(Setting.bool("only_while_hurt", false));
    private final Setting onlyWhileSprinting = add(Setting.bool("only_while_sprinting", false));
    private final Setting onlyWhileTargeting = add(Setting.bool("only_while_targeting", false));
    private final Setting weaponOnly = add(Setting.bool("weapon_only", false));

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
        if (onlyWhileSprinting.asBool() && !game.isSprinting()) {
            return false;
        }
        if (onlyWhileHurt.asBool() && game.playerHurtTime() <= 0) {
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

    /** Returns true when jump reset only applies while targeting an entity. */
    public boolean isOnlyWhileTargeting() {
        return onlyWhileTargeting.asBool();
    }

    /** Returns true when jump reset only applies while holding a weapon. */
    public boolean isWeaponOnly() {
        return weaponOnly.asBool();
    }
}
