package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TrajectoryModelTest {
    @Test
    void samplesInitialPointAndUpdatesPositionThenVelocity() {
        double[] points = TrajectoryModel.simulate(0.0, 10.0, 0.0,
                2.0, 4.0, -1.0, 2.0, 3, 0.5);
        assertArrayEquals(new double[] {
                0.0, 10.0, 0.0,
                1.0, 12.0, -0.5,
                2.0, 13.5, -1.0
        }, points, 1e-9);
    }

    @Test
    void supportsZeroGravityNegativeValuesAndZeroStepBoundary() {
        double[] points = TrajectoryModel.simulate(-1.0, -2.0, -3.0,
                1.0, 0.0, 1.0, 0.0, 2, 1.0);
        assertArrayEquals(new double[] {
                -1.0, -2.0, -3.0,
                0.0, -2.0, -2.0
        }, points, 1e-9);
        assertEquals(0, TrajectoryModel.simulate(0.0, 0.0, 0.0,
                1.0, 1.0, 1.0, 1.0, 0, 1.0).length);
        assertEquals(0, TrajectoryModel.simulate(0.0, 0.0, 0.0,
                1.0, 1.0, 1.0, 1.0, 2, 0.0).length);
    }

    @Test
    void stopsBeforeAddingPointBelowLowerBound() {
        double[] points = TrajectoryModel.simulate(0.0, 0.0, 0.0,
                0.0, -300.0, 0.0, 0.0, 4, 1.0);
        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, points, 1e-9);
    }

    @Test
    void rejectsUnknownNumbers() {
        assertEquals(0, TrajectoryModel.simulate(Double.NaN, 0.0, 0.0,
                0.0, 0.0, 0.0, 0.0, 2, 1.0).length);
        assertEquals(0, TrajectoryModel.simulate(0.0, 0.0, 0.0,
                0.0, 0.0, 0.0, Double.POSITIVE_INFINITY, 2, 1.0).length);
    }
}
