package dev.aac.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Random;

import org.junit.jupiter.api.Test;

class RectProjectionBatchTest {
    private final float[] transform = {2, 0, 10, 0, -3, 20};
    private final float[] rects = {1, 2, 3, 4, 3, 4, -1, 4};

    @Test
    void reprojectsOnlyChangedSlotsAndInvalidatesOnTransformChange() {
        RectProjectionBatch batch = new RectProjectionBatch(2);
        assertEquals(2, batch.project(rects, 2, transform));
        assertEquals(2, batch.size());
        assertBounds(batch, 0, 12, 8, 16, 14);
        assertBounds(batch, 1, 8, 8, 16, 8);
        assertEquals(0, batch.project(rects.clone(), 2, transform.clone()));

        rects[2] = 5;
        assertEquals(1, batch.project(rects, 2, transform));
        assertBounds(batch, 0, 12, 8, 20, 14);
        transform[2] = 0;
        assertEquals(2, batch.project(rects, 2, transform));
        assertBounds(batch, 0, 2, 8, 10, 14);
        assertBounds(batch, 1, -2, 8, 6, 8);
    }

    @Test
    void droppedAndClearedSlotsAreNeitherReadableNorReused() {
        RectProjectionBatch batch = new RectProjectionBatch(2);
        batch.project(rects, 2, transform);
        assertEquals(0, batch.project(rects, 1, transform));
        assertThrows(IndexOutOfBoundsException.class, () -> batch.left(1));
        assertEquals(1, batch.project(rects, 2, transform));
        batch.clear();
        assertEquals(0, batch.size());
        assertThrows(IndexOutOfBoundsException.class, () -> batch.top(0));
        assertEquals(2, batch.project(rects, 2, transform));
        assertEquals(0, batch.project(rects, 0, transform));
        assertEquals(0, batch.size());
    }

    @Test
    void matchesFourCornerReferenceForAffineTransforms() {
        Random random = new Random(42);
        RectProjectionBatch batch = new RectProjectionBatch(2);
        for (int trial = 0; trial < 100; trial++) {
            for (int i = 0; i < transform.length; i++) {
                transform[i] = random.nextFloat() * 4 - 2;
            }
            for (int i = 0; i < rects.length; i++) {
                rects[i] = random.nextFloat() * 100 - 50;
            }
            batch.project(rects, 2, transform);
            for (int i = 0; i < 2; i++) {
                float left = Float.POSITIVE_INFINITY, top = Float.POSITIVE_INFINITY;
                float right = Float.NEGATIVE_INFINITY, bottom = Float.NEGATIVE_INFINITY;
                for (int corner = 0; corner < 4; corner++) {
                    float x = rects[i * 4 + (corner & 2)];
                    float y = rects[i * 4 + 1 + (corner & 1) * 2];
                    float px = transform[0] * x + transform[1] * y + transform[2];
                    float py = transform[3] * x + transform[4] * y + transform[5];
                    left = Math.min(left, px);
                    top = Math.min(top, py);
                    right = Math.max(right, px);
                    bottom = Math.max(bottom, py);
                }
                assertBounds(batch, i, left, top, right, bottom);
            }
        }
    }

    @Test
    void rejectsBadBatchesWithoutChangingTheLastResult() {
        assertThrows(IllegalArgumentException.class, () -> new RectProjectionBatch(0));
        RectProjectionBatch batch = new RectProjectionBatch(2);
        batch.project(rects, 2, transform);
        assertThrows(IllegalArgumentException.class, () -> batch.project(rects, -1, transform));
        assertThrows(IllegalArgumentException.class, () -> batch.project(new float[12], 3, transform));
        assertThrows(IllegalArgumentException.class, () -> batch.project(rects, 2, new float[5]));
        assertThrows(IllegalArgumentException.class, () -> batch.project(new float[7], 2, transform));
        assertThrows(IndexOutOfBoundsException.class, () -> batch.bottom(-1));
        rects[0] = 10;
        rects[7] = Float.NaN;
        assertThrows(IllegalArgumentException.class, () -> batch.project(rects, 2, transform));
        assertBounds(batch, 0, 12, 8, 16, 14);
    }

    private static void assertBounds(RectProjectionBatch batch, int index,
            float left, float top, float right, float bottom) {
        assertEquals(left, batch.left(index));
        assertEquals(top, batch.top(index));
        assertEquals(right, batch.right(index));
        assertEquals(bottom, batch.bottom(index));
    }
}
