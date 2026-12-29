package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class RayTraceModelTest {
    @Test
    void hitsAlongPositiveAndNegativeAxes() {
        RayTraceModel.Hit positive = RayTraceModel.trace(0.5D, 0.5D, 0.5D,
                2.0D, 0.0D, 0.0D, 4.0D, solidAt(2, 0, 0));
        RayTraceModel.Hit negative = RayTraceModel.trace(0.5D, 0.5D, 0.5D,
                -3.0D, 0.0D, 0.0D, 4.0D, solidAt(-1, 0, 0));

        assertNotNull(positive);
        assertEquals(2, positive.x);
        assertEquals(1.5D, positive.distance, 1.0E-9D);
        assertNotNull(negative);
        assertEquals(-1, negative.x);
        assertEquals(5, negative.face);
        assertEquals(0.5D, negative.distance, 1.0E-9D);
    }

    @Test
    void returnsStartingBlockWithNoEntryFace() {
        RayTraceModel.Hit hit = RayTraceModel.trace(-0.2D, 2.4D, 3.1D,
                1.0D, 0.0D, 0.0D, 5.0D, solidAt(-1, 2, 3));

        assertNotNull(hit);
        assertEquals(-1, hit.face);
        assertEquals(0.0D, hit.distance, 0.0D);
    }

    @Test
    void reportsEnteringFaceForEachAxisDirection() {
        assertFace(1.0D, 0.0D, 0.0D, 1, 0, 0, BlockFaceModel.WEST);
        assertFace(-1.0D, 0.0D, 0.0D, -1, 0, 0, BlockFaceModel.EAST);
        assertFace(0.0D, 1.0D, 0.0D, 0, 1, 0, BlockFaceModel.DOWN);
        assertFace(0.0D, -1.0D, 0.0D, 0, -1, 0, BlockFaceModel.UP);
        assertFace(0.0D, 0.0D, 1.0D, 0, 0, 1, BlockFaceModel.NORTH);
        assertFace(0.0D, 0.0D, -1.0D, 0, 0, -1, BlockFaceModel.SOUTH);
    }

    @Test
    void returnsNullWhenNoBlockIsHitBeforeDistanceLimit() {
        assertNull(RayTraceModel.trace(0.5D, 0.5D, 0.5D,
                1.0D, 0.0D, 0.0D, 1.4D, solidAt(2, 0, 0)));
    }

    @Test
    void rejectsInvalidInputs() {
        assertNull(RayTraceModel.trace(0.0D, 0.0D, 0.0D,
                0.0D, 0.0D, 0.0D, 4.0D, solidAt(0, 0, 0)));
        assertNull(RayTraceModel.trace(0.0D, 0.0D, 0.0D,
                Double.NaN, 0.0D, 0.0D, 4.0D, solidAt(0, 0, 0)));
        assertNull(RayTraceModel.trace(0.0D, 0.0D, 0.0D,
                1.0D, 0.0D, 0.0D, 0.0D, solidAt(0, 0, 0)));
        assertNull(RayTraceModel.trace(0.0D, 0.0D, 0.0D,
                1.0D, 0.0D, 0.0D, 4.0D, null));
    }

    @Test
    void normalizesVeryLargeAndVerySmallFiniteDirections() {
        RayTraceModel.BlockTester tester = solidAt(1, 0, 0);

        RayTraceModel.Hit large = RayTraceModel.trace(0.5D, 0.5D, 0.5D,
                Double.MAX_VALUE, 0.0D, 0.0D, 1.0D, tester);
        RayTraceModel.Hit small = RayTraceModel.trace(0.5D, 0.5D, 0.5D,
                1.0E-300D, 0.0D, 0.0D, 1.0D, tester);

        assertNotNull(large);
        assertEquals(0.5D, large.distance, 1.0E-9D);
        assertNotNull(small);
        assertEquals(0.5D, small.distance, 1.0E-9D);
    }

    @Test
    void stopsAfterMaximumNumberOfSteps() {
        RayTraceModel.Hit hit = RayTraceModel.trace(0.5D, 0.5D, 0.5D,
                1.0D, 0.0D, 0.0D, 2000.0D, solidAt(1025, 0, 0));

        assertNull(hit);
    }

    private static void assertFace(double dx, double dy, double dz,
                                   int x, int y, int z, int expectedFace) {
        RayTraceModel.Hit hit = RayTraceModel.trace(0.5D, 0.5D, 0.5D,
                dx, dy, dz, 2.0D, solidAt(x, y, z));
        assertNotNull(hit);
        assertEquals(expectedFace, hit.face);
    }

    private static RayTraceModel.BlockTester solidAt(final int targetX,
                                                      final int targetY,
                                                      final int targetZ) {
        return new RayTraceModel.BlockTester() {
            @Override
            public boolean isSolid(int x, int y, int z) {
                return x == targetX && y == targetY && z == targetZ;
            }
        };
    }
}
