package dev.aac.core.modules.render;

import dev.aac.core.modules.render.RayTraceModel.Hit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class RayTraceModelHitTest {
    @Test
    void diagonalRayIncludesTheExactDistanceLimit() {
        RayTraceModel.BlockTester solid = (x, y, z) -> x == -2 && y == 3 && z == 5;

        Hit hit = RayTraceModel.trace(-1.5, 2.5, 4, 0, 3, 4, 1.25, solid);

        assertHit(hit, -2, 3, 5, BlockFaceModel.NORTH, 1.25);
        assertNull(RayTraceModel.trace(-1.5, 2.5, 4, 0, 3, 4, Math.nextDown(1.25), solid));
    }

    @Test
    void negativeDirectionEntersAdjacentBlockImmediatelyAtIntegerBoundary() {
        Hit hit = RayTraceModel.trace(2.5, -1.5, -3, 0, 0, -1, 0.1,
                (x, y, z) -> z == -4);

        assertHit(hit, 2, -2, -4, BlockFaceModel.SOUTH, 0.0);
    }

    @Test
    void firstSolidBlockWinsEvenWhenAnotherIsWithinReach() {
        Hit hit = RayTraceModel.trace(4.5, 6.25, -2.5, 0, -2, 0, 5,
                (x, y, z) -> y == 4 || y == 2);

        assertHit(hit, 4, 4, -3, BlockFaceModel.UP, 1.25);
    }

    @Test
    void invalidRayIsRejectedBeforeTestingTheStartingBlock() {
        RayTraceModel.BlockTester solid = (x, y, z) -> true;

        assertNull(RayTraceModel.trace(0, 0, 0, 0, 1, 0, Double.NaN, solid));
        assertNull(RayTraceModel.trace(0, 0, 0, 0, Double.POSITIVE_INFINITY, 0, 2, solid));
    }

    private static void assertHit(Hit hit, int x, int y, int z, int face, double distance) {
        assertNotNull(hit);
        assertEquals(x, hit.x);
        assertEquals(y, hit.y);
        assertEquals(z, hit.z);
        assertEquals(face, hit.face);
        assertEquals(distance, hit.distance, 1e-12);
    }
}
