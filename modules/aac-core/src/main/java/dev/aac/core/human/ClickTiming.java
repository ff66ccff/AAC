package dev.aac.core.human;

/**
 * Human-like click interval models for the Auto Clicker.
 *
 * <p>Anti-cheat autoclicker checks look for constant intervals, strong periodicity
 * and unnatural CPS spikes. A plain uniform jitter defeats exact periodicity but has
 * a flat distribution, so this model adds a rare right-skewed "micro-pause" on top
 * of bounded uniform jitter. {@link CpsDistribution} compensates the mean of that
 * micro-pause so the long-run click rate still equals the requested CPS.</p>
 */
public final class ClickTiming {

    /** Minimum delay returned by any generator, in nanoseconds (1 ms). */
    public static final long MIN_DELAY_NANOS = 1_000_000L;

    /** Probability that an interval receives an extra micro-pause. */
    private static final double PAUSE_PROBABILITY = 0.15;

    /** Typical micro-pause magnitude as a fraction of the base interval. */
    private static final double PAUSE_SCALE = 0.10;

    /** Minimum separation between consecutive burst delays as a fraction of base. */
    private static final double MIN_BURST_SEPARATION = 0.10;

    private static final int MAX_REDRAW_ATTEMPTS = 32;

    private ClickTiming() {
    }

    /**
     * Generates one human-like click delay: the base delay plus uniform jitter in
     * {@code +/- jitterPercent * base}, and with 15% probability an extra pause in
     * {@code [0.5, 1.5] * base * 0.1}.
     *
     * @param baseDelayNanos nominal delay in nanoseconds (clamped to at least 1 ms)
     * @param jitterPercent  uniform jitter as a fraction of the base (0.12 means +/-12%)
     * @param rng            random source
     * @return a delay in nanoseconds, never below 1 ms
     */
    public static long nextDelayNanos(long baseDelayNanos, double jitterPercent, Rng rng) {
        long base = Math.max(MIN_DELAY_NANOS, baseDelayNanos);
        double jitter = clampJitter(jitterPercent);
        long delay = base;
        if (jitter > 0.0) {
            double offset = rng.range(-1.0, 1.0) * jitter * base;
            delay = base + Math.round(offset);
        }
        if (rng.chance(PAUSE_PROBABILITY)) {
            delay += Math.round(base * rng.range(0.5, 1.5) * PAUSE_SCALE);
        }
        return Math.max(MIN_DELAY_NANOS, delay);
    }

    /**
     * Generates a burst of click delays. No two consecutive values are identical,
     * and when {@code jitterPercent > 0} consecutive values are at least 10% of the
     * base delay apart (or a tiny 1 ms epsilon when jitter is zero).
     *
     * @param rng            random source
     * @param baseDelayNanos nominal delay in nanoseconds (clamped to at least 1 ms)
     * @param jitterPercent  uniform jitter as a fraction of the base
     * @param count          number of delays (non-positive yields an empty array)
     * @return array of {@code max(0, count)} delays in nanoseconds
     */
    public static long[] burst(Rng rng, long baseDelayNanos, double jitterPercent, int count) {
        if (count <= 0) {
            return new long[0];
        }
        long base = Math.max(MIN_DELAY_NANOS, baseDelayNanos);
        double jitter = clampJitter(jitterPercent);
        long minGap = jitter > 0.0
                ? Math.max(1L, (long) Math.ceil(base * MIN_BURST_SEPARATION))
                : MIN_DELAY_NANOS;
        long[] delays = new long[count];
        long previous = 0L;
        for (int i = 0; i < count; i++) {
            long candidate = nextDelayNanos(base, jitterPercent, rng);
            if (i > 0) {
                int attempts = 0;
                while (Math.abs(candidate - previous) < minGap && attempts < MAX_REDRAW_ATTEMPTS) {
                    candidate = nextDelayNanos(base, jitterPercent, rng);
                    attempts++;
                }
                if (Math.abs(candidate - previous) < minGap) {
                    candidate = previous + minGap + MIN_DELAY_NANOS;
                }
            }
            delays[i] = Math.max(MIN_DELAY_NANOS, candidate);
            previous = delays[i];
        }
        return delays;
    }

    private static double clampJitter(double jitterPercent) {
        if (Double.isNaN(jitterPercent) || jitterPercent <= 0.0) {
            return 0.0;
        }
        return Math.min(0.9, jitterPercent);
    }

    /**
     * Interval distribution parameterized by a target clicks-per-second rate.
     *
     * <p>Math: let {@code m = 1e9 / targetCps} be the mean interval in nanoseconds,
     * {@code j} the clamped jitter fraction and {@code p = 0.15}. Each sample is
     * {@code m * (1 + u + s)} where {@code u ~ Uniform(-j, j)} and the skew term
     * {@code s} is {@code Uniform(0.5, 1.5) * 0.1 - 0.015} with probability
     * {@code p}, otherwise {@code -0.015}. Since
     * {@code E[s] = 0.15 * 0.1 - 0.015 = 0}, the expected interval is exactly
     * {@code m}; the right tail comes from the occasional pause, and
     * {@link #mean()} reports {@code targetCps} clicks per second. Results are
     * clamped to at least 1 ms.</p>
     */
    public static final class CpsDistribution {

        private static final double PAUSE_COMPENSATION = PAUSE_PROBABILITY * PAUSE_SCALE;

        private final double targetCps;
        private final double jitterPercent;

        /**
         * Creates a distribution.
         *
         * @param targetCps     desired clicks per second (clamped to a positive value)
         * @param jitterPercent uniform jitter fraction of the mean interval
         */
        public CpsDistribution(double targetCps, double jitterPercent) {
            this.targetCps = sanitizeCps(targetCps);
            this.jitterPercent = clampJitter(jitterPercent);
        }

        /**
         * Generates the next interval using this instance's configured target and jitter.
         *
         * @param rng random source
         * @return interval in nanoseconds, at least 1 ms
         */
        public long nextIntervalNanos(Rng rng) {
            return nextIntervalNanos(rng, targetCps, jitterPercent);
        }

        /**
         * Generates the next interval for an explicit target CPS and jitter.
         *
         * @param rng           random source
         * @param targetCps     desired clicks per second
         * @param jitterPercent uniform jitter fraction of the mean interval
         * @return interval in nanoseconds, at least 1 ms
         */
        public long nextIntervalNanos(Rng rng, double targetCps, double jitterPercent) {
            double cps = sanitizeCps(targetCps);
            double jitter = clampJitter(jitterPercent);
            double meanInterval = 1.0e9 / cps;
            double uniform = rng.range(-1.0, 1.0) * jitter;
            double skew;
            if (rng.chance(PAUSE_PROBABILITY)) {
                skew = rng.range(0.5, 1.5) * PAUSE_SCALE - PAUSE_COMPENSATION;
            } else {
                skew = -PAUSE_COMPENSATION;
            }
            double multiplier = Math.max(0.05, 1.0 + uniform + skew);
            return Math.max(MIN_DELAY_NANOS, (long) (meanInterval * multiplier));
        }

        /**
         * Returns the long-run mean click rate in clicks per second.
         *
         * @return the configured target CPS
         */
        public double mean() {
            return targetCps;
        }

        private static double sanitizeCps(double cps) {
            if (Double.isNaN(cps) || cps <= 0.0) {
                return 1.0;
            }
            return Math.min(cps, 1000.0);
        }
    }
}
