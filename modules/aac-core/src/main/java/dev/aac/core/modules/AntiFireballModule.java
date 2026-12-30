package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a configurable decision for attacking an incoming fireball. */
public final class AntiFireballModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "AGGRESSIVE"));
    private final Setting range = add(Setting.number("range", 6.0, 2.0, 16.0, 0.5));
    private final Setting delay = add(Setting.number("delay", 1.0, 0.0, 10.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting minSpeed = add(Setting.number("min_speed", 0.0, 0.0, 10.0, 0.1));
    private final Setting maxSpeed = add(Setting.number("max_speed", 0.0, 0.0, 20.0, 0.5));
    private final Setting onlyWhileHolding = add(Setting.bool("only_while_holding", false));
    private final Setting weaponOnly = add(Setting.bool("weapon_only", false));
    private final Setting throughWalls = add(Setting.bool("through_walls", false));

    private Rng rng = new Rng();
    private boolean hasAttacked;
    private long lastAttackTick;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "anti_fireball";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns whether the bridge should attack the fireball now. */
    public boolean shouldAttack(double fireballDistance, double fireballSpeed, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (!Double.isFinite(fireballDistance) || !(fireballDistance > 0.0)
                || fireballDistance > range.asNumber()) {
            return false;
        }
        if (!Double.isFinite(fireballSpeed) || !(fireballSpeed > 0.0)) {
            return false;
        }
        if (fireballSpeed < minSpeed.asNumber()) {
            return false;
        }
        if (maxSpeed.asNumber() > 0.0 && fireballSpeed > maxSpeed.asNumber()) {
            return false;
        }
        if (onlyWhileHolding.asBool() && !game.attackKeyDown()) {
            return false;
        }
        long tick = game.tickCount();
        if (hasAttacked && tick - lastAttackTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastAttackTick = tick;
        hasAttacked = true;
        return true;
    }

    @Override
    protected void onEnable() {
        resetAttackState();
    }

    @Override
    protected void onDisable() {
        resetAttackState();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        resetAttackState();
    }

    private void resetAttackState() {
        hasAttacked = false;
        lastAttackTick = 0L;
    }

    /** Returns true when anti-fireball should only run with a weapon in hand. */
    public boolean isWeaponOnly() {
        return weaponOnly.asBool();
    }

    /** Returns true when anti-fireball should ignore line-of-sight blockers. */
    public boolean hitsThroughWalls() {
        return throughWalls.asBool();
    }
}
