package dev.aac.core.modules.render;

/** Stateless helpers for working with angles and interpolation. */
public final class AngleMathModel {
    private AngleMathModel() {
    }

    /** Normalizes degrees to [-180, 180), returning zero for non-finite input. */
    public static double wrapDegrees(double degrees) {
        if (Double.isNaN(degrees) || Double.isInfinite(degrees)) {
            return 0.0;
        }
        double wrapped = degrees % 360.0;
        if (wrapped < -180.0) {
            wrapped += 360.0;
        } else if (wrapped >= 180.0) {
            wrapped -= 360.0;
        }
        return wrapped == 0.0 ? 0.0 : wrapped;
    }

    /** Returns the shortest signed difference from one angle to another. */
    public static double shortestDelta(double from, double to) {
        return wrapDegrees(to - from);
    }

    /** Interpolates along the shortest angular path with t clamped to [0, 1]. */
    public static double lerpAngle(double from, double to, double t) {
        double amount = clampUnit(t);
        return wrapDegrees(from + shortestDelta(from, to) * amount);
    }

    /** Linearly interpolates between two values with t clamped to [0, 1]. */
    public static double lerp(double a, double b, double t) {
        double amount = clampUnit(t);
        return a + (b - a) * amount;
    }

    /** Clamps pitch to [-90, 90], returning zero for NaN. */
    public static double clampPitch(double pitch) {
        if (Double.isNaN(pitch)) {
            return 0.0;
        }
        return pitch < -90.0 ? -90.0 : (pitch > 90.0 ? 90.0 : pitch);
    }

    /** Normalizes yaw to [0, 360), returning zero for non-finite input. */
    public static double wrapYaw360(double yaw) {
        if (Double.isNaN(yaw) || Double.isInfinite(yaw)) {
            return 0.0;
        }
        double wrapped = yaw % 360.0;
        if (wrapped < 0.0) {
            wrapped += 360.0;
        }
        return wrapped == 0.0 ? 0.0 : wrapped;
    }

    /** Returns the nearest cardinal direction index: south, west, north, then east. */
    public static int toDirection(double yaw) {
        double normalized = wrapDegrees(yaw);
        int sector = (int) Math.floor((normalized + 45.0) / 90.0);
        return (sector + 4) % 4;
    }

    private static double clampUnit(double value) {
        if (Double.isNaN(value) || value < 0.0) {
            return 0.0;
        }
        return value > 1.0 ? 1.0 : value;
    }
}
