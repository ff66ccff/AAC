package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/**
 * Provides a "good moment to hit" decision through {@link #shouldAttack(GameApi)}. The bridge
 * can consult it before sending an attack so that, in {@code DYNAMIC} mode, attacks are held
 * back for the first {@code wait_ticks} ticks after the player took damage. With
 * {@code only_while_hurt} enabled the decision is derived purely from the remaining
 * {@code playerHurtTime()}; otherwise the window is measured from {@link #onDamage(GameApi)}
 * using {@code game.tickCount()}. Since {@code GameApi} cannot cancel attacks yet, the module
 * does not act on its own in {@link #onTick(GameApi)}.
 */
public final class HitSelectModule extends AacModule {
    private static final int MODE_DYNAMIC = 0;
    private static final int MODE_ALWAYS = 1;
    private static final int MODE_NEVER = 2;
    /** Vanilla {@code EntityLivingBase.maxHurtTime}: hurtTime starts at 10 on damage. */
    private static final int MAX_HURT_TIME = 10;

    private final Setting mode = add(Setting.mode("mode", MODE_DYNAMIC, "DYNAMIC", "ALWAYS", "NEVER"));
    private final Setting waitTicks = add(Setting.number("wait_ticks", 3.0, 1.0, 10.0, 1.0)
            .visibleWhen(() -> mode.asMode() == MODE_DYNAMIC));
    private final Setting onlyWhileHurt = add(Setting.bool("only_while_hurt", true)
            .visibleWhen(() -> mode.asMode() == MODE_DYNAMIC));
    private final Setting onlyWhileJumping = add(Setting.bool("only_while_jumping", false)
            .visibleWhen(() -> mode.asMode() == MODE_DYNAMIC));
    private final Setting disableOnLowHealth = add(Setting.bool("disable_on_low_health", false));
    private final Setting health = add(Setting.number("health", 6.0, 0.0, 20.0, 1.0)
            .visibleWhen(() -> this.disableOnLowHealth.asBool()));
    private final Setting fakeSwing = add(Setting.bool("fake_swing", false));

    private long hurtSinceTick = -1L;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "hit_select";
    }

    @Override
    public void onDamage(GameApi game) {
        if (isEnabled()) {
            hurtSinceTick = game == null ? -1L : game.tickCount();
        }
    }

    @Override
    protected void onEnable() {
        hurtSinceTick = -1L;
    }

    @Override
    protected void onDisable() {
        hurtSinceTick = -1L;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        hurtSinceTick = -1L;
    }

    /**
     * Returns whether the bridge should allow an attack right now. Always true when the module
     * is disabled or in {@code ALWAYS} mode, never in {@code NEVER} mode. In {@code DYNAMIC}
     * mode the attack is held back during the configured window after taking damage.
     */
    public boolean shouldAttack(GameApi game) {
        if (!isEnabled() || game == null) {
            return true;
        }
        if (mode.asMode() == MODE_ALWAYS) {
            return true;
        }
        if (mode.asMode() == MODE_NEVER) {
            return false;
        }
        if (!game.inWorld()) {
            return true;
        }
        if (disableOnLowHealth.asBool() && game.playerHealth() <= health.asNumber()) {
            return true;
        }
        if (onlyWhileJumping.asBool() && !game.jumpKeyDown()) {
            return true;
        }
        long window = waitTicks.asInt();
        int hurt = game.playerHurtTime();
        if (onlyWhileHurt.asBool()) {
            if (hurt <= 0) {
                return true;
            }
            int elapsed = MAX_HURT_TIME - Math.min(MAX_HURT_TIME, hurt);
            return elapsed >= window;
        }
        long now = game.tickCount();
        if (hurtSinceTick >= 0L) {
            return now - hurtSinceTick >= window;
        }
        if (hurt > 0) {
            int elapsed = MAX_HURT_TIME - Math.min(MAX_HURT_TIME, hurt);
            return elapsed >= window;
        }
        return true;
    }

    /** Returns true when blocked attacks should emit a client-side swing animation. */
    public boolean usesFakeSwing() {
        return fakeSwing.asBool();
    }
}
