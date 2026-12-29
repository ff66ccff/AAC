package dev.aac.core.human;

/**
 * Small numeric helpers shared by the humanization classes: Gaussian jitter, sign,
 * degree wrapping and clamping.
 */
public final class Jitter {
    private Jitter() {}

    /** Truncated Gaussian jitter with standard deviation {@code sigma}, clamped to +/- maxAbs. */
    public static double gaussianJitter(Rng rng, double sigma, double maxAbs) {
        if (sigma <= 0.0 || maxAbs <= 0.0) return 0.0;
        return rng.truncatedGaussian(0.0, sigma, -maxAbs, maxAbs);
    }

    /** Either -1.0 or +1.0 with equal probability. */
    public static double randomSign(Rng rng) {
        return rng.chance(0.5) ? 1.0 : -1.0;
    }

    /** Wraps an angle in degrees into [-180, 180). */
    public static double wrapDegrees(double deg) {
        double d = deg % 360.0;
        if (d >= 180.0) d -= 360.0;
        if (d < -180.0) d += 360.0;
        return d;
    }

    /** Signed shortest rotation from {@code from} to {@code to}, in [-180, 180). */
    public static double wrapAngleDifference(double from, double to) {
        return wrapDegrees(to - from);
    }

    public static double clamp(double v, double min, double max) {
        return v < min ? min : (v > max ? max : v);
    }

    public static float clamp(float v, float min, float max) {
        return v < min ? min : (v > max ? max : v);
    }
}
