package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CameraMathTest {

    @Test
    void lookVectorFollowsMinecraftConvention() {
        double[] south = CameraMath.lookVector(0f, 0f);
        assertEquals(0.0, south[0], 1e-9);
        assertEquals(0.0, south[1], 1e-9);
        assertEquals(1.0, south[2], 1e-9);

        double[] west = CameraMath.lookVector(90f, 0f);
        assertEquals(-1.0, west[0], 1e-9);
        assertEquals(0.0, west[1], 1e-9);
        assertEquals(0.0, west[2], 1e-9);

        double[] down = CameraMath.lookVector(0f, 45f);
        assertEquals(0.0, down[0], 1e-9);
        assertEquals(-Math.sqrt(0.5), down[1], 1e-6);
        assertEquals(Math.sqrt(0.5), down[2], 1e-6);
    }

    @Test
    void viewMatrixMapsPointInFrontToNegativeZ() {
        double ex = 10.0, ey = 64.0, ez = -5.0;
        float[] view = CameraMath.viewMatrix(ex, ey, ez, 0f, 0f);
        double[] f = CameraMath.lookVector(0f, 0f);
        // A point 5 blocks in front of the camera along the view direction.
        float[] cam = CameraMath.transform(view, ex + f[0] * 5.0, ey + f[1] * 5.0, ez + f[2] * 5.0);
        assertEquals(0f, cam[0], 1e-4);
        assertEquals(0f, cam[1], 1e-4);
        assertEquals(-5f, cam[2], 1e-4);
        assertEquals(1f, cam[3], 1e-4);

        // Camera origin maps to the origin.
        float[] o = CameraMath.transform(view, ex, ey, ez);
        assertEquals(0f, o[0], 1e-4);
        assertEquals(0f, o[1], 1e-4);
        assertEquals(0f, o[2], 1e-4);

        // Yaw 90 looks toward -X: a point to the -X side is in front.
        float[] view90 = CameraMath.viewMatrix(0, 0, 0, 90f, 0f);
        float[] front = CameraMath.transform(view90, -5, 0, 0);
        assertEquals(-5f, front[2], 1e-4);
        assertEquals(0f, front[0], 1e-4);
    }

    @Test
    void perspectiveProjectsCenterToNdcCenter() {
        float[] proj = CameraMath.perspective(90f, 16f / 9f, 0.05f, 1000f);
        // Point 10 blocks straight ahead in camera space (z = -10).
        float[] clip = CameraMath.transform(proj, 0, 0, -10);
        assertEquals(0f, clip[0], 1e-5);
        assertEquals(0f, clip[1], 1e-5);
        assertEquals(10f, clip[3], 1e-4);
        // At 90 degree vertical FOV, y = -10 (up 10 blocks) maps to ndc y = 1.
        float[] top = CameraMath.transform(proj, 0, 10, -10);
        assertEquals(1f, top[1] / top[3], 1e-4);
        float[] side = CameraMath.transform(proj, 10 * (16f / 9f), 0, -10);
        assertEquals(1f, side[0] / side[3], 1e-3);
    }

    @Test
    void projectMapsEntityAheadToScreenCenter() {
        float[] view = CameraMath.viewMatrix(0, 64, 0, 0f, 0f);
        float[] proj = CameraMath.perspective(90f, 1f, 0.05f, 1000f);
        RenderMath.Projected p = RenderMath.project(new RenderMath.Vec3(0, 64, 10), view, proj, 0, 0, 200, 200);
        assertTrue(p.visible);
        assertEquals(100f, p.screenX, 1e-2);
        assertEquals(100f, p.screenY, 1e-2);
    }

    @Test
    void multiplyMatchesSequentialTransform() {
        float[] view = CameraMath.viewMatrix(3, 70, 7, 35f, -10f);
        float[] proj = CameraMath.perspective(70f, 2f, 0.05f, 500f);
        float[] combined = CameraMath.multiply(proj, view);
        float[] a = CameraMath.transform(proj, 0, 0, 0);
        // transform(proj, transform(view, p)) == transform(combined, p)
        float[] v = CameraMath.transform(view, 12, 68, 20);
        float[] clipDirect = new float[] {
                proj[0] * v[0] + proj[4] * v[1] + proj[8] * v[2] + proj[12] * v[3],
                proj[1] * v[0] + proj[5] * v[1] + proj[9] * v[2] + proj[13] * v[3],
                proj[2] * v[0] + proj[6] * v[1] + proj[10] * v[2] + proj[14] * v[3],
                proj[3] * v[0] + proj[7] * v[1] + proj[11] * v[2] + proj[15] * v[3]
        };
        float[] clipCombined = CameraMath.transform(combined, 12, 68, 20);
        for (int i = 0; i < 4; i++) assertEquals(clipDirect[i], clipCombined[i], 1e-2);
    }
}
