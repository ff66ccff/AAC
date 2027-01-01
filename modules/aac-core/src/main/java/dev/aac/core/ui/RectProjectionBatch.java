package dev.aac.core.ui;

/**
 * Fixed-capacity 2D affine projection cache for one render thread. Reuse the
 * batch across frames and keep rectangle order stable for more cache hits.
 * Inputs are copied by value. Results live until the next project or clear.
 */
public final class RectProjectionBatch {
    private final float[] previous;
    private final float[] bounds;
    private final float[] matrix = new float[6];
    private int size;

    public RectProjectionBatch(int capacity) {
        if (capacity <= 0 || capacity > Integer.MAX_VALUE / 4) {
            throw new IllegalArgumentException("invalid rectangle capacity");
        }
        previous = new float[capacity * 4];
        bounds = new float[capacity * 4];
    }

    /**
     * Projects the first count rectangles (x0, y0, x1, y1) into axis-aligned
     * bounds. The transform has two rows (a, b, tx, c, d, ty), mapping (x, y)
     * to (a*x + b*y + tx, c*x + d*y + ty). Coordinates must be finite.
     * Returns the number of slots recomputed, not the number of results.
     */
    public int project(float[] rects, int count, float[] transform) {
        if (count < 0 || count > previous.length / 4 || count > rects.length / 4
                || transform.length != matrix.length) {
            throw new IllegalArgumentException("invalid rectangle count or transform size");
        }
        // Validate before writing so a rejected batch leaves the cache intact.
        checkFinite(transform, matrix.length);
        checkFinite(rects, count * 4);

        int reusableFloats = Math.min(size, count) * 4;
        for (int i = 0; i < matrix.length; i++) {
            if (matrix[i] != transform[i]) {
                System.arraycopy(transform, 0, matrix, 0, matrix.length);
                reusableFloats = 0;
                break;
            }
        }
        int changed = 0;
        for (int i = 0; i < count * 4; i += 4) {
            if (i < reusableFloats && previous[i] == rects[i] && previous[i + 1] == rects[i + 1]
                    && previous[i + 2] == rects[i + 2] && previous[i + 3] == rects[i + 3]) {
                continue;
            }
            System.arraycopy(rects, i, previous, i, 4);
            projectAxis(i, 0, i);
            projectAxis(i, 3, i + 1);
            changed++;
        }
        size = count;
        return changed;
    }

    // Each output axis is a sum of independent x and y terms. Pick the
    // extrema of each term, including for reflections, shear and rotation.
    private void projectAxis(int i, int row, int out) {
        float x0 = matrix[row] * previous[i];
        float x1 = matrix[row] * previous[i + 2];
        float y0 = matrix[row + 1] * previous[i + 1];
        float y1 = matrix[row + 1] * previous[i + 3];
        float offset = matrix[row + 2];
        bounds[out] = Math.min(x0, x1) + Math.min(y0, y1) + offset;
        bounds[out + 2] = Math.max(x0, x1) + Math.max(y0, y1) + offset;
    }

    public int size() {
        return size;
    }

    public void clear() {
        size = 0;
    }

    public float left(int index) {
        return bounds[offset(index)];
    }

    public float top(int index) {
        return bounds[offset(index) + 1];
    }

    public float right(int index) {
        return bounds[offset(index) + 2];
    }

    public float bottom(int index) {
        return bounds[offset(index) + 3];
    }

    private int offset(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("invalid rectangle index");
        }
        return index * 4;
    }

    private static void checkFinite(float[] values, int length) {
        for (int i = 0; i < length; i++) {
            if (!Float.isFinite(values[i])) {
                throw new IllegalArgumentException("expected finite values");
            }
        }
    }
}
