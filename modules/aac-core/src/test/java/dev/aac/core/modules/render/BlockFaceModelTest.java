package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BlockFaceModelTest {
    @Test
    void offsetsCentersAndPlacementMatchAllSixFaces() {
        int[][] offsets = new int[][] {
                {0, -1, 0}, {0, 1, 0}, {0, 0, -1},
                {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}
        };
        double[][] centers = new double[][] {
                {10.5D, 20.0D, 30.5D}, {10.5D, 21.0D, 30.5D},
                {10.5D, 20.5D, 30.0D}, {10.5D, 20.5D, 31.0D},
                {10.0D, 20.5D, 30.5D}, {11.0D, 20.5D, 30.5D}
        };

        for (int face = BlockFaceModel.DOWN; face <= BlockFaceModel.EAST; face++) {
            assertArrayEquals(offsets[face], BlockFaceModel.faceOffset(face));
            assertArrayEquals(centers[face], BlockFaceModel.faceCenter(10, 20, 30, face), 1e-9D);
            assertArrayEquals(new int[] {10 + offsets[face][0], 20 + offsets[face][1],
                    30 + offsets[face][2]}, BlockFaceModel.placeAgainst(10, 20, 30, face));
        }
    }

    @Test
    void oppositeFacesArePaired() {
        assertEquals(BlockFaceModel.UP, BlockFaceModel.opposite(BlockFaceModel.DOWN));
        assertEquals(BlockFaceModel.DOWN, BlockFaceModel.opposite(BlockFaceModel.UP));
        assertEquals(BlockFaceModel.SOUTH, BlockFaceModel.opposite(BlockFaceModel.NORTH));
        assertEquals(BlockFaceModel.NORTH, BlockFaceModel.opposite(BlockFaceModel.SOUTH));
        assertEquals(BlockFaceModel.EAST, BlockFaceModel.opposite(BlockFaceModel.WEST));
        assertEquals(BlockFaceModel.WEST, BlockFaceModel.opposite(BlockFaceModel.EAST));
        assertEquals(-1, BlockFaceModel.opposite(-1));
        assertEquals(-1, BlockFaceModel.opposite(6));
    }

    @Test
    void faceFromNormalUsesLargestAxisAndStableTieOrder() {
        assertEquals(BlockFaceModel.SOUTH, BlockFaceModel.faceFromNormal(0.0D, 0.0D, 1.0D));
        assertEquals(BlockFaceModel.WEST, BlockFaceModel.faceFromNormal(-3.0D, 2.0D, 1.0D));
        assertEquals(BlockFaceModel.DOWN, BlockFaceModel.faceFromNormal(1.0D, -4.0D, 2.0D));
        assertEquals(BlockFaceModel.NORTH, BlockFaceModel.faceFromNormal(1.0D, 2.0D, -5.0D));
        assertEquals(BlockFaceModel.EAST, BlockFaceModel.faceFromNormal(2.0D, 2.0D, 2.0D));
        assertEquals(BlockFaceModel.DOWN, BlockFaceModel.faceFromNormal(0.0D, -2.0D, 2.0D));
        assertEquals(BlockFaceModel.SOUTH, BlockFaceModel.faceFromNormal(0.0D, 0.0D, 2.0D));
        assertEquals(-1, BlockFaceModel.faceFromNormal(0.0D, 0.0D, 0.0D));
    }

    @Test
    void unknownFacesReturnNullForOffsetsCentersAndPlacement() {
        assertNull(BlockFaceModel.faceOffset(-1));
        assertNull(BlockFaceModel.faceOffset(6));
        assertNull(BlockFaceModel.faceCenter(1, 2, 3, -1));
        assertNull(BlockFaceModel.faceCenter(1, 2, 3, 6));
        assertNull(BlockFaceModel.placeAgainst(1, 2, 3, -1));
        assertNull(BlockFaceModel.placeAgainst(1, 2, 3, 6));
    }
}

