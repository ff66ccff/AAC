package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.HumanProfile;
import dev.aac.core.human.Jitter;
import dev.aac.core.human.Rng;
import dev.aac.core.human.RotationPath;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/**
 * Smooth, human-like aim assist that steers the player's view toward a target supplied by a
 * pluggable {@link TargetProvider}. A new target is acquired after a short randomised reaction
 * delay, then followed with a {@link RotationPath} (HUMAN) or a straight constant-speed sweep
 * sampled once per tick (NONE). Time is derived from {@code game.tickCount()} at 50 ms per tick.
 */
public final class AimAssistModule extends AacModule {
    /** Supplies the rotation the module should aim at, or null when there is no target. */
    public interface TargetProvider {
        /** Returns {@code {yaw, pitch}} in degrees, or null when no target is available. */
        double[] target(GameApi game);
    }

    private static final int HUMANIZE_HUMAN = 0;
    private static final int HUMANIZE_NONE = 1;
    private static final double TICK_SECONDS = 0.05;
    private static final double STOP_ERROR_DEG = 0.05;
    private static final double TARGET_CHANGE_DEG = 3.0;
    private static final double MAX_PITCH = 90.0;

    private final Setting speed = add(Setting.number("speed", 120.0, 30.0, 600.0, 5.0));
    private final Setting smoothness = add(Setting.number("smoothness", 0.65, 0.0, 1.0, 0.05)
            .visibleWhen(() -> this.humanize.asMode() == HUMANIZE_HUMAN));
    private final Setting range = add(Setting.number("range", 25.0, 5.0, 180.0, 1.0));
    private final Setting vertical = add(Setting.bool("vertical", true));
    private final Setting humanize = add(Setting.mode("humanize", HUMANIZE_HUMAN, "HUMAN", "NONE"));
    private final Setting reaction = add(Setting.number("reaction", 0.14, 0.0, 0.5, 0.01));

    private TargetProvider provider = new TargetProvider() {
        @Override
        public double[] target(GameApi game) {
            return null;
        }
    };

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

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "aim_assist";
    }

    /** Attaches the target provider used to locate the aim point (null resets to no target). */
    public void setTargetProvider(TargetProvider provider) {
        this.provider = provider == null ? new TargetProvider() {
            @Override
            public double[] target(GameApi game) {
                return null;
            }
        } : provider;
    }

    /** Returns the last computed {@code {yawError, pitchError}} in degrees, or {0, 0}. */
    public double[] currentError() {
        return new double[] {lastYawError, lastPitchError};
    }

    @Override
    protected void onEnable() {
        clearTarget();
    }

    @Override
    protected void onDisable() {
        clearTarget();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        clearTarget();
    }

    private void clearTarget() {
        path = null;
        tracking = false;
        finished = false;
        lastYawError = 0.0;
        lastPitchError = 0.0;
    }

    @Override
    public void onTick(GameApi game) {
        if (!isEnabled()) {
            return;
        }
        if (!game.inWorld()) {
            clearTarget();
            return;
        }
        double[] target = provider.target(game);
        if (target == null || target.length < 2 || Double.isNaN(target[0]) || Double.isNaN(target[1])) {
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
            double scale = 1.0 + rng.range(-0.3, 0.3);
            reactionDelay = Math.max(0.0, reaction.asNumber() * scale);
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
        if (!finished) {
            double elapsed = (tick - acquiredTick) * TICK_SECONDS;
            if (elapsed < reactionDelay) {
                return;
            }
        }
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
            game.setYaw((float) Jitter.wrapDegrees(sample[0]));
            if (vertical.asBool()) {
                game.setPitch((float) Jitter.clamp(sample[1], -MAX_PITCH, MAX_PITCH));
            }
            if (path.isFinished(sampleTime)) {
                path = null;
            }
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
        double maxStep = speed.asNumber() * TICK_SECONDS;
        if (distance <= maxStep) {
            game.setYaw((float) Jitter.wrapDegrees(targetYaw));
            if (vertical.asBool()) {
                game.setPitch((float) Jitter.clamp(targetPitch, -MAX_PITCH, MAX_PITCH));
            }
            return;
        }
        double fraction = maxStep / distance;
        game.setYaw((float) Jitter.wrapDegrees(game.yaw() + yawErr * fraction));
        if (vertical.asBool()) {
            game.setPitch((float) Jitter.clamp(game.pitch() + pitchErr * fraction, -MAX_PITCH, MAX_PITCH));
        }
    }

    private void snap(GameApi game, double yawErr, double pitchErr) {
        if (Math.abs(yawErr) > 1.0e-9) {
            game.setYaw((float) Jitter.wrapDegrees(targetYaw));
        }
        if (vertical.asBool() && Math.abs(pitchErr) > 1.0e-9) {
            game.setPitch((float) Jitter.clamp(targetPitch, -MAX_PITCH, MAX_PITCH));
        }
    }
}
