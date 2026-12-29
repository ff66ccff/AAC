package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LookVectorModelTest {

    @Test
    void lookMatchesMinecraftCardinalDirectionsAndHasUnitLength() {
        assertLook(0f, 0f, 0.0, 0.0, 1.0);
        assertLook(90f, 0f, -1.0, 0.0, 0.0);
        assertLook(180f, 0f, 0.0, 0.0, -1.0);
        assertLook(-90f, 0f, 1.0, 0.0, 0.0);
    }

    @Test
    void pitchPolesPointStraightDownAndUp() {
        assertLook(37f, 90f, 0.0, -1.0, 0.0);
        assertLook(37f, -90f, 0.0, 1.0, 0.0);
    }

    @Test
    void addAndScaleHandleVectorsAndNulls() {
        assertVector(new double[] {5.0, 7.0, 9.0},
                LookVectorModel.add(new double[] {1.0, 2.0, 3.0}, new double[] {4.0, 5.0, 6.0}));
        assertVector(new double[] {-2.0, 0.0, 4.0},
                LookVectorModel.scale(new double[] {1.0, 0.0, -2.0}, -2.0));
        assertVector(new double[] {1.0, 2.0, 3.0}, LookVectorModel.add(null, new double[] {1, 2, 3}));
        assertVector(new double[] {1.0, 2.0, 3.0}, LookVectorModel.add(new double[] {1, 2, 3}, null));
        assertVector(new double[] {0.0, 0.0, 0.0}, LookVectorModel.add(null, null));
        assertVector(new double[] {0.0, 0.0, 0.0}, LookVectorModel.scale(null, 3.0));
    }

    @Test
    void distanceReturnsEuclideanDistance() {
        assertEquals(5.0, LookVectorModel.distance(1.0, 2.0, 3.0, 4.0, 6.0, 3.0), 1e-9);
    }

    @Test
    void eyePositionUsesStandingAndSneakingEyeHeights() {
        assertVector(new double[] {10.0, 65.62, -3.0}, LookVectorModel.eyePos(10.0, 64.0, -3.0, false));
        assertVector(new double[] {10.0, 65.54, -3.0}, LookVectorModel.eyePos(10.0, 64.0, -3.0, true));
    }

    private static void assertLook(float yaw, float pitch, double x, double y, double z) {
        double[] actual = LookVectorModel.look(yaw, pitch);
        assertVector(new double[] {x, y, z}, actual);
        double length = Math.sqrt(actual[0] * actual[0] + actual[1] * actual[1] + actual[2] * actual[2]);
        assertEquals(1.0, length, 1e-9);
    }

    private static void assertVector(double[] expected, double[] actual) {
        assertEquals(expected[0], actual[0], 1e-9);
        assertEquals(expected[1], actual[1], 1e-9);
        assertEquals(expected[2], actual[2], 1e-9);
    }
}
