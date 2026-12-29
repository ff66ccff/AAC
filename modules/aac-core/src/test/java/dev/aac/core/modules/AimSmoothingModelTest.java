package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AimSmoothingModelTest {
    private static final double EPS = 1.0e-9;

    @Test
    void defaultsAndClampsConfiguration() {
        AimSmoothingModel model = new AimSmoothingModel();
        assertEquals(5.0, model.stepTowards(0.0, 10.0), EPS);

        model.setSpeed(-1.0);
        assertEquals(0.0, model.stepTowards(0.0, 10.0), EPS);
        model.setSpeed(2.0);
        model.setMaxStepDegrees(500.0);
        assertEquals(10.0, model.stepTowards(0.0, 10.0), EPS);
    }

    @Test
    void takesShortestPathAcrossYawWrap() {
        AimSmoothingModel model = new AimSmoothingModel();
        model.setSpeed(1.0);

        assertEquals(-179.0, model.stepTowards(179.0, -179.0), EPS);
        assertEquals(179.0, model.stepTowards(-179.0, 179.0), EPS);
    }

    @Test
    void resolvesHalfTurnAsPositiveAndNormalizesResult() {
        AimSmoothingModel model = new AimSmoothingModel();
        model.setSpeed(1.0);
        model.setMaxStepDegrees(180.0);

        assertEquals(180.0, model.stepTowards(0.0, -180.0), EPS);
        assertEquals(180.0, model.stepTowards(540.0, 540.0), EPS);
    }

    @Test
    void normalizesLargeFiniteAnglesWithoutRepeatedWrapping() {
        AimSmoothingModel model = new AimSmoothingModel();
        model.setSpeed(0.5);

        assertEquals(-79.0, model.stepTowards(1_000_000_000_000.0,
                1_000_000_000_002.0), EPS);
    }

    @Test
    void speedZeroHoldsNormalizedYawAndSpeedOneReachesWithinLimit() {
        AimSmoothingModel model = new AimSmoothingModel();
        model.setSpeed(0.0);
        assertEquals(-170.0, model.stepTowards(190.0, 20.0), EPS);

        model.setSpeed(1.0);
        model.setMaxStepDegrees(3.0);
        assertEquals(3.0, model.stepTowards(0.0, 20.0), EPS);
    }

    @Test
    void clampsMaximumStepToConfiguredBounds() {
        AimSmoothingModel model = new AimSmoothingModel();
        model.setSpeed(1.0);
        model.setMaxStepDegrees(0.0);
        assertEquals(0.1, model.stepTowards(0.0, 10.0), EPS);

        model.setMaxStepDegrees(1000.0);
        assertEquals(180.0, model.stepTowards(0.0, 180.0), EPS);
    }

    @Test
    void stepClampsPitchAndNormalizesYaw() {
        AimSmoothingModel model = new AimSmoothingModel();
        model.setSpeed(1.0);
        model.setMaxStepDegrees(180.0);

        double[] result = model.step(179.0, 80.0, -179.0, 120.0);
        assertEquals(-179.0, result[0], EPS);
        assertEquals(90.0, result[1], EPS);

        result = model.step(0.0, -80.0, 0.0, -120.0);
        assertEquals(-90.0, result[1], EPS);
    }

    @Test
    void reachedUsesShortestAngleAndToleranceBoundary() {
        AimSmoothingModel model = new AimSmoothingModel();

        assertTrue(model.reached(179.0, -179.0, 2.0));
        assertTrue(model.reached(0.0, 3.0, 3.0));
        assertFalse(model.reached(0.0, 3.01, 3.0));
    }
}
