package dev.aac.core.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests edge detection and the grounded sneak decision. */
final class SafeWalkModelTest {
    @Test
    void solidBlockPreventsSneaking() {
        SafeWalkModel.SolidCheck solid = (x, y, z) -> true;
        assertFalse(SafeWalkModel.isEdge(0, 64, 0, 0, 1, solid));
        assertFalse(SafeWalkModel.shouldSneak(true, 0, 64, 0, 0, 1, solid));
    }

    @Test
    void emptyBlockTriggersSneakingOnGround() {
        SafeWalkModel.SolidCheck empty = (x, y, z) -> false;
        assertTrue(SafeWalkModel.isEdge(0, 64, 0, 0, 1, empty));
        assertTrue(SafeWalkModel.shouldSneak(true, 0, 64, 0, 0, 1, empty));
    }

    @Test
    void cardinalYawChecksTheCorrectNeighborAtBlockBoundaries() {
        assertFalse(SafeWalkModel.isEdge(0, 64, 0, 0, 1, solidAt(0, 63, 1)));
        assertFalse(SafeWalkModel.isEdge(0, 64, 0, 90, 1, solidAt(-1, 63, 0)));
        assertFalse(SafeWalkModel.isEdge(0, 64, 0, 180, 1, solidAt(0, 63, -1)));
        assertFalse(SafeWalkModel.isEdge(0, 64, 0, 270, 1, solidAt(1, 63, 0)));
    }

    @Test
    void fullTurnsPreserveTheBlockAtAnObliqueBoundary() {
        SafeWalkModel.SolidCheck support = solidAt(0, 63, 0);
        assertFalse(SafeWalkModel.isEdge(0.5, 64, 0, 30, 1, support));
        assertFalse(SafeWalkModel.isEdge(0.5, 64, 0, -330, 1, support));
        assertFalse(SafeWalkModel.isEdge(0.5, 64, 0, 390, 1, support));
    }

    @Test
    void floorsNegativeCoordinatesAfterDiagonalProjection() {
        assertFalse(SafeWalkModel.isEdge(0.25, -0.25, -2.5, 45, 2.5, solidAt(-2, -2, -1)));
    }

    @Test
    void airbornePlayerSkipsBlockLookup() {
        assertFalse(SafeWalkModel.shouldSneak(false, 0, 64, 0, 0, 1, (x, y, z) -> {
            throw new AssertionError("Unexpected block lookup while airborne");
        }));
    }

    @Test
    void nullCheckDisablesEdgeDetectionAndSneaking() {
        assertFalse(SafeWalkModel.isEdge(0, 64, 0, 0, 1, null));
        assertFalse(SafeWalkModel.shouldSneak(true, 0, 64, 0, 0, 1, null));
    }

    private static SafeWalkModel.SolidCheck solidAt(int blockX, int blockY, int blockZ) {
        return (x, y, z) -> x == blockX && y == blockY && z == blockZ;
    }
}
