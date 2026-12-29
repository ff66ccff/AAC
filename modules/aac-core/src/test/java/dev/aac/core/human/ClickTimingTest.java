package dev.aac.core.human;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ClickTimingTest {

    private static final long BASE_100MS = 100_000_000L;
    private static final long MIN_DELAY = 1_000_000L;

    @Test
    void nextDelayRespectsFloorAndJitterBand() {
        Rng rng = new Rng(42L);
        long min = Long.MAX_VALUE;
        long max = Long.MIN_VALUE;
        for (int i = 0; i < 20000; i++) {
            long delay = ClickTiming.nextDelayNanos(BASE_100MS, 0.10, rng);
            assertTrue(delay >= MIN_DELAY, "delay below 1ms: " + delay);
            min = Math.min(min, delay);
            max = Math.max(max, delay);
        }
        assertTrue(min < BASE_100MS - 0L, "jitter never went below base");
        assertTrue(max > BASE_100MS, "jitter never went above base");
        assertTrue(min >= (long) (BASE_100MS * 0.89), "delay below 90% of base: " + min);
        assertTrue(max <= BASE_100MS * 2, "delay unexpectedly large: " + max);
    }

    @Test
    void nextDelayClampsTinyBaseToAtLeastOneMillisecond() {
        Rng rng = new Rng(5L);
        for (int i = 0; i < 1000; i++) {
            assertTrue(ClickTiming.nextDelayNanos(1L, 0.5, rng) >= MIN_DELAY);
            assertTrue(ClickTiming.nextDelayNanos(0L, 0.0, rng) >= MIN_DELAY);
        }
    }

    @Test
    void burstNeverYieldsIdenticalOrTooCloseConsecutiveValues() {
        Rng rng = new Rng(1337L);
        long[] delays = ClickTiming.burst(rng, BASE_100MS, 0.15, 5000);
        assertEquals(5000, delays.length);
        for (int i = 0; i < delays.length; i++) {
            assertTrue(delays[i] >= MIN_DELAY, "delay below 1ms at " + i);
            if (i > 0) {
                assertNotEquals(delays[i - 1], delays[i], "identical consecutive delays at " + i);
                long gap = Math.abs(delays[i] - delays[i - 1]);
                assertTrue(gap >= BASE_100MS / 10, "consecutive gap below 10% of base at " + i + ": " + gap);
            }
        }
    }

    @Test
    void burstWithZeroJitterStillVariesConsecutively() {
        Rng rng = new Rng(77L);
        long[] delays = ClickTiming.burst(rng, BASE_100MS, 0.0, 500);
        for (int i = 0; i < delays.length; i++) {
            assertTrue(delays[i] >= MIN_DELAY);
            if (i > 0) {
                assertNotEquals(delays[i - 1], delays[i], "identical consecutive delays at " + i);
            }
        }
    }

    @Test
    void burstHandlesNonPositiveCount() {
        Rng rng = new Rng(1L);
        assertEquals(0, ClickTiming.burst(rng, BASE_100MS, 0.1, 0).length);
        assertEquals(0, ClickTiming.burst(rng, BASE_100MS, 0.1, -3).length);
        assertEquals(1, ClickTiming.burst(rng, BASE_100MS, 0.1, 1).length);
    }

    @Test
    void cpsDistributionMeanMatchesTargetAndIntervalsArePositive() {
        Rng rng = new Rng(2025L);
        double targetCps = 10.0;
        ClickTiming.CpsDistribution distribution = new ClickTiming.CpsDistribution(targetCps, 0.15);
        assertEquals(targetCps, distribution.mean(), 1.0e-9);

        int n = 100000;
        double totalNanos = 0.0;
        for (int i = 0; i < n; i++) {
            long interval = distribution.nextIntervalNanos(rng, targetCps, 0.15);
            assertTrue(interval >= MIN_DELAY, "interval below 1ms: " + interval);
            totalNanos += interval;
        }
        double meanSeconds = totalNanos / n / 1.0e9;
        double effectiveCps = 1.0 / meanSeconds;
        assertTrue(Math.abs(effectiveCps - targetCps) / targetCps < 0.02,
                "effective cps drifted: " + effectiveCps);
    }

    @Test
    void cpsDistributionHasVariableIntervals() {
        Rng rng = new Rng(31L);
        ClickTiming.CpsDistribution distribution = new ClickTiming.CpsDistribution(8.0, 0.2);
        long first = distribution.nextIntervalNanos(rng);
        boolean sawDifferent = false;
        for (int i = 0; i < 100; i++) {
            long next = distribution.nextIntervalNanos(rng);
            assertTrue(next >= MIN_DELAY);
            if (next != first) {
                sawDifferent = true;
            }
        }
        assertTrue(sawDifferent, "intervals were perfectly constant");
    }
}
