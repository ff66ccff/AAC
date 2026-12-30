package dev.aac.game;

import dev.aac.core.modules.NametagsModule;
import dev.aac.core.modules.WatermarkModule;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParameterWiringTest {
    @Test
    void hudTextSizePreservesNinePixelBaselineAtDefaultSettings() {
        assertEquals(9f, OverlayRenderer.hudTextSize(10, 10, 1.0), 1e-6);
        assertEquals(9f, OverlayRenderer.hudTextSize(9, 9, 1.0), 1e-6);
        assertEquals(18f, OverlayRenderer.hudTextSize(10, 10, 2.0), 1e-6);
        assertEquals(4f, OverlayRenderer.hudTextSize(1, 10, 0.01), 1e-6);
        assertEquals(96f, OverlayRenderer.hudTextSize(1000, 10, 10.0), 1e-6);
        assertEquals(12, OverlayRenderer.hudLineHeight(9f));
    }

    @Test
    void opacityScalesOnlyAlpha() {
        assertEquals(0x80123456, OverlayRenderer.applyOpacity(0xFF123456, 0.5));
        assertEquals(0xFF123456, OverlayRenderer.applyOpacity(0xFF123456, 2.0));
        assertEquals(0x00123456, OverlayRenderer.applyOpacity(0xFF123456, -1.0));
        assertEquals(0xFF123456, OverlayRenderer.applyOpacity(0xFF123456, Double.NaN));
    }

    @Test
    void shiftedPositionAddsModuleOffsetsToSavedLayout() {
        int[] shifted = OverlayRenderer.shiftedPosition(new int[] {10, 20}, -4, 7);
        assertEquals(6, shifted[0]);
        assertEquals(27, shifted[1]);
        int[] origin = OverlayRenderer.shiftedPosition(null, 3, 5);
        assertEquals(3, origin[0]);
        assertEquals(5, origin[1]);
    }

    @Test
    void rainbowColorIsOpaqueAndVariesWithTime() {
        int first = OverlayRenderer.rainbowColor(0L, 0);
        int later = OverlayRenderer.rainbowColor(1000L, 0);
        assertEquals(0xFF, first >>> 24);
        assertEquals(0xFF, later >>> 24);
        assertNotEquals(first, later);
    }

    @Test
    void filterHelpersMatchCaseInsensitivelyAndHandleEmptyFilters() {
        assertTrue(OverlayRenderer.matchesFilter("", "diamond_sword"));
        assertTrue(OverlayRenderer.matchesFilter("  ", null));
        assertTrue(OverlayRenderer.matchesFilter("PICKAXE, axe", "item.iron_pickaxe"));
        assertFalse(OverlayRenderer.matchesFilter("pickaxe,axe", "item.diamond_sword"));
        assertFalse(OverlayRenderer.matchesFilter("pickaxe", null));
        assertTrue(VanillaBridge.matchesFilter("stone, dirt", "minecraft:stone"));
        assertFalse(VanillaBridge.matchesFilterNonEmpty("", "minecraft:stone"));
        assertTrue(VanillaBridge.matchesFilterNonEmpty("dirt", "minecraft:dirt"));
    }

    @Test
    void nametagRangeDrivesFadeAndVisibility() {
        NametagsModule tags = new NametagsModule();
        tags.setEnabled(true);
        EspTarget near = new EspTarget(0, 0, 8, 0.6, 1.8, "Alex", 20, true, 8);
        EspTarget far = new EspTarget(0, 0, 40, 0.6, 1.8, "Alex", 20, true, 40);
        tags.setting("range").setNumber(32);
        assertEquals(tags.color(), OverlayRenderer.nametagColor(tags, near));
        assertEquals(0, OverlayRenderer.nametagColor(tags, far));
        assertTrue(tags.visibleAt(32));
        assertFalse(tags.visibleAt(33));
        assertTrue(OverlayRenderer.nametagLabels(null, tags, near).get(0).contains("Alex"));
    }

    @Test
    void watermarkModuleExposesConfiguredParameters() {
        WatermarkModule watermark = new WatermarkModule();
        assertEquals("AAC", watermark.clientName());
        assertEquals(0xFF7C8CFF, watermark.color());
        assertTrue(watermark.showBackground());
        assertTrue(watermark.showShadow());
        assertEquals(1.0, watermark.opacity());
        watermark.setting("opacity").setNumber(0.5);
        assertEquals(0.5, watermark.opacity());
        assertEquals(0x807C8CFF, OverlayRenderer.applyOpacity(watermark.color(), watermark.opacity()));
    }
}
