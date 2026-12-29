package dev.aac.core.modules.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BoxOutlineModelTest {

    @Test
    void cornersUseBottomThenTopLayerOrder() {
        EspModel.EntityBox box = new EspModel.EntityBox(-1.0D, 2.0D, -3.0D,
                4.0D, 6.0D, 5.0D);

        assertArrayEquals(new float[] {
                -1.0F, 2.0F, -3.0F,
                4.0F, 2.0F, -3.0F,
                4.0F, 2.0F, 5.0F,
                -1.0F, 2.0F, 5.0F,
                -1.0F, 6.0F, -3.0F,
                4.0F, 6.0F, -3.0F,
                4.0F, 6.0F, 5.0F,
                -1.0F, 6.0F, 5.0F
        }, BoxOutlineModel.corners(box), 0.0F);
    }

    @Test
    void edgesContainTwelveExpectedPairsAndCoverEveryCorner() {
        int[][] edges = BoxOutlineModel.edges();
        boolean[] covered = new boolean[8];
        int[][] expected = new int[][] {
                {0, 1}, {1, 2}, {2, 3}, {3, 0},
                {4, 5}, {5, 6}, {6, 7}, {7, 4},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };

        assertEquals(12, edges.length);
        for (int i = 0; i < edges.length; i++) {
            assertArrayEquals(expected[i], edges[i]);
            assertTrue(edges[i][0] >= 0 && edges[i][0] < 8);
            assertTrue(edges[i][1] >= 0 && edges[i][1] < 8);
            covered[edges[i][0]] = true;
            covered[edges[i][1]] = true;
        }
        for (int i = 0; i < covered.length; i++) {
            assertTrue(covered[i], "corner " + i + " is not covered");
        }
    }

    @Test
    void edgeSegmentsHaveSixValuesPerEdgeAndStartWithBottomFrontEdge() {
        EspModel.EntityBox box = new EspModel.EntityBox(1.0D, 2.0D, 3.0D,
                5.0D, 7.0D, 11.0D);

        float[] segments = BoxOutlineModel.edgeSegments(box);

        assertEquals(72, segments.length);
        assertArrayEquals(new float[] {1.0F, 2.0F, 3.0F, 5.0F, 2.0F, 3.0F},
                new float[] {segments[0], segments[1], segments[2],
                        segments[3], segments[4], segments[5]}, 0.0F);
    }

    @Test
    void projectEdgeSegmentsUsesOrthographicScreenCoordinates() {
        EspModel.EntityBox box = new EspModel.EntityBox(0.0D, 0.0D, 0.0D,
                2.0D, 2.0D, 2.0D);
        float[] identity = new float[] {
                1.0F, 0.0F, 0.0F, 0.0F,
                0.0F, 1.0F, 0.0F, 0.0F,
                0.0F, 0.0F, 1.0F, 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F
        };
        float[] orthographic = new float[] {
                0.5F, 0.0F, 0.0F, 0.0F,
                0.0F, 0.5F, 0.0F, 0.0F,
                0.0F, 0.0F, -1.0F, 0.0F,
                -1.0F, -1.0F, 0.0F, 1.0F
        };

        float[] segments = BoxOutlineModel.projectEdgeSegments(box, identity, orthographic,
                200, 100);

        assertEquals(12, segments.length / 4);
        assertArrayEquals(new float[] {
                0.0F, 100.0F, 100.0F, 100.0F,
                100.0F, 100.0F, 100.0F, 100.0F,
                100.0F, 100.0F, 0.0F, 100.0F,
                0.0F, 100.0F, 0.0F, 100.0F,
                0.0F, 50.0F, 100.0F, 50.0F,
                100.0F, 50.0F, 100.0F, 50.0F,
                100.0F, 50.0F, 0.0F, 50.0F,
                0.0F, 50.0F, 0.0F, 50.0F,
                0.0F, 100.0F, 0.0F, 50.0F,
                100.0F, 100.0F, 100.0F, 50.0F,
                100.0F, 100.0F, 100.0F, 50.0F,
                0.0F, 100.0F, 0.0F, 50.0F
        }, segments, 0.0F);
    }
}
