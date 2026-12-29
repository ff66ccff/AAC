package dev.aac.core.human;

/** Utility methods for working with yaw and pitch angles. */
public final class RotationUtil {

    private RotationUtil() {
    }

    /** Wraps a yaw angle into the interval {@code (-180, 180]}. */
    public static float wrapYaw(float yaw) {
        return wrapYawDelta(yaw);
    }

    /** Wraps an angular difference into the interval {@code (-180, 180]}. */
    public static float wrapYawDelta(float delta) {
        float wrapped = delta % 360.0f;
        if (wrapped <= -180.0f) {
            wrapped += 360.0f;
        } else if (wrapped > 180.0f) {
            wrapped -= 360.0f;
        }
        return wrapped;
    }

    /** Clamps pitch to the interval {@code [-90, 90]}. */
    public static float clampPitch(float pitch) {
        return Math.max(-90.0f, Math.min(90.0f, pitch));
    }

    /** Calculates the Minecraft yaw from one horizontal position to another. */
    public static float yawForPosition(double fromX, double fromZ, double toX, double toZ) {
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        return wrapYaw((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
    }

    /** Calculates the Minecraft pitch from one vertical position to another. */
    public static float pitchForPosition(double fromY, double toY, double horizontal) {
        double dy = toY - fromY;
        return clampPitch((float) -Math.toDegrees(Math.atan2(dy, horizontal)));
    }

    /** Returns the greatest common divisor of the rounded angles. */
    public static int angleGcd(float a, float b) {
        long gcd = gcd(Math.round(a), Math.round(b));
        return (int) Math.abs(gcd);
    }

    /** Returns the shortest signed change from {@code from} to {@code to}. */
    public static float shortestDelta(float from, float to) {
        return wrapYawDelta(to - from);
    }

    private static long gcd(long a, long b) {
        a = Math.abs(a);
        b = Math.abs(b);
        while (b != 0L) {
            long remainder = a % b;
            a = b;
            b = remainder;
        }
        return a;
    }
}
