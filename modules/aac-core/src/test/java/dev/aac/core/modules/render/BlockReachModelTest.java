package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockReachModelTest {
    @Test
    void survivalReachIncludesBoundaryAndNearbyPoints() {
        assertTrue(BlockReachModel.canInteract(0.5D, 0.5D, 0.5D,
                5, 0, 0, BlockReachModel.SURVIVAL_REACH));
        assertTrue(BlockReachModel.canInteract(0.5D, 0.5D, 0.5D,
                4, 0, 0, BlockReachModel.SURVIVAL_REACH));
        assertFalse(BlockReachModel.canInteract(0.5D, 0.5D, 0.5D,
                5, 0, 0, 4.499D));
    }

    @Test
    void creativeReachAllowsFiveBlocks() {
        assertFalse(BlockReachModel.canInteract(0.0D, 0.5D, 0.5D,
                5, 0, 0, BlockReachModel.SURVIVAL_REACH));
        assertTrue(BlockReachModel.canInteract(0.0D, 0.5D, 0.5D,
                5, 0, 0, BlockReachModel.CREATIVE_REACH));
    }

    @Test
    void nonPositiveReachNeverAllowsInteraction() {
        assertFalse(BlockReachModel.canInteract(0.5D, 0.5D, 0.5D,
                0, 0, 0, 0.0D));
        assertFalse(BlockReachModel.canInteract(0.5D, 0.5D, 0.5D,
                0, 0, 0, -1.0D));
    }

    @Test
    void diagonalReachUsesClosestPointOnBlockBounds() {
        assertTrue(BlockReachModel.canInteract(0.0D, 0.0D, 0.0D,
                2, 2, 2, 3.5D));
        assertFalse(BlockReachModel.canInteract(0.0D, 0.0D, 0.0D,
                2, 2, 2, 3.4D));
    }

    @Test
    void eyePositionUsesStandingAndSneakingHeights() {
        assertArrayEquals(new double[] {11.62D}, BlockReachModel.eyePosition(10.0D, false), 1.0e-9D);
        assertArrayEquals(new double[] {11.54D}, BlockReachModel.eyePosition(10.0D, true), 1.0e-9D);
    }

    @Test
    void faceToPlaceDelegatesValidAndInvalidFaces() {
        assertArrayEquals(new int[] {2, 4, 3}, BlockReachModel.faceToPlace(2, 3, 3, BlockFaceModel.UP));
        assertNull(BlockReachModel.faceToPlace(2, 3, 3, -1));
    }

    @Test
    void distanceToBlockMeasuresFromEyeToCenter() {
        assertEquals(Math.sqrt(3.0D) * 0.5D,
                BlockReachModel.distanceToBlock(0.0D, 0.0D, 0.0D, 0, 0, 0), 1.0e-9D);
    }
}
