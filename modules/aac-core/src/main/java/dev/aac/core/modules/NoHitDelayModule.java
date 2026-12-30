package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a pure attack cooldown decision for the game bridge. */
public final class NoHitDelayModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_ALWAYS = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "ALWAYS"));
    private final Setting delayTicks = add(Setting.number("delay_ticks", 0.0, 0.0, 4.0, 1.0)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyWhileSprinting = add(Setting.bool("only_while_sprinting", false));
    private final Setting resetOnDamage = add(Setting.bool("reset_on_damage", false));
    private final Setting onlyWhileTargeting = add(Setting.bool("only_while_targeting", false));
    private final Setting weaponOnly = add(Setting.bool("weapon_only", false));

    private Rng rng = new Rng();
    private long lastAttackTick = -1000L;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "no_hit_delay";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    @Override
    public void onAttack(GameApi game) {
        if (isEnabled() && game != null) {
            lastAttackTick = game.tickCount();
        }
    }

    @Override
    public void onDamage(GameApi game) {
        if (isEnabled() && resetOnDamage.asBool()) {
            lastAttackTick = -1000L;
        }
    }

    /** Returns whether the bridge may send an attack at the current tick. */
    public boolean canAttack(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return true;
        }
        if (onlyWhileSprinting.asBool() && !game.isSprinting()) {
            return true;
        }
        if (mode.asMode() == MODE_ALWAYS) {
            return true;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return true;
        }
        return ticksSinceAttack(game) >= delayTicks.asInt();
    }

    /** Returns true when the cooldown only applies while targeting a target. */
    public boolean isOnlyWhileTargeting() {
        return onlyWhileTargeting.asBool();
    }

    /** Returns true when the cooldown only applies while holding a weapon. */
    public boolean isWeaponOnly() {
        return weaponOnly.asBool();
    }

    /** Returns the number of ticks since the last recorded attack. */
    public long ticksSinceAttack(GameApi game) {
        if (lastAttackTick == -1000L || game == null) {
            return Long.MAX_VALUE;
        }
        return game.tickCount() - lastAttackTick;
    }

    @Override
    protected void onDisable() {
        lastAttackTick = -1000L;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastAttackTick = -1000L;
    }
}
