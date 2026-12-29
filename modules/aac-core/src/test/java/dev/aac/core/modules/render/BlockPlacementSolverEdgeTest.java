package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks enclosed targets and face priority when earlier faces are blocked. */
class BlockPlacementSolverEdgeTest {
    @Test
    void fullyEnclosedSolidTargetHasNoPlacement() {
        BlockPlacementSolverModel.WorldView solid = (x, y, z) -> true;
        assertTrue(BlockPlacementSolverModel.candidates(0, 0, 0, solid).isEmpty());
        assertNull(BlockPlacementSolverModel.first(0, 0, 0, solid));
    }

    @Test
    void firstPrefersNorthOverWestWhenBothVerticalFacesAreBlocked() {
        BlockPlacementSolverModel.WorldView world = (x, y, z) -> x >= -2 && z >= -4;
        assertEquals(2, BlockPlacementSolverModel.candidates(-2, 0, -4, world).size());

        BlockPlacementSolverModel.Placement first = BlockPlacementSolverModel.first(-2, 0, -4, world);
        assertNotNull(first);
        assertEquals(BlockFaceModel.NORTH, first.face);
        assertEquals(-2, first.x);
        assertEquals(0, first.y);
        assertEquals(-5, first.z);
    }
}
