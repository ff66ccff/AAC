package dev.aac.core.human;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RngTest {

    @Test
    void sameSeedProducesSameSequence() {
        Rng a = new Rng(12345L);
        Rng b = new Rng(12345L);
        for (int i = 0; i < 100; i++) {
            assertEquals(a.nextDouble(), b.nextDouble(), 0.0);
        }
    }

    @Test
    void rangeAndRangeIntStayWithinBounds() {
        Rng rng = new Rng(7L);
        for (int i = 0; i < 10000; i++) {
            double d = rng.range(-2.5, 3.5);
            assertTrue(d >= -2.5 && d < 3.5, "double out of range: " + d);
            int n = rng.rangeInt(-5, 5);
            assertTrue(n >= -5 && n <= 5, "int out of range: " + n);
            long l = rng.nextLong(10L);
            assertTrue(l >= 0L && l < 10L, "long out of range: " + l);
            float f = rng.nextFloat();
            assertTrue(f >= 0.0f && f < 1.0f, "float out of range: " + f);
        }
    }

    @Test
    void trivialArgumentsAreHandledGracefully() {
        Rng rng = new Rng(1L);
        assertEquals(4, rng.rangeInt(4, 4));
        assertEquals(4, rng.rangeInt(4, 1));
        assertEquals(0L, rng.nextLong(0L));
        assertEquals(0L, rng.nextLong(-5L));
        assertEquals(2.5, rng.range(2.5, 2.5), 0.0);
        assertEquals(2.5, rng.range(2.5, 1.0), 0.0);
    }

    @Test
    void truncatedGaussianStaysInBoundsAcrossManySamples() {
        Rng rng = new Rng(99L);
        for (int i = 0; i < 10000; i++) {
            double v = rng.truncatedGaussian(5.0, 2.0, 4.0, 6.0);
            assertTrue(v >= 4.0 && v <= 6.0, "sample outside bounds: " + v);
        }
    }

    @Test
    void truncatedGaussianHasSaneMeanAndSpread() {
        Rng rng = new Rng(2024L);
        double sum = 0.0;
        int n = 20000;
        for (int i = 0; i < n; i++) {
            double v = rng.truncatedGaussian(10.0, 1.0, 8.0, 12.0);
            assertTrue(v >= 8.0 && v <= 12.0);
            sum += v;
        }
        double mean = sum / n;
        assertTrue(Math.abs(mean - 10.0) < 0.08, "mean drifted: " + mean);
    }

    @Test
    void truncatedGaussianNonPositiveSdClampsMean() {
        Rng rng = new Rng(3L);
        assertEquals(6.0, rng.truncatedGaussian(6.0, 0.0, 0.0, 10.0), 0.0);
        assertEquals(0.0, rng.truncatedGaussian(-3.0, 1.0, 0.0, 10.0), 0.0);
    }

    @Test
    void chanceHonoursExtremes() {
        Rng rng = new Rng(11L);
        for (int i = 0; i < 1000; i++) {
            assertFalse(rng.chance(0.0));
            assertFalse(rng.chance(-1.0));
            assertTrue(rng.chance(1.0));
            assertTrue(rng.chance(2.0));
        }
        int hits = 0;
        for (int i = 0; i < 20000; i++) {
            if (rng.chance(0.3)) {
                hits++;
            }
        }
        double rate = hits / 20000.0;
        assertTrue(Math.abs(rate - 0.3) < 0.02, "unexpected chance rate: " + rate);
    }

    @Test
    void noArgConstructorWorks() {
        Rng rng = new Rng();
        double v = rng.nextDouble();
        assertTrue(v >= 0.0 && v < 1.0);
    }
}
