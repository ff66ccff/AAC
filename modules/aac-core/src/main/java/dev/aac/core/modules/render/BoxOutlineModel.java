package dev.aac.core.modules.render;

import java.util.Arrays;

/** Builds world-space and screen-space outlines for entity boxes. */
public final class BoxOutlineModel {
    private static final int[][] EDGES = {
            {0, 1}, {1, 2}, {2, 3}, {3, 0},
            {4, 5}, {5, 6}, {6, 7}, {7, 4},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };

    private BoxOutlineModel() {
    }

    /** Returns eight XYZ triples in bottom ring order followed by the matching top ring. */
    public static float[] corners(EspModel.EntityBox box) {
        double[] coordinates = cornerCoordinates(box);
        float[] result = new float[coordinates.length];
        for (int i = 0; i < coordinates.length; i++) {
            result[i] = (float) coordinates[i];
        }
        return result;
    }

    /** Returns independent endpoint pairs for the bottom, top and vertical edges. */
    public static int[][] edges() {
        int[][] result = new int[EDGES.length][];
        for (int i = 0; i < EDGES.length; i++) {
            result[i] = EDGES[i].clone();
        }
        return result;
    }

    /** Returns 12 pairs of XYZ triples (72 floats) in the order of {@link #edges()}. */
    public static float[] edgeSegments(EspModel.EntityBox box) {
        float[] points = corners(box);
        float[] segments = new float[EDGES.length * 6];
        int offset = 0;
        for (int[] edge : EDGES) {
            for (int index : edge) {
                System.arraycopy(points, index * 3, segments, offset, 3);
                offset += 3;
            }
        }
        return segments;
    }

    /** Returns XY endpoint pairs in edge order, omitting edges with either endpoint invisible. */
    public static float[] projectEdgeSegments(EspModel.EntityBox box, float[] modelView,
            float[] projection, int screenW, int screenH) {
        double[] coordinates = cornerCoordinates(box);
        RenderMath.Projected[] points = new RenderMath.Projected[8];
        for (int i = 0; i < points.length; i++) {
            int start = i * 3;
            RenderMath.Vec3 corner = new RenderMath.Vec3(coordinates[start],
                    coordinates[start + 1], coordinates[start + 2]);
            points[i] = RenderMath.project(corner, modelView, projection, 0, 0, screenW, screenH);
        }

        float[] segments = new float[EDGES.length * 4];
        int offset = 0;
        for (int[] edge : EDGES) {
            RenderMath.Projected a = points[edge[0]];
            RenderMath.Projected b = points[edge[1]];
            if (!a.visible || !b.visible) {
                continue;
            }
            segments[offset++] = a.screenX;
            segments[offset++] = a.screenY;
            segments[offset++] = b.screenX;
            segments[offset++] = b.screenY;
        }
        return offset == segments.length ? segments : Arrays.copyOf(segments, offset);
    }

    private static double[] cornerCoordinates(EspModel.EntityBox box) {
        return new double[] {
                box.minX, box.minY, box.minZ,
                box.maxX, box.minY, box.minZ,
                box.maxX, box.minY, box.maxZ,
                box.minX, box.minY, box.maxZ,
                box.minX, box.maxY, box.minZ,
                box.maxX, box.maxY, box.minZ,
                box.maxX, box.maxY, box.maxZ,
                box.minX, box.maxY, box.maxZ
        };
    }
}
