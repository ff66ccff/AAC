package dev.aac.core.human;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RotationUtilTest {

    private static final float EPSILON = 1.0e-5f;

    @Test
    void wrapsYawAndDeltaIntoPositiveBoundaryInterval() {
        assertEquals(180.0f, RotationUtil.wrapYaw(-180.0f));
        assertEquals(180.0f, RotationUtil.wrapYaw(180.0f));
        assertEquals(180.0f, RotationUtil.wrapYaw(540.0f));
        assertEquals(170.0f, RotationUtil.wrapYaw(-190.0f));
        assertEquals(170.0f, RotationUtil.wrapYawDelta(-190.0f));
    }

    @Test
    void clampsPitchToNinetyDegrees() {
        assertEquals(-90.0f, RotationUtil.clampPitch(-120.0f));
        assertEquals(-45.0f, RotationUtil.clampPitch(-45.0f));
        assertEquals(90.0f, RotationUtil.clampPitch(120.0f));
    }

    @Test
    void calculatesYawForFourCardinalDirections() {
        assertEquals(0.0f, RotationUtil.yawForPosition(0.0, 0.0, 0.0, 1.0), EPSILON);
        assertEquals(90.0f, RotationUtil.yawForPosition(0.0, 0.0, -1.0, 0.0), EPSILON);
        assertEquals(180.0f, RotationUtil.yawForPosition(0.0, 0.0, 0.0, -1.0), EPSILON);
        assertEquals(-90.0f, RotationUtil.yawForPosition(0.0, 0.0, 1.0, 0.0), EPSILON);
    }

    @Test
    void calculatesAndClampsPitchForVerticalTargets() {
        assertEquals(-45.0f, RotationUtil.pitchForPosition(0.0, 1.0, 1.0), EPSILON);
        assertEquals(45.0f, RotationUtil.pitchForPosition(1.0, 0.0, 1.0), EPSILON);
        assertEquals(-90.0f, RotationUtil.pitchForPosition(0.0, 1.0, 0.0), EPSILON);
        assertEquals(90.0f, RotationUtil.pitchForPosition(1.0, 0.0, 0.0), EPSILON);
    }

    @Test
    void findsShortestSignedYawDelta() {
        assertEquals(20.0f, RotationUtil.shortestDelta(170.0f, -170.0f), EPSILON);
        assertEquals(-20.0f, RotationUtil.shortestDelta(-170.0f, 170.0f), EPSILON);
        assertEquals(180.0f, RotationUtil.shortestDelta(0.0f, -180.0f), EPSILON);
    }

    @Test
    void quantizesRotationsToMouseSensitivityGridWhenKnown() {
        assertEquals(10.0f, RotationUtil.fixYaw(10.07f, 10.0f, 0.5f), EPSILON);
        assertEquals(10.15f, RotationUtil.fixYaw(10.16f, 10.0f, 0.5f), EPSILON);
        assertEquals(10.0f, RotationUtil.fixPitch(10.07f, 10.0f, 0.5f), EPSILON);
        assertEquals(10.15f, RotationUtil.fixPitch(10.16f, 10.0f, 0.5f), EPSILON);
        assertEquals(90.0f, RotationUtil.fixPitch(95.0f, 0.0f, 0.5f), EPSILON);
        // Unknown sensitivity (-1) keeps the legacy continuous rotation path.
        assertEquals(10.03f, RotationUtil.fixYaw(10.03f, 10.0f, -1f), EPSILON);
    }

    @Test
    void calculatesGcdOfRoundedAngles() {
        assertEquals(6, RotationUtil.angleGcd(12.4f, 18.4f));
        assertEquals(5, RotationUtil.angleGcd(-15.0f, 10.0f));
        assertEquals(7, RotationUtil.angleGcd(0.0f, -7.0f));
        assertEquals(0, RotationUtil.angleGcd(0.0f, 0.0f));
    }
}
