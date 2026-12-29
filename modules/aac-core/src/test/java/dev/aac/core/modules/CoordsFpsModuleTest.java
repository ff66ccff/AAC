package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the coordinates and frame rate HUD module. */
final class CoordsFpsModuleTest {
    @Test
    void exposesIdentityAndDefaults() {
        CoordsFpsModule module = new CoordsFpsModule();

        assertEquals("coords_fps", module.id());
        assertEquals(Category.HUD, module.category());
        assertTrue(module.setting("show_coords").asBool());
        assertTrue(module.setting("show_fps").asBool());
        assertTrue(module.setting("show_direction").asBool());
        assertEquals(1.0, module.setting("scale").asNumber(), 0.0);
        assertEquals(0.5, module.setting("scale").min(), 0.0);
        assertEquals(2.0, module.setting("scale").max(), 0.0);
        assertEquals(0.05, module.setting("scale").step(), 0.0);
        assertEquals(0xFFF2F4FA, module.color());
    }

    @Test
    void returnsNoLinesWhenDisabled() {
        CoordsFpsModule module = new CoordsFpsModule();

        assertEquals(Collections.emptyList(), module.lines(1, 2, 3, 90f, 60));
    }

    @Test
    void synchronizesDisplayTogglesWithTheModel() {
        CoordsFpsModule module = new CoordsFpsModule();
        module.setEnabled(true);

        assertEquals(Arrays.asList("XYZ: 1.0 / 2.0 / 3.0 S", "FPS: 60"),
                module.lines(1, 2, 3, 0f, 60));

        module.setting("show_coords").setBool(false);
        assertEquals(Arrays.asList("Facing S", "FPS: 60"),
                module.lines(1, 2, 3, 0f, 60));

        module.setting("show_direction").setBool(false);
        assertEquals(Collections.singletonList("FPS: 60"),
                module.lines(1, 2, 3, 0f, 60));

        module.setting("show_fps").setBool(false);
        assertTrue(module.lines(1, 2, 3, 0f, 60).isEmpty());
    }

    @Test
    void colorFollowsArgbSetting() {
        CoordsFpsModule module = new CoordsFpsModule();

        module.setting("color").setColor(0x8042A1FE);

        assertEquals(0x8042A1FE, module.color());
    }
}
