package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.modules.render.SilentAuraModel;
import dev.aac.core.modules.render.SilentAuraModel.Target;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Evaluates a single attack candidate without changing the player's view. */
public final class SilentAuraModule extends AacModule {
    private final Setting range;
    private final Setting fov;
    private final Setting delay;
    private final Setting chance;
    private final Setting playersOnly;

    private Rng rng = new Rng();
    private boolean hasAttacked;
    private long lastAttackTick;

    /** Registers the settings in display order. Both modes share the same target checks. */
    public SilentAuraModule() {
        add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
        range = add(Setting.number("range", 4.5, 3.0, 6.0, 0.1));
        fov = add(Setting.number("fov", 90.0, 10.0, 360.0, 5.0));
        delay = add(Setting.number("delay", 2.0, 0.0, 10.0, 1.0));
        chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
        playersOnly = add(Setting.bool("players_only", true));
    }

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "silent_aura";
    }

    /** Supplies a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns whether to attack the candidate now. Only an approval starts the cooldown. */
    public boolean shouldAttack(String name, double x, double y, double z, double health,
                                boolean isPlayer, double eyeX, double eyeY, double eyeZ,
                                float yaw, float pitch, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (playersOnly.asBool() && !isPlayer) {
            return false;
        }

        double maxRange = range.asNumber();
        Target candidate = new Target(name, x, y, z, health, isPlayer);
        Target target = SilentAuraModel.pick(new Target[] {candidate}, eyeX, eyeY, eyeZ,
                yaw, pitch, maxRange, fov.asNumber());
        if (target == null) {
            return false;
        }
        double dx = target.x - eyeX;
        double dy = target.y - eyeY;
        double dz = target.z - eyeZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!SilentAuraModel.shouldAttack(target, distance, maxRange)) {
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
    public void onWorldLeave(GameApi game) {
        resetCooldown();
    }

    @Override
    protected void onDisable() {
        resetCooldown();
    }

    private void resetCooldown() {
        hasAttacked = false;
        lastAttackTick = 0L;
    }
}
