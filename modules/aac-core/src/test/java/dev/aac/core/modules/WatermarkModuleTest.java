package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WatermarkModuleTest {
    @Test
    void exposesWatermarkIdentityAndDefaults() {
        WatermarkModule module = new WatermarkModule();

        assertEquals("watermark", module.id());
        assertEquals(Category.HUD, module.category());
        assertEquals("FULL", module.setting("mode").asModeName());
        assertTrue(module.setting("show_fps").asBool());
        assertTrue(module.setting("show_ping").asBool());
        assertTrue(module.setting("show_time").asBool());
        assertEquals("AAC", module.setting("name").asText());
    }

    @Test
    void disabledModuleReturnsNoLines() {
        WatermarkModule module = new WatermarkModule();

        assertEquals(Collections.emptyList(), module.lines(120, 35, 0L, "UTC"));
    }

    @Test
    void fullModeIncludesNameAndEnabledDetails() {
        WatermarkModule module = new WatermarkModule();
        module.setEnabled(true);

        assertEquals(Arrays.asList("AAC", "FPS 120", "Ping 35ms", "00:00:00"),
                module.lines(120, 35, 0L, "UTC"));
    }

    @Test
    void fullModeRespectsDetailSettings() {
        WatermarkModule module = new WatermarkModule();
        module.setEnabled(true);
        module.setting("show_fps").setBool(false);
        module.setting("show_ping").setBool(false);
        module.setting("show_time").setBool(false);
        module.setting("name").setText("My Client");

        assertEquals(Collections.singletonList("My Client"),
                module.lines(120, 35, 0L, "UTC"));
    }

    @Test
    void minimalModeOnlyReturnsNameAndFallsBackWhenBlank() {
        WatermarkModule module = new WatermarkModule();
        module.setEnabled(true);
        module.setting("mode").setMode("MINIMAL");
        module.setting("name").setText("  ");

        assertEquals(Collections.singletonList("AAC"), module.lines(120, 35, 0L, "UTC"));

        module.setting("name").setText("Compact");
        assertEquals(Collections.singletonList("Compact"), module.lines(120, 35, 0L, "UTC"));
    }
}
