package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests weather settings and the decisions exposed to the game bridge. */
final class WeatherChangerModuleTest {
    private final WeatherChangerModule module = new WeatherChangerModule();

    @Test
    void defaultsToClearWithOverrideSelected() {
        assertEquals("weather_changer", module.id());
        assertEquals(Category.WORLD, module.category());
        assertEquals(9, module.settings().size());
        assertArrayEquals(new String[] {"CLEAR", "RAIN", "THUNDER"}, module.setting("mode").modes());
        assertEquals("CLEAR", module.setting("mode").asModeName());
        assertTrue(module.setting("override").asBool());
        assertFalse(module.isEnabled());
        assertEquals(-1, module.rainStrength());
        assertFalse(module.overridesWeather());
    }

    @Test
    void enabledStrengthTracksTheSelectedMode() {
        module.setEnabled(true);
        assertTrue(module.overridesWeather());
        assertEquals(0, module.rainStrength());
        module.setting("mode").setMode("RAIN");
        assertEquals(10, module.rainStrength());
        module.setting("mode").setMode("THUNDER");
        assertEquals(20, module.rainStrength());
    }

    @Test
    void disablingModuleSuppressesStrengthAndOverride() {
        module.setEnabled(true);
        module.setting("mode").setMode("THUNDER");
        module.setEnabled(false);
        assertEquals(-1, module.rainStrength());
        assertFalse(module.overridesWeather());
    }

    @Test
    void turningOffOverrideKeepsSelectedStrength() {
        module.setEnabled(true);
        module.setting("mode").setMode("RAIN");
        module.setting("override").setBool(false);
        assertFalse(module.overridesWeather());
        assertEquals(10, module.rainStrength());
    }
}
