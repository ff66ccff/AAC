package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests distance and view-space culling calculations. */
class RenderCullingModelTest {
    @Test
    void rangeIncludesBoundaryAndRejectsOutsideOrNonPositiveMaximum() {
        assertTrue(RenderCullingModel.inRange(3.0D, 4.0D, 0.0D, 5.0D));
        assertFalse(RenderCullingModel.inRange(3.0D, 4.01D, 0.0D, 5.0D));
        assertFalse(RenderCullingModel.inRange(0.0D, 0.0D, 0.0D, 0.0D));
        assertFalse(RenderCullingModel.inRange(0.0D, 0.0D, 0.0D, -1.0D));
    }

    @Test
    void viewSpaceUsesColumnMajorMatrixAndCameraRelativeCoordinates() {
        float[] view = new float[] {
                1.0F, 0.0F, 0.0F, 0.0F,
                0.0F, 1.0F, 0.0F, 0.0F,
                0.0F, 0.0F, 1.0F, 0.0F,
                10.0F, -2.0F, 3.0F, 1.0F
        };
        assertArrayEquals(new double[] {22.0D, 1.0D, 10.0D},
                RenderCullingModel.viewSpace(view, 13.0D, 7.0D, 12.0D,
                        1.0D, 4.0D, 5.0D), 1.0e-6D);
    }

    @Test
    void viewSpacePreservesLeftRightSymmetry() {
        float[] view = new float[] {
                1.0F, 0.0F, 0.0F, 0.0F,
                0.0F, 1.0F, 0.0F, 0.0F,
                0.0F, 0.0F, 1.0F, 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F
        };
        double left = RenderCullingModel.viewSpace(view, -2.0D, 0.0D, -5.0D,
                0.0D, 0.0D, 0.0D)[0];
        double right = RenderCullingModel.viewSpace(view, 2.0D, 0.0D, -5.0D,
                0.0D, 0.0D, 0.0D)[0];
        assertEquals(-left, right, 1.0e-6D);
    }

    @Test
    void frontCheckUsesNegativeZAndIncludesNearBoundary() {
        assertTrue(RenderCullingModel.inFront(-1.0D, 1.0D));
        assertTrue(RenderCullingModel.inFront(-2.0D, 1.0D));
        assertFalse(RenderCullingModel.inFront(-0.99D, 1.0D));
        assertFalse(RenderCullingModel.inFront(1.0D, 1.0D));
    }

    @Test
    void visibleRequiresRangeAndCameraFront() {
        float[] identity = new float[] {
                1.0F, 0.0F, 0.0F, 0.0F,
                0.0F, 1.0F, 0.0F, 0.0F,
                0.0F, 0.0F, 1.0F, 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F
        };
        assertTrue(RenderCullingModel.visible(identity, identity, 0.0D, 0.0D, -5.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 5.0D));
        assertFalse(RenderCullingModel.visible(identity, identity, 0.0D, 0.0D, -6.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 5.0D));
        assertFalse(RenderCullingModel.visible(identity, identity, 0.0D, 0.0D, 1.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 5.0D));
    }

    @Test
    void capClampsBelowZeroAndAboveMaximum() {
        assertEquals(0, RenderCullingModel.cap(-3, 10));
        assertEquals(4, RenderCullingModel.cap(4, 10));
        assertEquals(10, RenderCullingModel.cap(15, 10));
        assertEquals(0, RenderCullingModel.cap(5, -1));
    }
}
