package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests compass settings and output in both HUD modes. */
class CompassModuleTest {
    private final CompassModule compass = new CompassModule();

    @Test
    void registersHudIdentityAndDefaults() {
        assertEquals("compass", compass.id());
        assertEquals(Category.HUD, compass.category());
        assertFalse(compass.isEnabled());
        assertArrayEquals(new String[] {"BAR", "TEXT"}, compass.setting("mode").modes());
        assertEquals("BAR", compass.setting("mode").asModeName());
        assertTrue(compass.isBar());
        assertTrue(compass.showMarkers());

        Setting scale = compass.setting("scale");
        assertEquals(1.0, scale.asNumber());
        assertEquals(0.5, scale.min());
        assertEquals(2.0, scale.max());
        assertEquals(0.05, scale.step());
    }

    @Test
    void disabledCompassSuppressesHeadingAndMarker() {
        assertEquals("", compass.header(90.0f));
        assertNull(compass.marker(30.0f, 120.0f, 200.0f));
    }

    @Test
    void barModeWrapsHeadingAndTargetAcrossZero() {
        compass.setEnabled(true);

        assertEquals("Facing S (-10)", compass.header(350.0f));
        assertArrayEquals(new float[] {100.0f}, compass.marker(350.0f, 10.0f, 180.0f));
    }

    @Test
    void textModeKeepsHeadingAndMarkerAvailable() {
        compass.setEnabled(true);
        compass.setting("mode").setMode("TEXT");

        assertFalse(compass.isBar());
        assertEquals("Facing W (90)", compass.header(90.0f));
        assertArrayEquals(new float[] {50.0f}, compass.marker(90.0f, 0.0f, 200.0f));

        compass.setting("mode").setMode("BAR");
        assertTrue(compass.isBar());
    }

    @Test
    void hidingMarkersDoesNotChangePositionCalculation() {
        compass.setEnabled(true);
        compass.setting("markers").setBool(false);
        compass.setting("scale").setNumber(1.5);

        assertFalse(compass.showMarkers());
        assertArrayEquals(new float[] {150.0f}, compass.marker(30.0f, 120.0f, 200.0f));
    }
}
