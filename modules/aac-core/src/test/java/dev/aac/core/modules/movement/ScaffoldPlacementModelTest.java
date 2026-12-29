package dev.aac.core.modules.movement;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScaffoldPlacementModelTest {
    @Test
    void targetBelowFloorsPositiveCoordinates() {
        assertArrayEquals(new int[] {2, 3, 4},
                ScaffoldPlacementModel.targetBelow(2.9D, 4.9D, 4.1D, true));
    }

    @Test
    void targetBelowFloorsNegativeCoordinates() {
        assertArrayEquals(new int[] {-2, -3, -4},
                ScaffoldPlacementModel.targetBelow(-1.2D, -1.2D, -3.01D, false));
    }

    @Test
    void shouldSneakWhenGroundedAndUnsupportedAtVelocityThreshold() {
        assertTrue(ScaffoldPlacementModel.shouldSneak(0.0D, 0.0D, 0.0D,
                -0.1D, true, false));
    }

    @Test
    void shouldNotSneakWhenNotOnGround() {
        assertFalse(ScaffoldPlacementModel.shouldSneak(0.0D, 0.0D, 0.0D,
                0.0D, false, false));
    }

    @Test
    void shouldNotSneakWhenFallingBelowVelocityThreshold() {
        assertFalse(ScaffoldPlacementModel.shouldSneak(0.0D, 0.0D, 0.0D,
                -0.11D, true, false));
    }

    @Test
    void shouldNotSneakWhenBlockExistsBelow() {
        assertFalse(ScaffoldPlacementModel.shouldSneak(0.0D, 0.0D, 0.0D,
                0.0D, true, true));
    }

    @Test
    void shouldSneakWhenRisingAndUnsupported() {
        assertTrue(ScaffoldPlacementModel.shouldSneak(0.0D, 0.0D, 0.0D,
                0.2D, true, false));
    }

    @Test
    void yawFacesPositiveX() {
        assertEquals(-90.0D, ScaffoldPlacementModel.yawToPlacement(0.5D, 0.5D, 1, 0),
                1.0e-9D);
    }

    @Test
    void yawFacesNegativeX() {
        assertEquals(90.0D, ScaffoldPlacementModel.yawToPlacement(0.5D, 0.5D, -1, 0),
                1.0e-9D);
    }

    @Test
    void yawFacesPositiveZ() {
        assertEquals(0.0D, ScaffoldPlacementModel.yawToPlacement(0.5D, 0.5D, 0, 1),
                1.0e-9D);
    }

    @Test
    void yawFacesNegativeZ() {
        assertEquals(180.0D, ScaffoldPlacementModel.yawToPlacement(0.5D, 0.5D, 0, -1),
                1.0e-9D);
    }
}
