package dev.aac.core.human;

import java.util.SplittableRandom;

/**
 * Seedable, thread-safe random source for the humanization layer.
 *
 * <p>A single {@link SplittableRandom} is guarded by the instance monitor because
 * the Gaussian generator caches a spare Box-Muller sample; deterministic sequences
 * are produced for a fixed seed.</p>
 */
public final class Rng {

    private static final double TWO_PI = Math.PI * 2.0;
    private static final int TRUNCATED_GAUSSIAN_ATTEMPTS = 64;

    private final SplittableRandom random;
    private boolean hasSpareGaussian;
    private double spareGaussian;

    /**
     * Creates a generator with a fixed seed. Two instances with the same seed
     * produce identical sequences.
     *
     * @param seed the seed
     */
    public Rng(long seed) {
        this.random = new SplittableRandom(seed);
    }

    /**
     * Creates a generator seeded from the system timer.
     */
    public Rng() {
        this(System.nanoTime());
    }

    /**
     * Returns a uniform double in {@code [0, 1)}.
     *
     * @return a uniform value in {@code [0, 1)}
     */
    public double nextDouble() {
        synchronized (this) {
            return random.nextDouble();
        }
    }

    /**
     * Samples a uniform double in {@code [0, 1)} and converts it to a float.
     *
     * @return the rounded sample, which can be {@code 1.0f}
     */
    public float nextFloat() {
        synchronized (this) {
            return (float) random.nextDouble();
        }
    }

    /**
     * Returns a uniform long in {@code [0, bound)}.
     *
     * @param bound exclusive upper bound; non-positive values yield {@code 0}
     * @return a uniform long in {@code [0, bound)}, or {@code 0} if {@code bound <= 0}
     */
    public long nextLong(long bound) {
        if (bound <= 0L) {
            return 0L;
        }
        synchronized (this) {
            return random.nextLong(bound);
        }
    }

    /**
     * Returns a uniform double in {@code [min, max)}. If {@code max <= min}, the
     * lower bound is returned.
     *
     * @param min lower bound (inclusive)
     * @param max upper bound (exclusive)
     * @return a uniform value in {@code [min, max)}
     */
    public double range(double min, double max) {
        if (!(max > min)) {
            return min;
        }
        return min + nextDouble() * (max - min);
    }

    /**
     * Returns a uniform integer in {@code [min, max]} (both bounds inclusive).
     * If {@code max <= min}, the lower bound is returned.
     *
     * @param min lower bound (inclusive)
     * @param max upper bound (inclusive)
     * @return a uniform integer in {@code [min, max]}
     */
    public int rangeInt(int min, int max) {
        if (max <= min) {
            return min;
        }
        long span = (long) max - (long) min + 1L;
        synchronized (this) {
            return (int) (min + random.nextLong(span));
        }
    }

    /**
     * Returns a standard normal sample (mean 0, standard deviation 1) via the
     * Box-Muller transform with a cached spare value.
     *
     * @return a standard normal sample
     */
    public double gaussian() {
        synchronized (this) {
            if (hasSpareGaussian) {
                hasSpareGaussian = false;
                return spareGaussian;
            }
            double u1 = random.nextDouble();
            if (u1 < 1.0e-12) {
                u1 = 1.0e-12;
            }
            double u2 = random.nextDouble();
            double radius = Math.sqrt(-2.0 * Math.log(u1));
            double angle = TWO_PI * u2;
            spareGaussian = radius * Math.sin(angle);
            hasSpareGaussian = true;
            return radius * Math.cos(angle);
        }
    }

    /**
     * Samples a Gaussian clipped to {@code [min, max]} by rejection sampling.
     * After a bounded attempt count the mean (clamped to the bounds) is returned,
     * so the method always terminates and always honours the bounds.
     *
     * @param mean distribution mean
     * @param sd   distribution standard deviation (non-positive disables spread)
     * @param min  lower bound (inclusive)
     * @param max  upper bound (inclusive)
     * @return a value in {@code [min, max]}
     */
    public double truncatedGaussian(double mean, double sd, double min, double max) {
        if (max < min) {
            double tmp = min;
            min = max;
            max = tmp;
        }
        if (max - min <= 1.0e-12) {
            return min;
        }
        if (!(sd > 0.0)) {
            return clamp(mean, min, max);
        }
        for (int attempt = 0; attempt < TRUNCATED_GAUSSIAN_ATTEMPTS; attempt++) {
            double value = mean + gaussian() * sd;
            if (value >= min && value <= max) {
                return value;
            }
        }
        return clamp(mean, min, max);
    }

    /**
     * Returns {@code true} with the given probability. Values at or below zero
     * always fail; values at or above one always succeed.
     *
     * @param probability success probability
     * @return {@code true} if the Bernoulli trial succeeds
     */
    public boolean chance(double probability) {
        if (!(probability > 0.0)) {
            return false;
        }
        if (probability >= 1.0) {
            return true;
        }
        return nextDouble() < probability;
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }
}
