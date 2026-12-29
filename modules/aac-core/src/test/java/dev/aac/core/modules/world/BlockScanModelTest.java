package dev.aac.core.modules.world;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockScanModelTest {
    @Test
    void radiusZeroScansOnlyTheCenter() {
        List<BlockScanModel.Pos> positions = BlockScanModel.scan(4, 5, 6, 0,
                matchAll(), 10);

        assertEquals(1, positions.size());
        assertPosition(positions.get(0), 4, 5, 6);
    }

    @Test
    void smallScanUsesXThenYThenZOrderAndSphereBounds() {
        List<BlockScanModel.Pos> positions = BlockScanModel.scan(0, 0, 0, 1,
                matchAll(), 100);

        assertEquals(7, positions.size());
        assertPosition(positions.get(0), -1, 0, 0);
        assertPosition(positions.get(1), 0, -1, 0);
        assertPosition(positions.get(2), 0, 0, -1);
        assertPosition(positions.get(3), 0, 0, 0);
        assertPosition(positions.get(4), 0, 0, 1);
        assertPosition(positions.get(5), 0, 1, 0);
        assertPosition(positions.get(6), 1, 0, 0);
    }

    @Test
    void limitStopsAfterRequestedNumberOfMatches() {
        final int[] calls = new int[1];
        List<BlockScanModel.Pos> positions = BlockScanModel.scan(0, 0, 0, 2,
                new BlockScanModel.Scanner() {
                    @Override
                    public boolean matches(int x, int y, int z) {
                        calls[0]++;
                        return true;
                    }
                }, 3);

        assertEquals(3, positions.size());
        assertEquals(3, calls[0]);
    }

    @Test
    void negativeRadiusActsAsZero() {
        assertEquals(1, BlockScanModel.count(2, 3, 4, -9, matchAll()));
    }

    @Test
    void nullScannerAndNonPositiveLimitReturnEmptyLists() {
        assertTrue(BlockScanModel.scan(0, 0, 0, 2, null, 10).isEmpty());
        assertTrue(BlockScanModel.scan(0, 0, 0, 2, matchAll(), 0).isEmpty());
        assertTrue(BlockScanModel.scan(0, 0, 0, 2, matchAll(), -1).isEmpty());
    }

    @Test
    void spherePruningExcludesCornersAndCountUsesSameScan() {
        assertEquals(7, BlockScanModel.count(0, 0, 0, 1, matchAll()));
        assertEquals(0, BlockScanModel.scan(0, 0, 0, 1, new BlockScanModel.Scanner() {
            @Override
            public boolean matches(int x, int y, int z) {
                return x == 1 && y == 1 && z == 1;
            }
        }, 10).size());
    }

    @Test
    void distanceReturnsEuclideanLengthWithoutIntegerOverflow() {
        assertEquals(5.0, BlockScanModel.distance(0, 0, 0, 3, 4, 0), 0.000001);
        assertTrue(BlockScanModel.distance(Integer.MIN_VALUE, 0, 0,
                Integer.MAX_VALUE, 0, 0) > 4.0e9);
    }

    private static BlockScanModel.Scanner matchAll() {
        return new BlockScanModel.Scanner() {
            @Override
            public boolean matches(int x, int y, int z) {
                return true;
            }
        };
    }

    private static void assertPosition(BlockScanModel.Pos pos, int x, int y, int z) {
        assertNotNull(pos);
        assertEquals(x, pos.x);
        assertEquals(y, pos.y);
        assertEquals(z, pos.z);
    }
}
