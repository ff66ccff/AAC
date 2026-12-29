package dev.aac.core.human;

/**
 * Smooth, band-limited aim noise and easing helpers used by Aim Assist.
 *
 * <p>Raw per-tick random offsets look jittery; humans move the crosshair in smooth
 * low-frequency waves with small high-frequency detail. {@link #fractal1D} builds
 * such a signal from octaves of smoothstep-interpolated value noise.</p>
 */
public final class AimNoise {

    private AimNoise() {
    }

    /**
     * Evaluates 1D fractal value noise in {@code [-1, 1]}. Deterministic for a
     * given {@code seed} and {@code t}: each octave doubles the frequency and
     * halves the amplitude, and the sum is normalized by the amplitude sum.
     *
     * @param rng     accepted for API symmetry and intentionally not consumed
     * @param seed    integer seed selecting the lattice values
     * @param t       sample position
     * @param octaves number of octaves (&lt;= 0 yields 0)
     * @return noise value in {@code [-1, 1]}
     */
    public static double fractal1D(Rng rng, int seed, double t, int octaves) {
        if (octaves <= 0) {
            return 0.0;
        }
        int count = Math.min(octaves, 16);
        double sum = 0.0;
        double amplitude = 1.0;
        double amplitudeSum = 0.0;
        double frequency = 1.0;
        for (int o = 0; o < count; o++) {
            double x = t * frequency;
            int cell = (int) Math.floor(x);
            double frac = x - cell;
            double a = lattice(seed, o, cell);
            double b = lattice(seed, o, cell + 1);
            double fade = frac * frac * (3.0 - 2.0 * frac);
            sum += amplitude * (a + (b - a) * fade);
            amplitudeSum += amplitude;
            amplitude *= 0.5;
            frequency *= 2.0;
        }
        return clamp(sum / amplitudeSum, -1.0, 1.0);
    }

    /**
     * Ease-in-out cubic interpolation from {@code from} to {@code to}.
     *
     * @param from start value at {@code t <= 0}
     * @param to   end value at {@code t >= 1}
     * @param t    progress, clamped to {@code [0, 1]}
     * @return interpolated value
     */
    public static double smoothStep(double from, double to, double t) {
        double u = clamp(t, 0.0, 1.0);
        double eased = u * u * (3.0 - 2.0 * u);
        return from + (to - from) * eased;
    }

    /**
     * Ease-in-out quintic interpolation from {@code from} to {@code to}, with zero
     * first and second derivatives at both ends.
     *
     * @param from start value at {@code t <= 0}
     * @param to   end value at {@code t >= 1}
     * @param t    progress, clamped to {@code [0, 1]}
     * @return interpolated value
     */
    public static double smootherStep(double from, double to, double t) {
        double u = clamp(t, 0.0, 1.0);
        double eased = u * u * u * (u * (u * 6.0 - 15.0) + 10.0);
        return from + (to - from) * eased;
    }

    /**
     * Ease-out exponential: fast start that decelerates into the destination.
     *
     * @param t progress, clamped to {@code [0, 1]}
     * @return eased value in {@code [0, 1]}
     */
    public static double easeOutExpo(double t) {
        double u = clamp(t, 0.0, 1.0);
        if (u >= 1.0) {
            return 1.0;
        }
        return 1.0 - Math.pow(2.0, -10.0 * u);
    }

    /**
     * Returns a reaction delay around {@code baseSeconds} with truncated Gaussian
     * jitter bounded to {@code +/- spreadSeconds}, never negative. The Gaussian uses
     * sigma {@code spreadSeconds / 2}, so the bounds cover about two standard deviations.
     *
     * @param rng           random source
     * @param baseSeconds   nominal delay in seconds
     * @param spreadSeconds maximum absolute jitter in seconds
     * @return delay in seconds, at least 0
     */
    public static double humanResponseDelaySeconds(Rng rng, double baseSeconds, double spreadSeconds) {
        double base = Math.max(0.0, baseSeconds);
        double spread = Math.max(0.0, spreadSeconds);
        if (spread <= 0.0) {
            return base;
        }
        double sample = rng.truncatedGaussian(base, spread * 0.5, base - spread, base + spread);
        return Math.max(0.0, sample);
    }

    /**
     * Returns a yaw correction factor that suppresses yaw tracking while a large
     * pitch error is being corrected, mimicking one-axis-at-a-time hand motion.
     * For {@code |yawError| <= 0.5} degrees the factor is 1; otherwise it is
     * {@code 1 - 0.4 * min(1, |pitchError| / 30)}, always in {@code [0.6, 1.0]}.
     *
     * @param rng        random source (unused, kept for API symmetry)
     * @param yawError   remaining yaw error in degrees
     * @param pitchError remaining pitch error in degrees
     * @return yaw scaling factor in {@code [0.6, 1.0]}
     */
    public static double pitchWeightedError(Rng rng, double yawError, double pitchError) {
        if (Math.abs(yawError) <= 0.5) {
            return 1.0;
        }
        double suppression = 0.4 * Math.min(1.0, Math.abs(pitchError) / 30.0);
        return clamp(1.0 - suppression, 0.6, 1.0);
    }

    private static double lattice(int seed, int octave, int cell) {
        long h = (long) seed * 0x9E3779B97F4A7C15L
                + (long) (octave + 1) * 0xBF58476D1CE4E5B9L
                + (long) cell * 0x94D049BB133111EBL;
        h ^= (h >>> 30);
        h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 27);
        h *= 0x94D049BB133111EBL;
        h ^= (h >>> 31);
        return ((h >>> 11) * 0x1.0p-53) * 2.0 - 1.0;
    }

    private static double clamp(double v, double lo, double hi) {
        if (v < lo) {
            return lo;
        }
        return v > hi ? hi : v;
    }
}
