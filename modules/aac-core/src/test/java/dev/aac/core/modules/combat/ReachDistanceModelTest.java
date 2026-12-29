package dev.aac.core.modules.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReachDistanceModelTest {
    @Test
    void computesThreeDimensionalDistance() {
        assertEquals(5.0, ReachDistanceModel.distance(0.0, 0.0, 0.0, 3.0, 4.0, 0.0), 1.0e-9);
    }

    @Test
    void findsNearestPointOnTargetBox() {
        assertEquals(0.0, ReachDistanceModel.eyeToTarget(0.0, 1.0, 0.0,
                0.0, 0.0, 0.0, 2.0, 2.0), 1.0e-9);
        assertEquals(2.0, ReachDistanceModel.eyeToTarget(0.0, 4.0, 0.0,
                0.0, 0.0, 0.0, 2.0, 2.0), 1.0e-9);
        assertEquals(2.0, ReachDistanceModel.eyeToTarget(3.0, 1.0, 0.0,
                0.0, 0.0, 0.0, 2.0, 2.0), 1.0e-9);
    }

    @Test
    void treatsNonPositiveTargetDimensionsAsZero() {
        assertEquals(5.0, ReachDistanceModel.eyeToTarget(3.0, 4.0, 0.0,
                0.0, 0.0, 0.0, -2.0, 0.0), 1.0e-9);
    }

    @Test
    void checksReachBoundaryAndInvalidValues() {
        assertTrue(ReachDistanceModel.inReach(4.0, 4.0));
        assertFalse(ReachDistanceModel.inReach(4.01, 4.0));
        assertFalse(ReachDistanceModel.inReach(1.0, 0.0));
        assertFalse(ReachDistanceModel.inReach(-1.0, 4.0));
        assertFalse(ReachDistanceModel.inReach(Double.NaN, 4.0));
    }

    @Test
    void clampsEffectiveReach() {
        assertEquals(5.0, ReachDistanceModel.effectiveReach(4.0, 1.0), 1.0e-9);
        assertEquals(1.5, ReachDistanceModel.effectiveReach(0.0, -1.0), 1.0e-9);
        assertEquals(8.0, ReachDistanceModel.effectiveReach(8.0, 3.0), 1.0e-9);
        assertTrue(Double.isNaN(ReachDistanceModel.effectiveReach(Double.NaN, 1.0)));
    }

    @Test
    void appliesLinearDistanceFalloff() {
        assertEquals(6.0, ReachDistanceModel.scaleByDistance(6.0, 4.0, 4.0, 2.0), 1.0e-9);
        assertEquals(4.0, ReachDistanceModel.scaleByDistance(6.0, 6.0, 4.0, 2.0), 1.0e-9);
        assertEquals(2.0, ReachDistanceModel.scaleByDistance(6.0, 10.0, 4.0, 2.0), 1.0e-9);
    }

    @Test
    void returnsNaNForNonFiniteGeometryOrNaNScaleInput() {
        assertTrue(Double.isNaN(ReachDistanceModel.distance(0.0, 0.0, 0.0,
                Double.POSITIVE_INFINITY, 0.0, 0.0)));
        assertTrue(Double.isNaN(ReachDistanceModel.eyeToTarget(Double.NaN, 0.0, 0.0,
                0.0, 0.0, 0.0, 1.0, 1.0)));
        assertTrue(Double.isNaN(ReachDistanceModel.scaleByDistance(4.0,
                Double.NaN, 3.0, 2.0)));
    }
}
