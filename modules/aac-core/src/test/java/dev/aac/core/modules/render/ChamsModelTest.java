package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests pure chams model rendering decisions. */
class ChamsModelTest {
    @Test
    void visibilityColorSelectsVisibleAndHiddenColorsForEveryType() {
        int visibleColor = 0xFF123456;
        int hiddenColor = 0x80432109;
        ChamsModel.RenderType[] types = ChamsModel.RenderType.values();
        for (ChamsModel.RenderType type : types) {
            assertEquals(visibleColor,
                    ChamsModel.visibilityColor(type, true, visibleColor, hiddenColor));
            assertEquals(hiddenColor,
                    ChamsModel.visibilityColor(type, false, visibleColor, hiddenColor));
        }
    }

    @Test
    void useTextureOnlyForTexturedType() {
        assertFalse(ChamsModel.useTexture(ChamsModel.RenderType.FLAT));
        assertTrue(ChamsModel.useTexture(ChamsModel.RenderType.TEXTURED));
        assertFalse(ChamsModel.useTexture(ChamsModel.RenderType.WIREFRAME));
    }

    @Test
    void overlayPassExcludesWireframe() {
        assertTrue(ChamsModel.overlayPass(ChamsModel.RenderType.FLAT));
        assertTrue(ChamsModel.overlayPass(ChamsModel.RenderType.TEXTURED));
        assertFalse(ChamsModel.overlayPass(ChamsModel.RenderType.WIREFRAME));
    }

    @Test
    void gradientIsEmptyForNonPositiveCount() {
        assertArrayEquals(new int[0], ChamsModel.gradient(0xFF000000, 0xFFFFFFFF, 0));
        assertArrayEquals(new int[0], ChamsModel.gradient(0xFF000000, 0xFFFFFFFF, -2));
    }

    @Test
    void singleColorGradientStartsAtFromColor() {
        assertArrayEquals(new int[] {0x80402010},
                ChamsModel.gradient(0x80402010, 0xFFFFFFFF, 1));
    }

    @Test
    void gradientIncludesBothEndpoints() {
        int from = 0x10203040;
        int to = 0xFFEEDDCC;
        int[] colors = ChamsModel.gradient(from, to, 5);

        assertEquals(from, colors[0]);
        assertEquals(to, colors[colors.length - 1]);
    }

    @Test
    void gradientInterpolatesMidpoint() {
        int[] colors = ChamsModel.gradient(0xFF000000, 0xFFFFFFFF, 3);

        assertEquals(0xFF808080, colors[1]);
    }
}
