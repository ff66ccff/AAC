package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Jitter;
import dev.aac.core.human.Rng;
import dev.aac.core.human.RotationPath;
import dev.aac.core.human.RotationUtil;
import dev.aac.core.modules.combat.TargetSwitchModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Follows a supplied target with a reaction delay and a human or linear rotation path. */
public final class AimAssistModule extends AacModule {
    /** Supplies the rotation the module should aim at, or null when there is no target. */
    public interface TargetProvider {
        /** Returns {@code {yaw, pitch}} in degrees, or null when no target is available. */
        double[] target(GameApi game);
    }

    /** Supplies eligible targets by stable ID and resolves the chosen rotation. */
    public interface CandidateProvider {
        /** Returns current distances in tie-breaking order, or an empty map for no targets. */
        Map<String, Double> distances(GameApi game);
        /** Returns the chosen target's {yaw, pitch} in degrees, or null if it disappeared. */
        double[] target(GameApi game, String id);
    }

    private static final int HUMANIZE_HUMAN = 0;
    private static final int HUMANIZE_NONE = 1;
    private static final double TICK_SECONDS = 0.05;
    private static final double STOP_ERROR_DEG = 0.05;
    private static final double TARGET_CHANGE_DEG = 3.0;
    private static final double MAX_PITCH = 90.0;

    private final Setting speed = add(Setting.number("speed", 120.0, 30.0, 600.0, 5.0));
    private final Setting smoothSpeed = add(Setting.number("smooth_speed", 0.5, 0.05, 1.0, 0.05));
    private final Setting maxStep = add(Setting.number("max_step", 10.0, 0.5, 180.0, 0.5));
    private final Setting smoothness = add(Setting.number("smoothness", 0.65, 0.0, 1.0, 0.05)
            .visibleWhen(() -> this.humanize.asMode() == HUMANIZE_HUMAN));
    private final Setting range = add(Setting.number("range", 25.0, 5.0, 180.0, 1.0));
    private final Setting vertical = add(Setting.bool("vertical", true));
    private final Setting humanize = add(Setting.mode("humanize", HUMANIZE_HUMAN, "HUMAN", "NONE"));
    private final Setting reaction = add(Setting.number("reaction", 0.14, 0.0, 0.5, 0.01));
    private final Setting switchMargin = add(Setting.number("switch_margin", 1.0, 0, 10, 0.5));
    private final Setting stickyTicks = add(Setting.number("sticky_ticks", 8, 0, 100, 1));
    private final Setting onlyWhileClicking = add(Setting.bool("only_while_clicking", false));
    private final Setting throughWalls = add(Setting.bool("through_walls", false));
    private final Setting aimInvisible = add(Setting.bool("aim_invisible", true));
    private final Setting ignoreTeams = add(Setting.bool("ignore_teams", false));
    private final Setting weaponOnly = add(Setting.bool("weapon_only", false));

    private final TargetSwitchModel switchModel = new TargetSwitchModel();
    private final AimSmoothingModel smoothingModel = new AimSmoothingModel();
    private String targetId;
    private TargetProvider provider;
    private final Rng rng = new Rng();
    private RotationPath path;
    private boolean tracking;
    private boolean finished;
    private double targetYaw;
    private double targetPitch;
    private long acquiredTick;
    private long pathTick;
    private double reactionDelay;
    private double lastYawError;
    private double lastPitchError;

    @Override public Category category() { return Category.COMBAT; }
    @Override public String id() { return "aim_assist"; }

    /** Attaches the target provider used to locate the aim point (null resets to no target). */
    public void setTargetProvider(TargetProvider provider) {
        this.provider = provider;
        targetId = null;
        switchModel.reset();
    }

    /** Replaces the single-target provider with sticky selection among eligible candidates. */
    public void setCandidateProvider(CandidateProvider candidates) {
        setTargetProvider(candidates == null ? null : game -> {
            Map<String, Double> distances = candidates.distances(game);
            if (distances == null || distances.isEmpty()) return null;
            List<String> ids = new ArrayList<>(distances.size());
            List<Double> values = new ArrayList<>(distances.size());
            for (Map.Entry<String, Double> entry : distances.entrySet()) {
                ids.add(entry.getKey());
                values.add(entry.getValue());
            }
            Double current = targetId == null ? null : distances.get(targetId);
            String next = selectTargetSticky(targetId, current == null ? Double.POSITIVE_INFINITY : current,
                    ids, values, game.tickCount());
            if (next == null || distances.get(next) == null) return null;
            if (!next.equals(targetId)) tracking = false;
            targetId = next;
            return candidates.target(game, next);
        });
    }

    /** Selects by distance using the current settings and this module's last switch tick. */
    public String selectTargetSticky(String currentId, double currentDistance, List<String> ids,
                                     List<Double> distances, long tick) {
        switchModel.setSwitchMargin(switchMargin.asNumber());
        switchModel.setStickyTicks(stickyTicks.asInt());
        return switchModel.select(currentId, currentDistance, ids, distances, tick);
    }

    /** Returns the last computed {@code {yawError, pitchError}} in degrees, or {0, 0}. */
    public double[] currentError() {
        return new double[] {lastYawError, lastPitchError};
    }

    @Override protected void onEnable() { clearTarget(); }
    @Override protected void onDisable() { clearTarget(); }
    @Override public void onWorldLeave(GameApi game) { clearTarget(); }

    private void clearTarget() {
        switchModel.reset();
        targetId = null;
        path = null;
        tracking = false;
        finished = false;
        lastYawError = 0.0;
        lastPitchError = 0.0;
    }

    /** Returns true when target selection should ignore line-of-sight checks. */
    public boolean aimsThroughWalls() {
        return throughWalls.asBool();
    }

