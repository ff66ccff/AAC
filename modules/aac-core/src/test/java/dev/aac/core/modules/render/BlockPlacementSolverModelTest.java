package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockPlacementSolverModelTest {
    private static final int TARGET_X = 10;
    private static final int TARGET_Y = 20;
    private static final int TARGET_Z = 30;

    @Test
    void findsSingleEmptyAdjacentPositionAndFirstPlacement() {
        final List<int[]> solid = new ArrayList<int[]>();
        add(solid, TARGET_X, TARGET_Y, TARGET_Z);
        add(solid, TARGET_X, TARGET_Y - 1, TARGET_Z);
        add(solid, TARGET_X, TARGET_Y + 1, TARGET_Z);
        add(solid, TARGET_X, TARGET_Y, TARGET_Z - 1);
        add(solid, TARGET_X, TARGET_Y, TARGET_Z + 1);
        add(solid, TARGET_X - 1, TARGET_Y, TARGET_Z);
        BlockPlacementSolverModel.WorldView world = world(solid);

        List<BlockPlacementSolverModel.Placement> found = BlockPlacementSolverModel.candidates(
                TARGET_X, TARGET_Y, TARGET_Z, world);

        assertEquals(1, found.size());
        assertPlacement(found.get(0), TARGET_X + 1, TARGET_Y, TARGET_Z, BlockFaceModel.EAST);
        assertPlacement(BlockPlacementSolverModel.first(TARGET_X, TARGET_Y, TARGET_Z, world),
                TARGET_X + 1, TARGET_Y, TARGET_Z, BlockFaceModel.EAST);
        assertThrows(UnsupportedOperationException.class, () -> found.clear());
    }

    @Test
    void returnsMultiplePositionsInFaceOrder() {
        final List<int[]> solid = new ArrayList<int[]>();
        add(solid, TARGET_X, TARGET_Y, TARGET_Z);
        add(solid, TARGET_X, TARGET_Y, TARGET_Z - 1);
        add(solid, TARGET_X - 1, TARGET_Y, TARGET_Z);
        List<BlockPlacementSolverModel.Placement> found = BlockPlacementSolverModel.candidates(
                TARGET_X, TARGET_Y, TARGET_Z, world(solid));

        assertEquals(4, found.size());
        assertPlacement(found.get(0), TARGET_X, TARGET_Y - 1, TARGET_Z, BlockFaceModel.DOWN);
        assertPlacement(found.get(1), TARGET_X, TARGET_Y + 1, TARGET_Z, BlockFaceModel.UP);
        assertPlacement(found.get(2), TARGET_X, TARGET_Y, TARGET_Z + 1, BlockFaceModel.SOUTH);
        assertPlacement(found.get(3), TARGET_X + 1, TARGET_Y, TARGET_Z, BlockFaceModel.EAST);
    }

    @Test
    void returnsEmptyForUnsupportedOrNonSolidTarget() {
        assertTrue(BlockPlacementSolverModel.candidates(TARGET_X, TARGET_Y, TARGET_Z,
                world(new ArrayList<int[]>())).isEmpty());

        final List<int[]> solid = new ArrayList<int[]>();
        add(solid, TARGET_X, TARGET_Y - 1, TARGET_Z);
        assertTrue(BlockPlacementSolverModel.candidates(TARGET_X, TARGET_Y, TARGET_Z,
                world(solid)).isEmpty());
        assertNull(BlockPlacementSolverModel.first(TARGET_X, TARGET_Y, TARGET_Z, world(solid)));
    }

    @Test
    void emptyWorldWithSolidTargetReturnsAllFaces() {
        final List<int[]> solid = new ArrayList<int[]>();
        add(solid, TARGET_X, TARGET_Y, TARGET_Z);
        List<BlockPlacementSolverModel.Placement> found = BlockPlacementSolverModel.candidates(
                TARGET_X, TARGET_Y, TARGET_Z, world(solid));

        assertEquals(6, found.size());
        for (int face = BlockFaceModel.DOWN; face <= BlockFaceModel.EAST; face++) {
            assertEquals(face, found.get(face).face);
        }
    }

    @Test
    void nullWorldReturnsEmptyAndNoFirstPlacement() {
        assertTrue(BlockPlacementSolverModel.candidates(TARGET_X, TARGET_Y, TARGET_Z, null).isEmpty());
        assertNull(BlockPlacementSolverModel.first(TARGET_X, TARGET_Y, TARGET_Z, null));
    }

    private static BlockPlacementSolverModel.WorldView world(final List<int[]> solid) {
        return new BlockPlacementSolverModel.WorldView() {
            @Override
            public boolean isSolid(int x, int y, int z) {
                for (int[] position : solid) {
                    if (position[0] == x && position[1] == y && position[2] == z) {
                        return true;
                    }
                }
                return false;
            }
        };
    }

    private static void add(List<int[]> solid, int x, int y, int z) {
        solid.add(new int[] {x, y, z});
    }

    private static void assertPlacement(BlockPlacementSolverModel.Placement placement,
                                        int x, int y, int z, int face) {
        assertFalse(placement == null);
        assertEquals(x, placement.x);
        assertEquals(y, placement.y);
        assertEquals(z, placement.z);
        assertEquals(face, placement.face);
    }
}
