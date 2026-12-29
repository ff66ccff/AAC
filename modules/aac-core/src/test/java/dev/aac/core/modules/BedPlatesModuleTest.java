package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests bed plate settings and visibility decisions. */
final class BedPlatesModuleTest {
    @Test
    void exposesIdentityAndDefaultSettings() {
        BedPlatesModule module = new BedPlatesModule();

        assertEquals("bed_plates", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals(Setting.Kind.MODE, module.setting("mode").kind());
        assertEquals("DETAILED", module.setting("mode").asModeName());
        assertEquals(64.0, module.setting("distance").asNumber(), 0.0);
        assertEquals(8.0, module.setting("distance").min(), 0.0);
        assertEquals(128.0, module.setting("distance").max(), 0.0);
        assertEquals(8.0, module.setting("distance").step(), 0.0);
        assertTrue(module.setting("text").asBool());
    }

    @Test
    void shouldShowRequiresEnabledStateAndRespectsDistanceBoundaries() {
        BedPlatesModule module = new BedPlatesModule();

        assertFalse(module.shouldShow(1.0));
        module.setEnabled(true);
        assertFalse(module.shouldShow(0.0));
        assertFalse(module.shouldShow(-1.0));
        assertFalse(module.shouldShow(Double.NaN));
        assertTrue(module.shouldShow(8.0));
        assertTrue(module.shouldShow(64.0));
        assertFalse(module.shouldShow(64.1));

        module.setting("distance").setNumber(128.0);
        assertTrue(module.shouldShow(128.0));
        assertFalse(module.shouldShow(128.1));

        module.setEnabled(false);
        assertFalse(module.shouldShow(64.0));
    }

    @Test
    void detailedFollowsModeSetting() {
        BedPlatesModule module = new BedPlatesModule();

        assertTrue(module.detailed());
        module.setting("mode").setMode("SIMPLE");
        assertFalse(module.detailed());
        module.setting("mode").setMode("DETAILED");
        assertTrue(module.detailed());
    }

    @Test
    void showTextFollowsTextSetting() {
        BedPlatesModule module = new BedPlatesModule();

        assertTrue(module.showText());
        module.setting("text").setBool(false);
        assertFalse(module.showText());
        module.setting("text").setBool(true);
        assertTrue(module.showText());
    }
}
