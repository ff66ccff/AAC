package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests inventory background blur and dim behavior. */
final class InventoryBlurModuleTest {
    @Test
    void exposesExpectedIdentityAndDefaultSettings() {
        InventoryBlurModule module = new InventoryBlurModule();
        Setting mode = module.setting("mode");
        Setting radius = module.setting("radius");
        Setting opacity = module.setting("opacity");

        assertEquals("inventory_blur", module.id());
        assertEquals(Category.RENDER, module.category());
        assertArrayEquals(new String[] {"BLUR", "DIM"}, mode.modes());
        assertEquals("BLUR", mode.asModeName());
        assertEquals(6.0, radius.asNumber(), 0.0);
        assertEquals(1.0, radius.min(), 0.0);
        assertEquals(20.0, radius.max(), 0.0);
        assertEquals(0.5, radius.step(), 0.0);
        assertEquals(0.6, opacity.asNumber(), 0.0);
        assertEquals(0.0, opacity.min(), 0.0);
        assertEquals(1.0, opacity.max(), 0.0);
        assertEquals(0.05, opacity.step(), 0.0);
    }

    @Test
    void activeRequiresEnabledModuleAndOpenInventory() {
        InventoryBlurModule module = new InventoryBlurModule();

        assertFalse(module.active(true));
        assertFalse(module.active(false));

        module.setEnabled(true);
        assertTrue(module.active(true));
        assertFalse(module.active(false));

        module.setEnabled(false);
        assertFalse(module.active(true));
    }

    @Test
    void modeSelectsBlurRadiusOrDimAlpha() {
        InventoryBlurModule module = new InventoryBlurModule();
        module.setting("radius").setNumber(8.5);
        module.setting("opacity").setNumber(0.85);

        assertEquals(8.5f, module.blurRadius(), 0.0f);
        assertEquals(0.0f, module.dimAlpha(), 0.0f);

        module.setting("mode").setMode("DIM");
        assertEquals(0.0f, module.blurRadius(), 0.0f);
        assertEquals(0.85f, module.dimAlpha(), 0.0f);

        module.setting("mode").setMode("BLUR");
        assertEquals(8.5f, module.blurRadius(), 0.0f);
        assertEquals(0.0f, module.dimAlpha(), 0.0f);
    }

    @Test
    void renderAlphaRequiresEnabledModuleAndUsesDimOpacity() {
        InventoryBlurModule module = new InventoryBlurModule();
        assertEquals(0.0f, module.renderAlpha(), 0.0f);
        module.setEnabled(true);
        module.setting("mode").setMode("DIM");
        module.setting("opacity").setNumber(0.75);
        assertEquals(0.75f, module.renderAlpha(), 0.0001f);
        module.setting("mode").setMode("BLUR");
        module.setting("opacity").setNumber(0.6);
        assertEquals(0.3f, module.renderAlpha(), 0.0001f);
    }
}
