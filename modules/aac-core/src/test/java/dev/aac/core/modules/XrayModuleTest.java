package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests X-ray module settings and block visibility decisions. */
final class XrayModuleTest {
    @Test
    void exposesExpectedIdentityAndDefaultSettings() {
        XrayModule module = new XrayModule();

        assertEquals("xray", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("NORMAL", module.setting("mode").asModeName());
        assertArrayEquals(new String[] {"NORMAL", "CAVE", "CUSTOM"}, module.setting("mode").modes());
        assertEquals(0.25, module.setting("opacity").asNumber(), 0.0);
        assertEquals(0.0, module.setting("opacity").min(), 0.0);
        assertEquals(1.0, module.setting("opacity").max(), 0.0);
        assertEquals(0.05, module.setting("opacity").step(), 0.0);
        assertFalse(module.setting("show_all").asBool());
    }

    @Test
    void visibilityRequiresEnabledAndUsesOreListUnlessShowAllIsSet() {
        XrayModule module = new XrayModule();
        String ore = "minecraft:diamond_ore";
        String stone = "minecraft:stone";

        assertFalse(module.shouldShow(ore, true));
        module.setEnabled(true);
        assertTrue(module.shouldShow(ore, true));
        assertTrue(module.shouldShow(ore, false));
        assertFalse(module.shouldShow(stone, false));
        assertFalse(module.shouldShow(null, true));

        module.setting("show_all").setBool(true);
        assertTrue(module.shouldShow(stone, true));
        assertTrue(module.shouldShow(null, false));
        module.setEnabled(false);
        assertFalse(module.shouldShow(stone, true));
    }

    @Test
    void modeAndOpacityCanBeChangedWithoutChangingVisibilityRules() {
        XrayModule module = new XrayModule();
        Setting mode = module.setting("mode");
        module.setEnabled(true);

        mode.setMode("CAVE");
        module.setting("opacity").setNumber(0.7);
        assertEquals("CAVE", mode.asModeName());
        assertEquals(0.7, module.setting("opacity").asNumber(), 0.0);
        assertTrue(module.shouldShow("minecraft:gold_ore", true));
        assertFalse(module.shouldShow("minecraft:dirt", true));

        mode.setMode("CUSTOM");
        assertEquals("CUSTOM", mode.asModeName());
        assertTrue(module.shouldShow("minecraft:gold_ore", false));
    }
}
