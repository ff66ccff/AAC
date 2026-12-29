package dev.aac.core.modules;

/** Smooths yaw and pitch changes toward a target rotation. */
public final class AimSmoothingModel {
    private double speed = 0.5;
    private double maxStepDegrees = 10.0;

    /** Sets the interpolation factor, clamped to [0, 1]. */
    public void setSpeed(double speed) {
        this.speed = Double.isNaN(speed) ? 0.0 : clamp(speed, 0.0, 1.0);
    }

    /** Sets the maximum rotation step in degrees, clamped to [0.1, 180]. */
    public void setMaxStepDegrees(double max) {
        this.maxStepDegrees = Double.isNaN(max) ? 0.1 : clamp(max, 0.1, 180.0);
    }

    /**
     * Moves yaw toward the target by the configured speed and step limit. The shortest angular
     * difference is used, with an exact 180-degree tie resolved as positive. The result is
     * normalized to (-180, 180].
     */
    public double stepTowards(double current, double target) {
        double difference = wrapDegrees(target - current);
        double desired = difference * speed;
        double step = clamp(desired, -maxStepDegrees, maxStepDegrees);
        return wrapDegrees(current + step);
    }

    /** Returns the next {yaw, pitch}; pitch is clamped to [-90, 90] degrees. */
    public double[] step(double yaw, double pitch, double targetYaw, double targetPitch) {
        return new double[] {
                stepTowards(yaw, targetYaw),
                clamp(stepTowards(pitch, targetPitch), -90.0, 90.0)
        };
    }

    /** Returns true when the shortest angular difference is within the given tolerance. */
    public boolean reached(double current, double target, double toleranceDegrees) {
        return Math.abs(wrapDegrees(target - current)) <= toleranceDegrees;
    }

    private static double wrapDegrees(double angle) {
        double wrapped = angle % 360.0;
        if (wrapped <= -180.0) {
            wrapped += 360.0;
        }
        return wrapped > 180.0 ? wrapped - 360.0 : wrapped;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return value < minimum ? minimum : (value > maximum ? maximum : value);
    }
}
