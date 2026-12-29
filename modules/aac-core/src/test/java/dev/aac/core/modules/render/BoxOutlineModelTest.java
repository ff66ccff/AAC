package dev.aac.core.modules.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class BoxOutlineModelTest {
    private static final EspModel.EntityBox BOX = new EspModel.EntityBox(-1.5, -2, -3, 4, 5, 6);
    private static final float[] IDENTITY = {
            1, 0, 0, 0,
            0, 1, 0, 0,
            0, 0, 1, 0,
            0, 0, 0, 1
    };
    private static final float[] PERSPECTIVE = {
            1, 0, 0, 0,
            0, 1, 0, 0,
            0, 0, -2, -1,
            0, 0, -3, 0
    };

    @Test
    void cornersListBottomThenTopInMatchingOrder() {
        float[] corners = BoxOutlineModel.corners(BOX);
        assertEquals(24, corners.length);
        assertArrayEquals(new float[] {
                -1.5F, -2, -3, 4, -2, -3, 4, -2, 6, -1.5F, -2, 6,
                -1.5F, 5, -3, 4, 5, -3, 4, 5, 6, -1.5F, 5, 6
        }, corners);
    }

    @Test
    void edgesFollowRingAndVerticalOrderAndMeetThreeTimesAtEachCorner() {
        int[][] edges = BoxOutlineModel.edges();
        assertEquals(12, edges.length);
        int[] degree = new int[8];
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            assertArrayEquals(new int[] {i, next}, edges[i]);
            assertArrayEquals(new int[] {i + 4, next + 4}, edges[i + 4]);
            assertArrayEquals(new int[] {i, i + 4}, edges[i + 8]);
        }
        for (int[] edge : edges) {
            degree[edge[0]]++;
            degree[edge[1]]++;
        }
        assertArrayEquals(new int[] {3, 3, 3, 3, 3, 3, 3, 3}, degree);
    }

    @Test
    void changingReturnedEdgesLeavesFutureOutlinesIntact() {
        int[][] edges = BoxOutlineModel.edges();
        edges[0][0] = 7;
        assertArrayEquals(new int[] {0, 1}, BoxOutlineModel.edges()[0]);
    }

    @Test
    void edgeSegmentsPackTwoXyzTriplesPerEdge() {
        float[] segments = BoxOutlineModel.edgeSegments(BOX);
        assertEquals(12 * 6, segments.length);
        assertArrayEquals(new float[] {-1.5F, -2, -3, 4, -2, -3}, Arrays.copyOf(segments, 6));
        float[] corners = BoxOutlineModel.corners(BOX);
        int offset = 0;
        for (int[] edge : BoxOutlineModel.edges()) {
            for (int index : edge) {
                for (int axis = 0; axis < 3; axis++) {
                    assertEquals(corners[index * 3 + axis], segments[offset++]);
                }
            }
        }
    }

    @Test
    void orthographicProjectionKeepsAllTwelveEdgesInOrder() {
        float[] orthographic = {
                0.5F, 0, 0, 0,
                0, 0.25F, 0, 0,
                0, 0, -0.25F, 0,
                0, 0, 0, 1
        };
        EspModel.EntityBox box = new EspModel.EntityBox(-1, -2, -3, 1, 2, -1);
        float[] segments = BoxOutlineModel.projectEdgeSegments(box, IDENTITY, orthographic, 800, 600);
        assertEquals(12 * 4, segments.length);
        assertArrayEquals(new float[] {
                200, 450, 600, 450, 600, 450, 600, 450,
                600, 450, 200, 450, 200, 450, 200, 450,
                200, 150, 600, 150, 600, 150, 600, 150,
                600, 150, 200, 150, 200, 150, 200, 150,
                200, 450, 200, 150, 600, 450, 600, 150,
                600, 450, 600, 150, 200, 450, 200, 150
        }, segments);
    }

    @Test
    void projectionPreservesSubBlockWidthWhenCameraIsFarFromOrigin() {
        float[] modelView = IDENTITY.clone();
        modelView[12] = -16777216.0F;
        // At 2^24 both X coordinates round to the same float before camera translation.
        EspModel.EntityBox box = new EspModel.EntityBox(16777216.25, -0.5, -2, 16777216.75, 0.5, -1);
        float[] segments = BoxOutlineModel.projectEdgeSegments(box, modelView, PERSPECTIVE, 800, 600);
        assertEquals(12 * 4, segments.length);
        assertArrayEquals(new float[] {450, 375, 550, 375, 550, 375, 700, 450},
                Arrays.copyOf(segments, 8));
    }

    @Test
    void projectionSkipsEdgesWithEitherEndpointBehindCamera() {
        EspModel.EntityBox box = new EspModel.EntityBox(-1, -1, -2, 1, 1, 2);
        float[] segments = BoxOutlineModel.projectEdgeSegments(box, IDENTITY, PERSPECTIVE, 800, 600);
        assertArrayEquals(new float[] {
                200, 450, 600, 450, 200, 150, 600, 150,
                200, 450, 200, 150, 600, 450, 600, 150
        }, segments);
    }

    @Test
    void projectionReturnsEmptyArrayForBoxBehindCamera() {
        EspModel.EntityBox box = new EspModel.EntityBox(-1, -1, 1, 1, 1, 2);
        float[] segments = BoxOutlineModel.projectEdgeSegments(box, IDENTITY, PERSPECTIVE, 800, 600);
        assertEquals(0, segments.length);
    }
}
