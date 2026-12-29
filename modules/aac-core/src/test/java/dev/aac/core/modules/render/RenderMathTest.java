package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RenderMathTest {
    private static final float[] IDENTITY = {
            1.0F, 0.0F, 0.0F, 0.0F,
            0.0F, 1.0F, 0.0F, 0.0F,
            0.0F, 0.0F, 1.0F, 0.0F,
            0.0F, 0.0F, 0.0F, 1.0F
    };

    @Test
    void interpolatesEndpointsMiddleAndClampsPartialTicks() {
        RenderMath.Vec3 start = new RenderMath.Vec3(1.0D, 2.0D, 3.0D);
        RenderMath.Vec3 end = new RenderMath.Vec3(5.0D, 10.0D, -1.0D);
        assertEquals(start, RenderMath.interpolate(start, end, 0.0F));
        assertEquals(end, RenderMath.interpolate(start, end, 1.0F));
        assertEquals(new RenderMath.Vec3(3.0D, 6.0D, 1.0D), RenderMath.interpolate(start, end, 0.5F));
        assertEquals(start, RenderMath.interpolate(start, end, -2.0F));
        assertEquals(end, RenderMath.interpolate(start, end, 2.0F));
    }

    @Test
    void projectsIdentityCoordinatesAndViewportOffset() {
        RenderMath.Projected center = RenderMath.projectIdentity(new RenderMath.Vec3(0.0D, 0.0D, 0.0D), 200, 100);
        assertTrue(center.visible);
        assertEquals(100.0F, center.screenX, 0.001F);
        assertEquals(50.0F, center.screenY, 0.001F);

        RenderMath.Projected right = RenderMath.projectIdentity(new RenderMath.Vec3(0.5D, 0.0D, 0.0D), 200, 100);
        assertEquals(150.0F, right.screenX, 0.001F);
        assertEquals(50.0F, right.screenY, 0.001F);

        RenderMath.Projected up = RenderMath.projectIdentity(new RenderMath.Vec3(0.0D, 0.5D, 0.0D), 200, 100);
        assertEquals(100.0F, up.screenX, 0.001F);
        assertEquals(25.0F, up.screenY, 0.001F);

        RenderMath.Projected leftDown = RenderMath.projectIdentity(new RenderMath.Vec3(-0.5D, -0.5D, 0.0D), 200, 100);
        assertEquals(50.0F, leftDown.screenX, 0.001F);
        assertEquals(75.0F, leftDown.screenY, 0.001F);

        RenderMath.Projected rightUp = RenderMath.projectIdentity(new RenderMath.Vec3(0.5D, 0.5D, 0.0D), 200, 100);
        assertEquals(150.0F, rightUp.screenX, 0.001F);
        assertEquals(25.0F, rightUp.screenY, 0.001F);
        RenderMath.Projected leftUp = RenderMath.projectIdentity(new RenderMath.Vec3(-0.5D, 0.5D, 0.0D), 200, 100);
        assertEquals(50.0F, leftUp.screenX, 0.001F);
        assertEquals(25.0F, leftUp.screenY, 0.001F);
        RenderMath.Projected rightDown = RenderMath.projectIdentity(new RenderMath.Vec3(0.5D, -0.5D, 0.0D), 200, 100);
        assertEquals(150.0F, rightDown.screenX, 0.001F);
        assertEquals(75.0F, rightDown.screenY, 0.001F);

        RenderMath.Projected offset = RenderMath.project(new RenderMath.Vec3(0.0D, 0.0D, 0.0D),
                IDENTITY, IDENTITY, 7, 11, 200, 100);
        assertEquals(107.0F, offset.screenX, 0.001F);
        assertEquals(61.0F, offset.screenY, 0.001F);
    }

    @Test
    void rejectsNonPositiveClipWAndInvalidMatrices() {
        float[] negativeW = IDENTITY.clone();
        negativeW[15] = -1.0F;
        assertInvisible(RenderMath.project(new RenderMath.Vec3(0.0D, 0.0D, 0.0D),
                IDENTITY, negativeW, 0, 0, 100, 100));
        float[] tooSmallW = IDENTITY.clone();
        tooSmallW[15] = 1.0e-6F;
        assertInvisible(RenderMath.project(new RenderMath.Vec3(0.0D, 0.0D, 0.0D),
                IDENTITY, tooSmallW, 0, 0, 100, 100));
        assertInvisible(RenderMath.project(new RenderMath.Vec3(0.0D, 0.0D, 0.0D),
                IDENTITY, null, 0, 0, 100, 100));
        assertInvisible(RenderMath.project(new RenderMath.Vec3(0.0D, 0.0D, 0.0D),
                new float[15], IDENTITY, 0, 0, 100, 100));
    }

    @Test
    void expandsBoxAndMeasuresDistance() {
        assertArrayEquals(new float[] {-1.0F, 0.0F, 1.0F, 4.0F, 5.0F, 6.0F},
                RenderMath.expandBox(0.0F, 1.0F, 2.0F, 3.0F, 4.0F, 5.0F, 1.0F));
        assertArrayEquals(new float[] {1.0F, 2.0F, 3.0F, 2.0F, 3.0F, 4.0F},
                RenderMath.expandBox(0.0F, 1.0F, 2.0F, 3.0F, 4.0F, 5.0F, -1.0F));
        assertEquals(5.0D, RenderMath.distance(new RenderMath.Vec3(1.0D, 2.0D, 3.0D),
                new RenderMath.Vec3(4.0D, 6.0D, 3.0D)), 0.0001D);
    }

    @Test
    void checksAllFrustumAxesAndPositiveW() {
        assertTrue(RenderMath.inFrustum(new float[] {0.0F, 0.0F, 0.0F, 1.0F}));
        assertFalse(RenderMath.inFrustum(new float[] {1.1F, 0.0F, 0.0F, 1.0F}));
        assertFalse(RenderMath.inFrustum(new float[] {0.0F, -1.1F, 0.0F, 1.0F}));
        assertFalse(RenderMath.inFrustum(new float[] {0.0F, 0.0F, 1.1F, 1.0F}));
        assertFalse(RenderMath.inFrustum(new float[] {0.0F, 0.0F, 0.0F, 0.0F}));
        assertFalse(RenderMath.inFrustum(new float[] {0.0F, 0.0F, 0.0F, -1.0F}));
    }

    @Test
    void vec3HasValueEqualityHashAndLerp() {
        RenderMath.Vec3 first = new RenderMath.Vec3(1.0D, 2.0D, 3.0D);
        RenderMath.Vec3 same = new RenderMath.Vec3(1.0D, 2.0D, 3.0D);
        assertEquals(first, same);
        assertEquals(first.hashCode(), same.hashCode());
        assertNotEquals(first, new RenderMath.Vec3(1.0D, 2.0D, 4.0D));
        assertEquals(new RenderMath.Vec3(2.0D, 3.0D, 4.0D), first.lerp(new RenderMath.Vec3(3.0D, 4.0D, 5.0D), 0.5F));
        assertEquals("Vec3{x=1.0, y=2.0, z=3.0}", first.toString());
    }

    private static void assertInvisible(RenderMath.Projected projected) {
        assertFalse(projected.visible);
        assertEquals(0.0F, projected.screenX);
        assertEquals(0.0F, projected.screenY);
        assertEquals(-1.0F, projected.depth);
    }
}
