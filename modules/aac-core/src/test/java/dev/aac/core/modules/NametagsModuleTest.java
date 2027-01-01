package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests name tag settings, visibility, and text output. */
final class NametagsModuleTest {
    private final NametagsModule module = new NametagsModule();

    @Test
    void exposesIdentityAndDefaultSettings() {
        assertEquals("nametags", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals(12, module.settings().size());
        Setting mode = module.setting("mode");
        assertArrayEquals(new String[] {"DEFAULT", "MINIMAL"}, mode.modes());
        assertEquals("DEFAULT", mode.asModeName());
        assertTrue(module.setting("show_health").asBool());
        assertTrue(module.setting("show_distance").asBool());
        Setting scale = module.setting("scale");
        assertEquals(1.0, scale.asNumber(), 0.0);
        assertEquals(0.5, scale.min(), 0.0);
        assertEquals(2.0, scale.max(), 0.0);
        assertEquals(0.05, scale.step(), 0.0);
        assertTrue(module.setting("background").asBool());
        assertEquals(0xFFFFFFFF, module.color());
    }

    @Test
    void showsDefaultLinesOnlyWhileEnabled() {
        assertTrue(module.lines("Alex", 12.5, 20, 7.3).isEmpty());
        module.setEnabled(true);
        assertEquals(Arrays.asList("Alex", "HP: 12.5/20.0", "7.3m"),
                module.lines("Alex", 12.5, 20, 7.3));
        module.setEnabled(false);
        assertTrue(module.lines("Alex", 12.5, 20, 7.3).isEmpty());
    }

    @Test
    void forwardsHealthAndDistanceTogglesIndependently() {
        module.setEnabled(true);
        module.setting("show_health").setBool(false);
        assertEquals(Arrays.asList("Alex", "7.3m"), module.lines("Alex", 12.5, 20, 7.3));

        module.setting("show_distance").setBool(false);
        assertEquals(Collections.singletonList("Alex"), module.lines("Alex", 12.5, 20, 7.3));

        module.setting("show_health").setBool(true);
        assertEquals(Arrays.asList("Alex", "HP: 12.5/20.0"), module.lines("Alex", 12.5, 20, 7.3));
    }

    @Test
    void minimalOmitsAllDetailLines() {
        module.setEnabled(true);
        module.setting("mode").setMode("MINIMAL");
        module.setting("show_armor").setBool(true);
        module.setting("show_items").setBool(true);
        assertEquals(Collections.singletonList("Alex"), module.lines("Alex", 14, 20, 3, 5, "Helmet"));
    }

    @Test
    void colorFollowsArgbSetting() {
        module.setting("color").setColor(0x8042A1FE);
        assertEquals(0x8042A1FE, module.color());
    }
}
