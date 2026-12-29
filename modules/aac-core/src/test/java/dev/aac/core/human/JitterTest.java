package dev.aac.core.human;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class JitterTest {

    @Test
    void gaussianJitterStaysWithinMaxAbs() {
        Rng rng = new Rng(17L);
        for (int i = 0; i < 10000; i++) {
            double v = Jitter.gaussianJitter(rng, 2.0, 3.0);
            assertTrue(v >= -3.0 && v <= 3.0, "jitter outside maxAbs: " + v);
        }
        assertEquals(0.0, Jitter.gaussianJitter(rng, 2.0, 0.0), 0.0);
        assertEquals(0.0, Jitter.gaussianJitter(rng, 0.0, 3.0), 0.0);
    }

    @Test
    void randomSignOnlyReturnsPlusOrMinusOne() {
        Rng rng = new Rng(23L);
        int plus = 0;
        int minus = 0;
        for (int i = 0; i < 10000; i++) {
            double sign = Jitter.randomSign(rng);
            assertTrue(sign == 1.0 || sign == -1.0, "unexpected sign: " + sign);
            if (sign > 0.0) {
                plus++;
            } else {
                minus++;
            }
        }
        assertTrue(plus > 4500 && minus > 4500, "sign distribution skewed: " + plus + "/" + minus);
    }

    @Test
    void wrapDegreesProducesHalfOpenRange() {
        assertEquals(0.0, Jitter.wrapDegrees(0.0), 0.0);
        assertEquals(0.0, Jitter.wrapDegrees(360.0), 0.0);
        assertEquals(170.0, Jitter.wrapDegrees(170.0), 0.0);
        assertEquals(-180.0, Jitter.wrapDegrees(180.0), 0.0);
        assertEquals(-180.0, Jitter.wrapDegrees(-180.0), 0.0);
        assertEquals(170.0, Jitter.wrapDegrees(-190.0), 0.0);
        assertEquals(-170.0, Jitter.wrapDegrees(190.0), 0.0);
        Rng rng = new Rng(5L);
        for (int i = 0; i < 10000; i++) {
            double deg = rng.range(-10000.0, 10000.0);
            double wrapped = Jitter.wrapDegrees(deg);
            assertTrue(wrapped >= -180.0 && wrapped < 180.0, "wrapped out of range: " + wrapped);
        }
    }

    @Test
    void wrapAngleDifferenceReturnsShortestSignedDelta() {
        assertEquals(-20.0, Jitter.wrapAngleDifference(-170.0, 170.0), 1.0e-12);
        assertEquals(20.0, Jitter.wrapAngleDifference(170.0, -170.0), 1.0e-12);
        assertEquals(0.0, Jitter.wrapAngleDifference(45.0, 45.0), 0.0);
        assertEquals(-180.0, Jitter.wrapAngleDifference(0.0, 180.0), 0.0);
        assertEquals(90.0, Jitter.wrapAngleDifference(0.0, 90.0), 0.0);
        assertEquals(-90.0, Jitter.wrapAngleDifference(0.0, 270.0), 0.0);
        Rng rng = new Rng(29L);
        for (int i = 0; i < 5000; i++) {
            double from = rng.range(-720.0, 720.0);
            double to = rng.range(-720.0, 720.0);
            double delta = Jitter.wrapAngleDifference(from, to);
            assertTrue(delta >= -180.0 && delta < 180.0, "delta out of range: " + delta);
            assertEquals(0.0, Jitter.wrapDegrees(from + delta - to), 1.0e-9);
        }
    }

    @Test
    void clampBoundsValues() {
        assertEquals(2.0, Jitter.clamp(1.0, 2.0, 4.0), 0.0);
        assertEquals(4.0, Jitter.clamp(5.0, 2.0, 4.0), 0.0);
        assertEquals(3.0, Jitter.clamp(3.0, 2.0, 4.0), 0.0);
    }
}
