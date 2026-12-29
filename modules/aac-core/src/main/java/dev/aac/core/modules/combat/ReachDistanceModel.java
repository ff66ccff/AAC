package dev.aac.core.modules.combat;

/** Provides geometry and reach calculations for combat targeting. */
public final class ReachDistanceModel {
    private ReachDistanceModel() {
    }

    /** Returns the three-dimensional Euclidean distance, or NaN for non-finite coordinates. */
    public static double distance(double x1, double y1, double z1,
                                  double x2, double y2, double z2) {
        if (!finite(x1) || !finite(y1) || !finite(z1)
                || !finite(x2) || !finite(y2) || !finite(z2)) {
            return Double.NaN;
        }
        return Math.sqrt(square(x2 - x1) + square(y2 - y1) + square(z2 - z1));
    }

    /** Returns the distance from an eye point to the nearest point on a target box. */
    public static double eyeToTarget(double eyeX, double eyeY, double eyeZ,
                                     double targetX, double targetY, double targetZ,
                                     double targetWidth, double targetHeight) {
        if (!finite(eyeX) || !finite(eyeY) || !finite(eyeZ)
                || !finite(targetX) || !finite(targetY) || !finite(targetZ)
                || !finite(targetWidth) || !finite(targetHeight)) {
            return Double.NaN;
        }
        double width = Math.max(0.0, targetWidth);
        double height = Math.max(0.0, targetHeight);
        double halfWidth = width / 2.0;
        double closestX = clamp(eyeX, targetX - halfWidth, targetX + halfWidth);
        double closestY = clamp(eyeY, targetY, targetY + height);
        double closestZ = clamp(eyeZ, targetZ - halfWidth, targetZ + halfWidth);
        return distance(eyeX, eyeY, eyeZ, closestX, closestY, closestZ);
    }

    /** Returns whether a non-negative distance is within a positive reach. */
    public static boolean inReach(double distance, double reach) {
        return !(reach <= 0.0) && !(Double.isNaN(distance) || distance < 0.0)
                && distance <= reach;
    }

    /** Clamps base reach and bonus reach, keeping the effective value at most 8.0. */
    public static double effectiveReach(double baseReach, double extra) {
        if (Double.isNaN(baseReach) || Double.isNaN(extra)) {
            return Double.NaN;
        }
        double base = clamp(baseReach, 1.5, 8.0);
        double bonus = clamp(extra, 0.0, 3.0);
        return Math.min(8.0, base + bonus);
    }

    /** Applies unit-slope linear falloff after the start, bounded by the minimum reach. */
    public static double scaleByDistance(double baseReach, double distance,
                                         double falloffStart, double minReach) {
        if (Double.isNaN(baseReach) || Double.isNaN(distance)
                || Double.isNaN(falloffStart) || Double.isNaN(minReach)) {
            return Double.NaN;
        }
        double base = clamp(baseReach, 1.5, 8.0);
        double minimum = clamp(minReach, 1.5, base);
        if (distance <= falloffStart) {
            return base;
        }
        return Math.max(minimum, base - (distance - falloffStart));
    }

    private static double square(double value) {
        return value * value;
    }

    private static boolean finite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
