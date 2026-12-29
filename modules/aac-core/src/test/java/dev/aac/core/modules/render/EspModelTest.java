package dev.aac.core.modules.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EspModelTest {
    private static final float[] IDENTITY = new float[] {
            1.0F, 0.0F, 0.0F, 0.0F,
            0.0F, 1.0F, 0.0F, 0.0F,
            0.0F, 0.0F, 1.0F, 0.0F,
            0.0F, 0.0F, 0.0F, 1.0F
    };
    private static final float[] ORTHOGRAPHIC = new float[] {
            0.5F, 0.0F, 0.0F, 0.0F,
            0.0F, 0.5F, 0.0F, 0.0F,
            0.0F, 0.0F, -1.0F, 0.0F,
            0.0F, 0.0F, 0.0F, 1.0F
    };

    @Test
    void entityBoxUsesDimensionsAndDefaults() {
        EspModel.EntityBox box = EspModel.entityBox(2.0D, 3.0D, 4.0D, 2.0D, 5.0D);
        assertEquals(1.0D, box.minX);
        assertEquals(3.0D, box.minY);
        assertEquals(3.0D, box.minZ);
        assertEquals(3.0D, box.maxX);
        assertEquals(8.0D, box.maxY);
        assertEquals(5.0D, box.maxZ);

        EspModel.EntityBox defaults = EspModel.entityBox(0.0D, 1.0D, 0.0D, 0.0D, -1.0D);
        assertEquals(-0.3D, defaults.minX, 1.0e-6D);
        assertEquals(1.0D, defaults.minY);
        assertEquals(-0.3D, defaults.minZ, 1.0e-6D);
        assertEquals(0.3D, defaults.maxX, 1.0e-6D);
        assertEquals(2.8D, defaults.maxY, 1.0e-6D);
        assertEquals(0.3D, defaults.maxZ, 1.0e-6D);
    }

    @Test
    void projectBoxProjectsEightCornersAndAppliesDefaultDimensions() {
        EspModel.ScreenRect rect = EspModel.projectBox(0.0D, 0.0D, -3.0D,
                2.0D, 2.0D, IDENTITY, ORTHOGRAPHIC, 800, 600);
        assertTrue(rect.valid);
        assertEquals(200.0F, rect.x, 0.001F);
        assertEquals(0.0F, rect.y, 0.001F);
        assertEquals(400.0F, rect.width, 0.001F);
        assertEquals(300.0F, rect.height, 0.001F);
        assertEquals(600.0F, rect.right(), 0.001F);
        assertEquals(300.0F, rect.bottom(), 0.001F);
        assertEquals(400.0F, rect.centerX(), 0.001F);
        assertEquals(150.0F, rect.centerY(), 0.001F);

        EspModel.ScreenRect defaultRect = EspModel.projectBox(0.0D, 0.0D, -3.0D,
                -1.0D, 0.0D, IDENTITY, ORTHOGRAPHIC, 800, 600);
        assertTrue(defaultRect.valid);
        assertEquals(120.0F, defaultRect.width, 0.001F);
        assertEquals(270.0F, defaultRect.height, 0.001F);
    }

    @Test
    void projectBoxRejectsInvalidProjectionInputsAndNonPositiveDepth() {
        assertFalse(EspModel.projectBox(0.0D, 0.0D, -3.0D, 1.0D, 1.0D,
                IDENTITY, null, 800, 600).valid);
        assertFalse(EspModel.projectBox(0.0D, 0.0D, -3.0D, 1.0D, 1.0D,
                null, ORTHOGRAPHIC, 800, 600).valid);
        assertFalse(EspModel.projectBox(0.0D, 0.0D, 0.0D, 1.0D, 1.0D,
                IDENTITY, new float[16], 800, 600).valid);
        EspModel.ScreenRect invalid = EspModel.projectBox(0.0D, 0.0D, -3.0D, 1.0D, 1.0D,
                IDENTITY, new float[15], 800, 600);
        assertFalse(invalid.valid);
        assertEquals(0.0F, invalid.x);
        assertEquals(0.0F, invalid.y);
        assertEquals(0.0F, invalid.width);
        assertEquals(0.0F, invalid.height);
    }

    @Test
    void colorForDistanceInterpolatesArgbAndClampsEndpoints() {
        int near = 0xFF000000;
        int far = 0xFFFFFFFF;
        assertEquals(near, EspModel.colorForDistance(0.0D, near, far, 10.0D));
        assertEquals(0xFF808080, EspModel.colorForDistance(5.0D, near, far, 10.0D));
        assertEquals(far, EspModel.colorForDistance(10.0D, near, far, 10.0D));
        assertEquals(far, EspModel.colorForDistance(3.0D, near, far, 0.0D));
        assertEquals(far, EspModel.colorForDistance(-1.0D, near, far, -2.0D));
    }

    @Test
    void tracerLineStartsAtBottomCenterForAnyTarget() {
        assertArrayEquals(new float[] {400.0F, 600.0F, 400.0F, 300.0F},
                EspModel.tracerLine(800.0F, 600.0F, 400, 300));
        assertArrayEquals(new float[] {400.0F, 600.0F, 0.0F, 0.0F},
                EspModel.tracerLine(800.0F, 600.0F, 0, 0));
        assertArrayEquals(new float[] {400.0F, 600.0F, -10.0F, -20.0F},
                EspModel.tracerLine(800.0F, 600.0F, -10, -20));
    }

    @Test
    void viewportContainsHalfOpenEdges() {
        EspModel.Viewport viewport = new EspModel.Viewport(800, 600);
        assertTrue(viewport.contains(0.0F, 0.0F));
        assertTrue(viewport.contains(799.999F, 599.999F));
        assertFalse(viewport.contains(800.0F, 100.0F));
        assertFalse(viewport.contains(100.0F, 600.0F));
        assertFalse(viewport.contains(-0.001F, 100.0F));
        assertFalse(viewport.contains(100.0F, -0.001F));
    }
}
