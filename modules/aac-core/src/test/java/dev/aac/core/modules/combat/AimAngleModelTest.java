package dev.aac.core.modules.combat;

import dev.aac.core.modules.render.AngleMathModel;
import dev.aac.core.modules.render.LookVectorModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AimAngleModelTest {
    private static final double EPS = 1.0e-9;

    @Test
    void computesCardinalYawAndVerticalPitch() {
        assertAngles(0.0, 0.0, 0.0, 0.0, 1.0);
        assertAngles(-90.0, 0.0, 1.0, 0.0, 0.0);
        assertAngles(90.0, 0.0, -1.0, 0.0, 0.0);
        assertAngles(-180.0, 0.0, 0.0, 0.0, -1.0);
        assertAngles(0.0, -90.0, 0.0, 1.0, 0.0);
        assertAngles(0.0, 90.0, 0.0, -1.0, 0.0);
    }

    @Test
    void zeroDistanceReturnsZeroAngles() {
        double[] angles = AimAngleModel.anglesTo(2.0, -3.0, 5.0, 2.0, -3.0, 5.0);
        assertEquals(0.0, angles[0], EPS);
        assertEquals(0.0, angles[1], EPS);
    }

    @Test
    void anglesInvertLookVectorForRepresentativeDirections() {
        assertInverse(0.0, 0.0);
        assertInverse(90.0, 0.0);
        assertInverse(-135.0, 27.0);
        assertInverse(179.0, -63.0);
        assertInverse(-42.0, 90.0);
        assertInverse(123.0, -90.0);
    }

    @Test
    void angleToReturnsZeroAndOneEightyForSameAndOppositeDirections() {
        assertEquals(0.0, AimAngleModel.angleTo(35.0, -20.0, 395.0, -20.0), EPS);
        assertEquals(180.0, AimAngleModel.angleTo(0.0, 0.0, 180.0, 0.0), EPS);
        assertEquals(180.0, AimAngleModel.angleTo(15.0, -90.0, -120.0, 90.0), EPS);
    }

    @Test
    void fovUsesHalfAngleAndHandlesLimits() {
        assertFalse(AimAngleModel.inFov(0.0, 0.0, 0.0, 0.0, 0.0));
        assertFalse(AimAngleModel.inFov(0.0, 0.0, 10.0, 0.0, -1.0));
        assertTrue(AimAngleModel.inFov(0.0, 0.0, 45.0, 0.0, 90.0));
        assertFalse(AimAngleModel.inFov(0.0, 0.0, 45.01, 0.0, 90.0));
        assertTrue(AimAngleModel.inFov(0.0, 0.0, 180.0, 0.0, 360.0));
        assertTrue(AimAngleModel.inFov(0.0, 0.0, 180.0, 0.0, 400.0));
        assertTrue(AimAngleModel.inFov(0.0, 0.0, 90.0, 0.0, 180.0));
        assertFalse(AimAngleModel.inFov(0.0, 0.0, 180.0, 0.0, 180.0));
    }

    private static void assertInverse(double yaw, double pitch) {
        double[] direction = LookVectorModel.look((float) yaw, (float) pitch);
        double[] angles = AimAngleModel.anglesTo(0.0, 0.0, 0.0,
                direction[0], direction[1], direction[2]);
        double[] reconstructed = LookVectorModel.look((float) angles[0], (float) angles[1]);
        assertEquals(direction[0], reconstructed[0], EPS);
        assertEquals(direction[1], reconstructed[1], EPS);
        assertEquals(direction[2], reconstructed[2], EPS);
        assertEquals(0.0, AngleMathModel.shortestDelta(yaw, angles[0]), EPS);
        assertEquals(pitch, angles[1], EPS);
    }

    private static void assertAngles(double expectedYaw, double expectedPitch,
                                     double dx, double dy, double dz) {
        double[] angles = AimAngleModel.anglesTo(0.0, 0.0, 0.0, dx, dy, dz);
        assertEquals(expectedYaw, angles[0], EPS);
        assertEquals(expectedPitch, angles[1], EPS);
    }
}
