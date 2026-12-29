package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AngleMathModelTest {
    private static final double EPS = 1.0e-9;

    @Test
    void wrapsDegreesIntoHalfOpenRange() {
        assertEquals(-180.0, AngleMathModel.wrapDegrees(180.0), EPS);
        assertEquals(-180.0, AngleMathModel.wrapDegrees(-180.0), EPS);
        assertEquals(-180.0, AngleMathModel.wrapDegrees(540.0), EPS);
        assertEquals(179.0, AngleMathModel.wrapDegrees(-181.0), EPS);
        assertEquals(0.0, AngleMathModel.wrapDegrees(Double.NaN), EPS);
    }

    @Test
    void findsShortestDeltaAcrossWrap() {
        assertEquals(2.0, AngleMathModel.shortestDelta(179.0, -179.0), EPS);
        assertEquals(-2.0, AngleMathModel.shortestDelta(-179.0, 179.0), EPS);
        assertEquals(-180.0, AngleMathModel.shortestDelta(0.0, 180.0), EPS);
    }

    @Test
    void interpolatesAnglesAlongShortestPathAndClampsAmount() {
        assertEquals(179.0, AngleMathModel.lerpAngle(179.0, -179.0, 0.0), EPS);
        assertEquals(-179.0, AngleMathModel.lerpAngle(179.0, -179.0, 1.0), EPS);
        assertEquals(-180.0, AngleMathModel.lerpAngle(179.0, -179.0, 0.5), EPS);
        assertEquals(10.0, AngleMathModel.lerpAngle(10.0, 20.0, -1.0), EPS);
        assertEquals(20.0, AngleMathModel.lerpAngle(10.0, 20.0, 2.0), EPS);
    }

    @Test
    void interpolatesValuesAndTreatsNanAmountAsZero() {
        assertEquals(2.0, AngleMathModel.lerp(2.0, 10.0, 0.0), EPS);
        assertEquals(10.0, AngleMathModel.lerp(2.0, 10.0, 1.0), EPS);
        assertEquals(6.0, AngleMathModel.lerp(2.0, 10.0, 0.5), EPS);
        assertEquals(2.0, AngleMathModel.lerp(2.0, 10.0, Double.NaN), EPS);
        assertEquals(2.0, AngleMathModel.lerp(2.0, 10.0, -1.0), EPS);
        assertEquals(10.0, AngleMathModel.lerp(2.0, 10.0, 2.0), EPS);
    }

    @Test
    void clampsPitchAndHandlesNan() {
        assertEquals(-90.0, AngleMathModel.clampPitch(-120.0), EPS);
        assertEquals(-45.0, AngleMathModel.clampPitch(-45.0), EPS);
        assertEquals(90.0, AngleMathModel.clampPitch(120.0), EPS);
        assertEquals(0.0, AngleMathModel.clampPitch(Double.NaN), EPS);
    }

    @Test
    void wrapsYawIntoPositiveRange() {
        assertEquals(0.0, AngleMathModel.wrapYaw360(360.0), EPS);
        assertEquals(270.0, AngleMathModel.wrapYaw360(-90.0), EPS);
        assertEquals(10.0, AngleMathModel.wrapYaw360(730.0), EPS);
        assertEquals(0.0, AngleMathModel.wrapYaw360(Double.NaN), EPS);
    }

    @Test
    void mapsYawToFourCardinalDirectionsAtBoundaries() {
        assertEquals(0, AngleMathModel.toDirection(0.0));
        assertEquals(1, AngleMathModel.toDirection(45.0));
        assertEquals(0, AngleMathModel.toDirection(-45.0));
        assertEquals(1, AngleMathModel.toDirection(90.0));
        assertEquals(2, AngleMathModel.toDirection(135.0));
        assertEquals(2, AngleMathModel.toDirection(180.0));
        assertEquals(3, AngleMathModel.toDirection(-135.0));
        assertEquals(3, AngleMathModel.toDirection(-90.0));
        assertEquals(0, AngleMathModel.toDirection(360.0));
        assertEquals(0, AngleMathModel.toDirection(Double.NaN));
    }
}
