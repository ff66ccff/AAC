package dev.aac.core.human;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks the sensitivity curve and conversions between pixels and degrees. */
final class MouseSensitivityTest {
    private static final double EPSILON = 1e-12;

    @Test
    void clampsSensitivityAndPreservesValuesInRange() {
        assertEquals(0.0f, MouseSensitivity.clampSensitivity(-0.25f));
        assertEquals(0.0f, MouseSensitivity.clampSensitivity(0.0f));
        assertEquals(0.35f, MouseSensitivity.clampSensitivity(0.35f));
        assertEquals(1.0f, MouseSensitivity.clampSensitivity(1.0f));
        assertEquals(1.0f, MouseSensitivity.clampSensitivity(1.25f));
    }

    @Test
    void clampsNonFiniteSensitivity() {
        assertEquals(0.0f, MouseSensitivity.clampSensitivity(Float.NaN));
        assertEquals(0.0f, MouseSensitivity.clampSensitivity(Float.NEGATIVE_INFINITY));
        assertEquals(1.0f, MouseSensitivity.clampSensitivity(Float.POSITIVE_INFINITY));
    }

    @Test
    void defaultSensitivityGivesUnitFovScale() {
        assertEquals(1.0, MouseSensitivity.fovScale(0.5f), EPSILON);
    }

    @Test
    void appliesCubicCurveAfterClampingSensitivity() {
        assertEquals(0.064, MouseSensitivity.fovScale(-1.0f), EPSILON);
        assertEquals(0.343, MouseSensitivity.fovScale(0.25f), EPSILON);
        assertEquals(4.096, MouseSensitivity.fovScale(2.0f), EPSILON);
    }

    @Test
    void degreesPerPixelUsesAtLeastOneForGuiScale() {
        assertEquals(0.15, MouseSensitivity.degreesPerPixel(0.5f, 1), EPSILON);
        assertEquals(0.30, MouseSensitivity.degreesPerPixel(0.5f, 2), EPSILON);
        assertEquals(0.15, MouseSensitivity.degreesPerPixel(0.5f, 0), EPSILON);
        assertEquals(0.15, MouseSensitivity.degreesPerPixel(0.5f, -2), EPSILON);
        assertEquals(0.6144, MouseSensitivity.degreesPerPixel(1.0f, 1), EPSILON);
    }

    @Test
    void preservesSignedFractionalPixelDistances() {
        assertEquals(-2.5, MouseSensitivity.pixelsForAngle(0.5f, 2, -0.75), EPSILON);
        assertEquals(0.0, MouseSensitivity.pixelsForAngle(0.0f, 0, 0.0), EPSILON);
    }

    @Test
    void convertsAnglesWithClampedSensitivityAndGuiScale() {
        assertEquals(100.0, MouseSensitivity.pixelsForAngle(-0.5f, 2, 1.92), EPSILON);
        assertEquals(-10.0, MouseSensitivity.pixelsForAngle(1.5f, -1, -6.144), EPSILON);
    }

    @Test
    void convertingAnglesToPixelsAndBackRecoversTheAngle() {
        for (float sensitivity : new float[] {-0.5f, 0.37f, 0.5f, 1.5f}) {
            for (int scale : new int[] {-1, 0, 1, 2, 3}) {
                double pixels = MouseSensitivity.pixelsForAngle(sensitivity, scale, 37.25);
                double degrees = pixels * MouseSensitivity.degreesPerPixel(sensitivity, scale);
                assertEquals(37.25, degrees, EPSILON);
            }
        }
    }
}
