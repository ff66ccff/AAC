package dev.aac.core.modules;

import dev.aac.core.hud.KeystrokesLayout;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeystrokesModuleTest {
    @Test
    void defaultsAndIdentityAreConfigured() {
        KeystrokesModule module = new KeystrokesModule();

        assertEquals("keystrokes", module.id());
        assertEquals(Category.HUD, module.category());
        assertEquals("KEY", module.setting("mode").asModeName());
        assertTrue(module.setting("show_cps").asBool());
        assertTrue(module.showCps());
        assertTrue(module.setting("show_space").asBool());
        assertEquals(1.0, module.setting("scale").asNumber());
    }

    @Test
    void disabledModuleReturnsNoBoxes() {
        KeystrokesModule module = new KeystrokesModule();

        assertTrue(module.boxes(10, 20, 30, 5).isEmpty());
    }

    @Test
    void enabledModuleKeepsSpaceByDefault() {
        KeystrokesModule module = new KeystrokesModule();
        module.setEnabled(true);

        List<KeystrokesLayout.KeyBox> boxes = module.boxes(10, 20, 30, 5);

        assertEquals(7, boxes.size());
        assertEquals("SPACE", boxes.get(4).label);
    }

    @Test
    void enabledModuleFiltersSpaceWhenConfigured() {
        KeystrokesModule module = new KeystrokesModule();
        module.setEnabled(true);
        module.setting("show_space").setBool(false);

        List<KeystrokesLayout.KeyBox> boxes = module.boxes(10, 20, 30, 5);

        assertEquals(6, boxes.size());
        for (KeystrokesLayout.KeyBox box : boxes) {
            assertFalse("SPACE".equals(box.label));
        }
    }

    @Test
    void colorReturnsConfiguredDefault() {
        KeystrokesModule module = new KeystrokesModule();

        assertEquals(0xFF7C8CFF, module.color());
        module.setting("color").setColor(0xFF123456);
        assertEquals(0xFF123456, module.color());
    }
}
