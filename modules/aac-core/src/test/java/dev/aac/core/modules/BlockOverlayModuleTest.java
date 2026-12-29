package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests block overlay settings and rendering decisions. */
final class BlockOverlayModuleTest {
    @Test
    void exposesIdentityAndDefaultValues() {
        BlockOverlayModule module = new BlockOverlayModule();

        assertEquals("block_overlay", module.id());
        assertEquals(Category.RENDER, module.category());
        assertFalse(module.isEnabled());
        assertEquals("BOTH", module.setting("mode").asModeName());
        assertEquals(0xFF00FFFF, module.setting("color").asColor());
        assertEquals(2.0, module.setting("width").asNumber(), 0.0);
        assertEquals(0.35, module.setting("opacity").asNumber(), 0.0);
        assertEquals(0x5900FFFF, module.fillColor());
        assertEquals(2.0F, module.lineWidth(), 0.0F);
    }

    @Test
    void mapsRenderingModeToOutlineAndFillFlags() {
        BlockOverlayModule module = new BlockOverlayModule();

        assertTrue(module.drawOutline());
        assertTrue(module.drawFill());

        module.setting("mode").setMode("OUTLINE");
        assertTrue(module.drawOutline());
        assertFalse(module.drawFill());

        module.setting("mode").setMode("FILL");
        assertFalse(module.drawOutline());
        assertTrue(module.drawFill());

        module.setting("mode").setMode("BOTH");
        assertTrue(module.drawOutline());
        assertTrue(module.drawFill());
    }

    @Test
    void appliesOpacityToConfiguredColor() {
        BlockOverlayModule module = new BlockOverlayModule();

        module.setting("color").setColor(0x80112233);
        module.setting("opacity").setNumber(0.5);

        assertEquals(0x40112233, module.fillColor());
    }

    @Test
    void exposesWidthAndOpacityBounds() {
        BlockOverlayModule module = new BlockOverlayModule();

        assertEquals(0.5, module.setting("width").min(), 0.0);
        assertEquals(5.0, module.setting("width").max(), 0.0);
        assertEquals(0.5, module.setting("width").step(), 0.0);
        assertEquals(0.05, module.setting("opacity").min(), 0.0);
        assertEquals(1.0, module.setting("opacity").max(), 0.0);
        assertEquals(0.05, module.setting("opacity").step(), 0.0);

        module.setting("width").setNumber(5.0);
        assertEquals(5.0F, module.lineWidth(), 0.0F);
        assertEquals(0xFF00FFFF, module.outlineColor());
    }
}
