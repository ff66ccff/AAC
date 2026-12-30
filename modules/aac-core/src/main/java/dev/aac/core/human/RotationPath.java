package dev.aac.core.human;

/**
 * A single human-like aim movement from a start rotation to a target rotation.
 *
 * <p>Duration is angular distance divided by speed (minimum 30 ms). Progress is
 * eased with a smoothstep curve blended toward linear motion by
 * {@code (1 - smoothness)}. With 20% probability (suppressed when smoothness is
 * above 0.8) the dominant axis overshoots by 1-4 degrees and settles back after
 * 80% of the duration. A small band-limited wobble (amplitude 0.25 degrees times
 * {@code (1 - t)}) is added on the minor axis only, so the dominant axis remains
 * monotonic apart from the overshoot tail.</p>
 */
public final class RotationPath {

    private static final double MIN_DURATION_SECONDS = 0.03;
    private static final double OVERSHOOT_PROBABILITY = 0.20;
    private static final double OVERSHOOT_SUPPRESS_ABOVE = 0.80;
    private static final double OVERSHOOT_START = 0.80;
    private static final double WOBBLE_AMPLITUDE = 0.25;

    private final double yaw0;
    private final double pitch0;
    private final double yaw1;
    private final double pitch1;
    private final double deltaYaw;
    private final double deltaPitch;
    private final double smoothness;
    private final double duration;
    private final int noiseSeed;
    private final boolean overshoot;
    private final double overshootDegrees;
    private final boolean dominantIsYaw;
    private final double dominantSign;

    /**
     * Creates a rotation path.
     *
     * @param rng            random source for overshoot roll, amplitude and noise seed
     * @param yaw0           start yaw in degrees
     * @param pitch0         start pitch in degrees
     * @param yaw1           target yaw in degrees
     * @param pitch1         target pitch in degrees
     * @param speedDegPerSec angular speed in degrees per second
     * @param smoothness     easing amount in {@code [0, 1]}; higher is smoother with less overshoot
     */
    public RotationPath(Rng rng, double yaw0, double pitch0, double yaw1, double pitch1,
                        double speedDegPerSec, double smoothness) {
        this.yaw0 = yaw0;
        this.pitch0 = pitch0;
        this.yaw1 = yaw1;
        this.pitch1 = pitch1;
        this.smoothness = Double.isNaN(smoothness) ? 0.0 : Jitter.clamp(smoothness, 0.0, 1.0);
        this.deltaYaw = Jitter.wrapAngleDifference(yaw0, yaw1);
        this.deltaPitch = pitch1 - pitch0;
        double distance = Math.hypot(deltaYaw, deltaPitch);
        double speed = speedDegPerSec > 0.0 ? speedDegPerSec : 180.0;
        this.duration = Math.max(MIN_DURATION_SECONDS, distance / speed);
        this.noiseSeed = rng.rangeInt(Integer.MIN_VALUE, Integer.MAX_VALUE);
        this.dominantIsYaw = Math.abs(deltaYaw) >= Math.abs(deltaPitch);
        this.dominantSign = (dominantIsYaw ? deltaYaw : deltaPitch) >= 0.0 ? 1.0 : -1.0;

        if (this.smoothness > OVERSHOOT_SUPPRESS_ABOVE || distance < 1.0e-9) {
            this.overshoot = false;
            this.overshootDegrees = 0.0;
        } else {
            this.overshoot = rng.chance(OVERSHOOT_PROBABILITY);
            this.overshootDegrees = this.overshoot ? rng.range(1.0, 4.0) : 0.0;
        }
    }

    /**
     * Samples the rotation at the given elapsed time.
     *
     * @param secondsElapsed seconds since the movement started
     * @return two-element array {@code {yaw, pitch}} in degrees
     */
    public double[] sample(double secondsElapsed) {
        if (Double.isNaN(secondsElapsed) || secondsElapsed <= 0.0) {
            return new double[] {yaw0, pitch0};
        }
        if (secondsElapsed >= duration) {
            return new double[] {yaw1, pitch1};
        }
        double t = secondsElapsed / duration;
        double eased = AimNoise.smoothStep(0.0, 1.0, t);
        double progress = smoothness * eased + (1.0 - smoothness) * t;
        double yaw = yaw0 + deltaYaw * progress;
        double pitch = pitch0 + deltaPitch * progress;

        if (overshoot && t > OVERSHOOT_START) {
            double tail = (t - OVERSHOOT_START) / (1.0 - OVERSHOOT_START);
            double amount = overshootDegrees * Math.sin(Math.PI * tail) * (1.0 - 0.5 * tail)
                    * dominantSign;
            if (dominantIsYaw) {
                yaw += amount;
            } else {
                pitch += amount;
            }
        }

        double wobbleScale = WOBBLE_AMPLITUDE * (1.0 - t);
        if (wobbleScale > 0.0) {
            if (dominantIsYaw) {
                pitch += AimNoise.fractal1D(null, noiseSeed, t * 6.0, 3) * wobbleScale;
            } else {
                yaw += AimNoise.fractal1D(null, noiseSeed, t * 6.0, 3) * wobbleScale;
            }
        }
        return new double[] {yaw, pitch};
    }

    /**
     * Returns whether the movement has reached its total duration.
     *
     * @param secondsElapsed seconds since the movement started
     * @return {@code true} once the path is complete
     */
    public boolean isFinished(double secondsElapsed) {
        return secondsElapsed >= duration;
    }

    /**
     * Returns the total duration of this path in seconds.
     *
     * @return duration in seconds, never below 0.03
     */
    public double durationSeconds() {
        return duration;
    }

    /**
     * Returns a fresh copy of the target rotation.
     *
     * @return two-element array {@code {yawTarget, pitchTarget}} in degrees
     */
    public double[] target() {
        return new double[] {yaw1, pitch1};
    }
}