    /** Returns true when invisible targets remain eligible for aiming. */
    public boolean aimsInvisible() {
        return aimInvisible.asBool();
    }

    /** Returns true when teammates should be excluded from target selection. */
    public boolean ignoresTeams() {
        return ignoreTeams.asBool();
    }

    /** Returns true when aiming is restricted to weapon items. */
    public boolean isWeaponOnly() {
        return weaponOnly.asBool();
    }

    @Override
    public void onTick(GameApi game) {
        if (!isEnabled()) return;
        if (onlyWhileClicking.asBool() && !game.attackKeyDown()) {
            path = null;
            return;
        }
        double[] target = game.inWorld() && provider != null ? provider.target(game) : null;
        if (target == null || target.length < 2 || !Double.isFinite(target[0])
                || !Double.isFinite(target[1])) {
            clearTarget();
            return;
        }
        double tYaw = target[0];
        double tPitch = Jitter.clamp(target[1], -MAX_PITCH, MAX_PITCH);
        if (!tracking || Math.abs(Jitter.wrapAngleDifference(targetYaw, tYaw)) > TARGET_CHANGE_DEG
                || Math.abs(targetPitch - tPitch) > TARGET_CHANGE_DEG) {
            tracking = true;
            finished = false;
            path = null;
            acquiredTick = game.tickCount();
            reactionDelay = Math.max(0.0, reaction.asNumber() * (1.0 + rng.range(-0.3, 0.3)));
        }
        targetYaw = tYaw;
        targetPitch = tPitch;

        double yawErr = Jitter.wrapAngleDifference(game.yaw(), targetYaw);
        double pitchErr = vertical.asBool() ? targetPitch - game.pitch() : 0.0;
        double distance = Math.hypot(yawErr, pitchErr);
        lastYawError = yawErr;
        lastPitchError = pitchErr;
        if (distance > range.asNumber()) {
            path = null;
            finished = false;
            tracking = false;
            return;
        }
        if (distance < STOP_ERROR_DEG) {
            if (!finished) {
                snap(game, yawErr, pitchErr);
                lastYawError = 0.0;
                lastPitchError = 0.0;
            }
            path = null;
            finished = true;
            return;
        }

        long tick = game.tickCount();
        if (!finished && (tick - acquiredTick) * TICK_SECONDS < reactionDelay) return;
        finished = false;
        if (humanize.asMode() == HUMANIZE_NONE) {
            moveLinear(game, yawErr, pitchErr, distance);
        } else {
            if (path == null) {
                double targetP = vertical.asBool() ? targetPitch : game.pitch();
                path = new RotationPath(rng, game.yaw(), game.pitch(), targetYaw, targetP,
                        speed.asNumber(), smoothness.asNumber());
                pathTick = tick;
            }
            double sampleTime = (tick - pathTick) * TICK_SECONDS;
            double[] sample = path.sample(sampleTime);
            setSmoothedYaw(game, sample[0]);
            if (vertical.asBool()) {
                setSmoothedPitch(game, sample[1]);
            }
            if (path.isFinished(sampleTime)) path = null;
        }
        lastYawError = Jitter.wrapAngleDifference(game.yaw(), targetYaw);
        lastPitchError = vertical.asBool() ? targetPitch - game.pitch() : 0.0;
        if (Math.hypot(lastYawError, lastPitchError) < STOP_ERROR_DEG) {
            snap(game, lastYawError, lastPitchError);
            lastYawError = 0.0;
            lastPitchError = 0.0;
            path = null;
            finished = true;
        }
    }

    private void moveLinear(GameApi game, double yawErr, double pitchErr, double distance) {
        smoothingModel.setSpeed(smoothSpeed.asNumber());
        smoothingModel.setMaxStepDegrees(maxStep.asNumber());
        double maxStep = speed.asNumber() * TICK_SECONDS;
        if (distance <= maxStep) {
            setSmoothedYaw(game, targetYaw);
            if (vertical.asBool()) {
                setSmoothedPitch(game, targetPitch);
            }
            return;
        }
        double fraction = maxStep / distance;
        setSmoothedYaw(game, game.yaw() + yawErr * fraction);
        if (vertical.asBool()) {
            setSmoothedPitch(game, game.pitch() + pitchErr * fraction);
        }
    }

    private void setSmoothedYaw(GameApi game, double target) {
        smoothingModel.setSpeed(smoothSpeed.asNumber());
        smoothingModel.setMaxStepDegrees(maxStep.asNumber());
        float next = (float) smoothingModel.stepTowards(game.yaw(), target);
        game.setYaw(RotationUtil.fixYaw(next, game.yaw(), game.mouseSensitivity()));
    }

    private void setSmoothedPitch(GameApi game, double target) {
        smoothingModel.setSpeed(smoothSpeed.asNumber());
        smoothingModel.setMaxStepDegrees(maxStep.asNumber());
        float next = (float) Jitter.clamp(smoothingModel.stepTowards(game.pitch(), target), -MAX_PITCH, MAX_PITCH);
        game.setPitch(RotationUtil.fixPitch(next, game.pitch(), game.mouseSensitivity()));
    }

    private void snap(GameApi game, double yawErr, double pitchErr) {
        if (Math.abs(yawErr) > 1.0e-9) {
            game.setYaw(RotationUtil.fixYaw((float) Jitter.wrapDegrees(targetYaw), game.yaw(),
                    game.mouseSensitivity()));
        }
        if (vertical.asBool() && Math.abs(pitchErr) > 1.0e-9) {
            game.setPitch(RotationUtil.fixPitch((float) Jitter.clamp(targetPitch, -MAX_PITCH, MAX_PITCH),
                    game.pitch(), game.mouseSensitivity()));
        }
    }
}
