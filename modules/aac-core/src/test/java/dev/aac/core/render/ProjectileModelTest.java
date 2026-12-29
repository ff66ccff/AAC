package dev.aac.core.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ProjectileModelTest {
    @Test
    void appliesGravityAndDecreasesVerticalDisplacement() {
        double[] points = ProjectileModel.arrow(0.0D, 0.0D, 0.0D,
                0.0D, 1.0D, 0.0D, 3, 0.05D);

        assertArrayEquals(new double[] {
                0.0D, 0.05D, 0.0D,
                0.0D, 0.097D, 0.0D,
                0.0D, 0.14103D, 0.0D
        }, points, 1.0e-9D);
    }

    @Test
    void appliesHorizontalDragToEachStep() {
        double[] points = ProjectileModel.arrow(0.0D, 10.0D, 0.0D,
                10.0D, 0.0D, 0.0D, 3, 0.05D);

        assertArrayEquals(new double[] {
                0.5D, 10.0D, 0.0D,
                0.995D, 9.9975D, 0.0D,
                1.48505D, 9.992525D, 0.0D
        }, points, 1.0e-9D);
    }

    @Test
    void returnsEmptyForNonPositiveLimits() {
        assertEquals(0, ProjectileModel.arrow(0.0D, 0.0D, 0.0D,
                1.0D, 1.0D, 1.0D, 0, 0.05D).length);
        assertEquals(0, ProjectileModel.arrow(0.0D, 0.0D, 0.0D,
                1.0D, 1.0D, 1.0D, 2, 0.0D).length);
        assertEquals(0, ProjectileModel.arrow(0.0D, 0.0D, 0.0D,
                1.0D, 1.0D, 1.0D, 2, -0.05D).length);
    }

    @Test
    void stopsBeforeRecordingAnArrowBelowTheWorldLimit() {
        assertEquals(0, ProjectileModel.arrow(0.0D, -100.0D, 0.0D,
                0.0D, 0.0D, 0.0D, 4, 0.05D).length);
    }
}
