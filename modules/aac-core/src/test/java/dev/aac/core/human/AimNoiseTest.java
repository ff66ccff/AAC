package dev.aac.core.human;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AimNoiseTest {

    @Test
    void fractal1DIsDeterministicForSameSeedAndPosition() {
        Rng rng = new Rng(1L);
        for (int i = 0; i < 200; i++) {
            double t = i * 0.137;
            double a = AimNoise.fractal1D(rng, 4242, t, 4);
            double b = AimNoise.fractal1D(new Rng(999L), 4242, t, 4);
            assertEquals(a, b, 0.0, "noise differs for same seed at t=" + t);
        }
    }

    @Test
    void fractal1DStaysInUnitRangeAndVariesAcrossSeeds() {
        Rng rng = new Rng(2L);
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (int i = 0; i < 5000; i++) {
            double t = i * 0.011;
            double v = AimNoise.fractal1D(rng, 7, t, 3);
            assertTrue(v >= -1.0 && v <= 1.0, "noise out of range: " + v);
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        assertTrue(max - min > 0.1, "noise barely varies");
        assertEquals(0.0, AimNoise.fractal1D(rng, 7, 1.25, 0), 0.0);
        assertEquals(0.0, AimNoise.fractal1D(rng, 7, 1.25, -2), 0.0);
    }

    @Test
    void fractal1DIsContinuousBetweenNearbySamples() {
        Rng rng = new Rng(3L);
        double previous = AimNoise.fractal1D(rng, 11, 0.0, 3);
        for (int i = 1; i <= 1000; i++) {
            double current = AimNoise.fractal1D(rng, 11, i * 0.001, 3);
            assertTrue(Math.abs(current - previous) < 0.25,
                    "discontinuity between samples: " + previous + " -> " + current);
            previous = current;
        }
    }

    @Test
    void easingFunctionsHitEndpointsAndStayMonotonic() {
        for (double t = 0.0; t <= 1.0001; t += 0.01) {
            double s = AimNoise.smoothStep(2.0, 8.0, t);
            double q = AimNoise.smootherStep(2.0, 8.0, t);
            double e = AimNoise.easeOutExpo(t);
            assertTrue(s >= 2.0 && s <= 8.0);
            assertTrue(q >= 2.0 && q <= 8.0);
            assertTrue(e >= 0.0 && e <= 1.0);
        }
        assertEquals(2.0, AimNoise.smoothStep(2.0, 8.0, -1.0), 0.0);
        assertEquals(8.0, AimNoise.smoothStep(2.0, 8.0, 2.0), 0.0);
        assertEquals(2.0, AimNoise.smootherStep(2.0, 8.0, 0.0), 0.0);
        assertEquals(8.0, AimNoise.smootherStep(2.0, 8.0, 1.0), 0.0);
        assertEquals(5.0, AimNoise.smoothStep(2.0, 8.0, 0.5), 1.0e-12);
        assertEquals(5.0, AimNoise.smootherStep(2.0, 8.0, 0.5), 1.0e-12);
        assertEquals(0.0, AimNoise.easeOutExpo(0.0), 0.0);
        assertEquals(1.0, AimNoise.easeOutExpo(1.0), 0.0);
        assertEquals(1.0, AimNoise.easeOutExpo(5.0), 0.0);
    }

    @Test
    void humanResponseDelayStaysWithinSpreadAndIsNonNegative() {
        Rng rng = new Rng(55L);
        for (int i = 0; i < 10000; i++) {
            double delay = AimNoise.humanResponseDelaySeconds(rng, 0.18, 0.05);
            assertTrue(delay >= 0.0, "negative delay: " + delay);
            assertTrue(delay >= 0.1299999 && delay <= 0.2300001, "delay outside spread: " + delay);
        }
        double clipped = AimNoise.humanResponseDelaySeconds(rng, 0.02, 0.10);
        assertTrue(clipped >= 0.0 && clipped <= 0.12 + 1.0e-9);
        assertEquals(0.15, AimNoise.humanResponseDelaySeconds(rng, 0.15, 0.0), 0.0);
        assertEquals(0.0, AimNoise.humanResponseDelaySeconds(rng, 0.0, 0.0), 0.0);
        for (int i = 0; i < 1000; i++) {
            double delay = AimNoise.humanResponseDelaySeconds(rng, 0.04, 0.12);
            assertTrue(delay >= 0.0 && delay <= 0.16 + 1.0e-9, "delay out of range: " + delay);
        }
    }

    @Test
    void pitchWeightedErrorSuppressesYawOnLargePitchError() {
        Rng rng = new Rng(6L);
        assertEquals(1.0, AimNoise.pitchWeightedError(rng, 0.5, 30.0), 0.0);
        assertEquals(0.6, AimNoise.pitchWeightedError(rng, 10.0, 30.0), 1.0e-12);
        assertEquals(0.6, AimNoise.pitchWeightedError(rng, 10.0, 90.0), 1.0e-12);
        assertEquals(1.0, AimNoise.pitchWeightedError(rng, 10.0, 0.0), 1.0e-12);
        double mid = AimNoise.pitchWeightedError(rng, 10.0, 15.0);
        assertEquals(0.8, mid, 1.0e-12);
        assertTrue(mid >= 0.6 && mid <= 1.0);
        for (double pitch = 0.0; pitch <= 60.0; pitch += 1.0) {
            double factor = AimNoise.pitchWeightedError(rng, 20.0, pitch);
            assertTrue(factor >= 0.6 && factor <= 1.0, "factor out of range: " + factor);
        }
    }
}
