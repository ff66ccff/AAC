package dev.aac.core.human;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StrafeMathTest {

    @Test
    void zeroInputKeepsOnlyFrictionDecay() {
        double[] result = StrafeMath.accelerate(1.2, -0.8, 0.0, 0.0, 35.0f, 0.91, 0.02);
        assertEquals(1.092, result[0], 1.0e-12);
        assertEquals(-0.728, result[1], 1.0e-12);
    }

    @Test
    void yawZeroForwardPointsAlongPositiveZ() {
        double[] result = StrafeMath.accelerate(0.0, 0.0, 1.0, 0.0, 0.0f, 0.91, 0.02);
        assertEquals(0.0, result[0], 1.0e-12);
        assertEquals(0.02, result[1], 1.0e-12);
    }

    @Test
    void yawNinetyForwardPointsAlongNegativeX() {
        double[] result = StrafeMath.accelerate(0.0, 0.0, 1.0, 0.0, 90.0f, 0.91, 0.02);
        assertEquals(-0.02, result[0], 1.0e-12);
        assertEquals(0.0, result[1], 1.0e-12);
    }

    @Test
    void diagonalInputIsNormalized() {
        double[] result = StrafeMath.accelerate(0.0, 0.0, 1.0, 1.0, 0.0f, 0.91, 0.02);
        assertEquals(0.02 / Math.sqrt(2.0), result[0], 1.0e-12);
        assertEquals(0.02 / Math.sqrt(2.0), result[1], 1.0e-12);
    }

    @Test
    void airAccelerationCapsHorizontalSpeed() {
        double[] result = StrafeMath.airAccelerate(1.0, 0.0, 0.0, 0.0, 0.0f, 0.5);
        assertEquals(0.5, result[0], 1.0e-12);
        assertEquals(0.0, result[1], 1.0e-12);
    }
}
