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
    private final Setting minHealth;
    private final Setting maxHealth;
    private final Setting onlyWhileClicking;
    private final Setting rotation;
    private final Setting swing;
    private final Setting aimInvisible;
    private final Setting throughWalls;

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
        minHealth = add(Setting.number("min_health", 0.0, 0.0, 20.0, 0.5));
        maxHealth = add(Setting.number("max_health", 40.0, 0.0, 40.0, 0.5));
        onlyWhileClicking = add(Setting.bool("only_while_clicking", false));
        rotation = add(Setting.mode("rotation", 0, "SILENT", "VISIBLE"));
        swing = add(Setting.bool("swing", false));
        aimInvisible = add(Setting.bool("aim_invisible", true));
        throughWalls = add(Setting.bool("through_walls", false));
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

    /** Returns whether the target passes the cheap filters before view selection. */
    public boolean isTargetEligible(boolean isPlayer, double health, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (playersOnly.asBool() && !isPlayer) {
            return false;
        }
        if (!Double.isFinite(health)) {
            return false;
        }
        double lowHealth = Math.min(minHealth.asNumber(), maxHealth.asNumber());
        double highHealth = Math.max(minHealth.asNumber(), maxHealth.asNumber());
        return health >= lowHealth && health <= highHealth;
    }

    /**
     * Returns a randomized, sensitivity-quantized aim step towards the target. The step is
     * bounded per attack and jitters the aim point slightly so consecutive rotations do not
     * snap to an exact center coordinate.
     */
    public float[] aimRotation(double x, double y, double z, double eyeX, double eyeY,
                               double eyeZ, float yaw, float pitch, GameApi game) {
        double dx = x - eyeX;
        double dy = y + 
                dev.aac.core.human.Jitter.gaussianJitter(rng, 0.20, 0.45) - eyeY;
        double dz = z - eyeZ;
        dx += dev.aac.core.human.Jitter.gaussianJitter(rng, 0.04, 0.12);
        dz += dev.aac.core.human.Jitter.gaussianJitter(rng, 0.04, 0.12);
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double aimYaw = dev.aac.core.human.Jitter.wrapDegrees(
                Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        double aimPitch = dev.aac.core.human.Jitter.clamp(
                -Math.toDegrees(Math.atan2(dy, horizontal)), -90.0, 90.0);
        double yawDelta = dev.aac.core.human.Jitter.wrapAngleDifference(yaw, aimYaw);
        double pitchDelta = aimPitch - pitch;
        double maxStep = rng.range(7.0, 16.0);
        double fraction = rng.range(0.45, 0.80);
        double yawMove = dev.aac.core.human.Jitter.clamp(yawDelta * fraction, -maxStep, maxStep);
        double pitchMove = dev.aac.core.human.Jitter.clamp(pitchDelta * fraction, -maxStep, maxStep);
        double jitterYaw = dev.aac.core.human.Jitter.gaussianJitter(rng, 0.20, 0.55);
        double jitterPitch = dev.aac.core.human.Jitter.gaussianJitter(rng, 0.15, 0.40);
        float nextYaw = (float) dev.aac.core.human.Jitter.wrapDegrees(yaw + yawMove + jitterYaw);
        float nextPitch = (float) dev.aac.core.human.Jitter.clamp(
                pitch + pitchMove + jitterPitch, -90.0, 90.0);
        return dev.aac.core.human.RotationUtil.fixSensitivity(
                nextYaw, nextPitch, yaw, pitch, game.mouseSensitivity());
    }

    /** Returns whether to attack the candidate now. Only an approval starts the cooldown. */
    public boolean shouldAttack(String name, double x, double y, double z, double health,
                                boolean isPlayer, double eyeX, double eyeY, double eyeZ,
                                float yaw, float pitch, GameApi game) {
        if (!isTargetEligible(isPlayer, health, game)) {
            return false;
        }
        if (onlyWhileClicking.asBool() && !game.attackKeyDown()) {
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
        if (rotation.asMode() == 1) {
            float[] step = aimRotation(target.x, target.y, target.z, eyeX, eyeY, eyeZ,
                    game.yaw(), game.pitch(), game);
            game.setYaw(step[0]);
            game.setPitch(step[1]);
        }
        if (swing.asBool()) {
            game.swing();
        }
        return true;
    }

    /** Returns true when attacks should send server-only rotation packets. */
    public boolean rotationSilent() {
        return rotation.asMode() == 0;
    }

    /** Returns the configured minimum attack interval in ticks. */
    public int attackDelayTicks() {
        return delay.asInt();
    }

    /** Returns true when invisible targets remain eligible for attack selection. */
    public boolean aimsInvisible() {
        return aimInvisible.asBool();
    }

    /** Returns true when targeting should ignore line-of-sight blockers. */
    public boolean hitsThroughWalls() {
        return throughWalls.asBool();
    }

    @Override
    protected void onEnable() {
        resetCooldown();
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
