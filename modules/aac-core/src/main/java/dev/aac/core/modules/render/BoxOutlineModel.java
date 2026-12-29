package dev.aac.core.modules.render;

/** Pure geometry helpers for projected axis-aligned box outlines. */
public final class BoxOutlineModel {
    private BoxOutlineModel() {
    }

    /** Returns the eight box corners, with the bottom layer before the top layer. */
    public static float[] corners(EspModel.EntityBox box) {
        return new float[] {
                (float) box.minX, (float) box.minY, (float) box.minZ,
                (float) box.maxX, (float) box.minY, (float) box.minZ,
                (float) box.maxX, (float) box.minY, (float) box.maxZ,
                (float) box.minX, (float) box.minY, (float) box.maxZ,
                (float) box.minX, (float) box.maxY, (float) box.minZ,
                (float) box.maxX, (float) box.maxY, (float) box.minZ,
                (float) box.maxX, (float) box.maxY, (float) box.maxZ,
                (float) box.minX, (float) box.maxY, (float) box.maxZ
        };
    }

    /** Returns the twelve outline edges as pairs of corner indices. */
    public static int[][] edges() {
        return new int[][] {
                {0, 1}, {1, 2}, {2, 3}, {3, 0},
                {4, 5}, {5, 6}, {6, 7}, {7, 4},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
    }

    /** Returns the world-space endpoints of all outline edges. */
    public static float[] edgeSegments(EspModel.EntityBox box) {
        float[] points = corners(box);
        int[][] edgeIndexes = edges();
        float[] segments = new float[edgeIndexes.length * 6];
        for (int i = 0; i < edgeIndexes.length; i++) {
            int first = edgeIndexes[i][0] * 3;
            int second = edgeIndexes[i][1] * 3;
            int offset = i * 6;
            segments[offset] = points[first];
            segments[offset + 1] = points[first + 1];
            segments[offset + 2] = points[first + 2];
            segments[offset + 3] = points[second];
            segments[offset + 4] = points[second + 1];
            segments[offset + 5] = points[second + 2];
        }
        return segments;
    }

    /** Projects visible outline edges into screen-space line segments. */
    public static float[] projectEdgeSegments(EspModel.EntityBox box, float[] modelView,
            float[] projection, int screenW, int screenH) {
        if (box == null || screenW <= 0 || screenH <= 0) {
            return new float[0];
        }
        float[] points = corners(box);
        int[][] edgeIndexes = edges();
        float[] projected = new float[edgeIndexes.length * 4];
        int count = 0;
        for (int i = 0; i < edgeIndexes.length; i++) {
            int first = edgeIndexes[i][0] * 3;
            int second = edgeIndexes[i][1] * 3;
            RenderMath.Projected start = RenderMath.project(
                    new RenderMath.Vec3(points[first], points[first + 1], points[first + 2]),
                    modelView, projection, 0, 0, screenW, screenH);
            RenderMath.Projected end = RenderMath.project(
                    new RenderMath.Vec3(points[second], points[second + 1], points[second + 2]),
                    modelView, projection, 0, 0, screenW, screenH);
            if (!start.visible || !end.visible) {
                continue;
            }
            int offset = count * 4;
            projected[offset] = start.screenX;
            projected[offset + 1] = start.screenY;
            projected[offset + 2] = end.screenX;
            projected[offset + 3] = end.screenY;
            count++;
        }
        float[] result = new float[count * 4];
        System.arraycopy(projected, 0, result, 0, result.length);
        return result;
    }
}
