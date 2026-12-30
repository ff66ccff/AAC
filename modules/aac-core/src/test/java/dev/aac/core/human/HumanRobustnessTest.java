package dev.aac.core.human;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Regression tests for defensive inputs in humanization models. */
class HumanRobustnessTest {

    @Test
    void rotationPathTreatsNaNSmoothnessAsLinearAndKeepsSamplesFinite() {
        RotationPath path = new RotationPath(new Rng(1L), 0.0, 0.0, 30.0, 0.0,
                180.0, Double.NaN);
        double[] sample = path.sample(path.durationSeconds() * 0.5);
        assertTrue(Double.isFinite(sample[0]));
        assertTrue(Double.isFinite(sample[1]));
        assertEquals(15.0, sample[0], 1.0e-6);
    }

    @Test
    void rotationPathNaNSampleTimeReturnsStartRotation() {
        RotationPath path = new RotationPath(new Rng(2L), 12.0, -4.0, 40.0, 10.0, 180.0, 0.5);
        double[] sample = path.sample(Double.NaN);
        assertEquals(12.0, sample[0], 0.0);
        assertEquals(-4.0, sample[1], 0.0);
    }
}
