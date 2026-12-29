package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

/** Checks the world time selection and override behavior. */
class TimeChangerModuleTest {
    private final TimeChangerModule module = new TimeChangerModule();
    private final Setting mode = module.setting("mode");
    private final Setting time = module.setting("time");

    @Test
    void identityAndDefaultsMatchContract() {
        assertEquals("time_changer", module.id());
        assertEquals(Category.WORLD, module.category());
        assertArrayEquals(new String[] {"DAY", "SUNSET", "NIGHT", "CUSTOM"}, mode.modes());
        assertEquals("DAY", mode.asModeName());
        assertTrue(module.setting("override").asBool());
    }

    @Test
    void disabledModuleReturnsNoTimeAndCannotOverride() {
        assertEquals(-1, module.worldTime());
        assertFalse(module.overridesTime());
        module.setEnabled(true);
        mode.setMode("CUSTOM");
        module.setEnabled(false);
        assertEquals(-1, module.worldTime());
        assertFalse(module.overridesTime());
    }

    @Test
    void presetsReturnFixedTimes() {
        module.setEnabled(true);
        assertEquals(1000, module.worldTime());
        mode.setMode("SUNSET");
        assertEquals(12000, module.worldTime());
        mode.setMode("NIGHT");
        assertEquals(18000, module.worldTime());
    }

    @Test
    void customTimeUsesDefaultStepAndBounds() {
        module.setEnabled(true);
        mode.setMode("CUSTOM");
        assertEquals(6000, module.worldTime());
        time.setNumber(8300);
        assertEquals(8500, module.worldTime());
        time.setNumber(-500);
        assertEquals(0, module.worldTime());
        time.setNumber(24500);
        assertEquals(24000, module.worldTime());
    }

    @Test
    void timeIsVisibleOnlyInCustomMode() {
        assertFalse(time.isVisible());
        mode.setMode("CUSTOM");
        assertTrue(time.isVisible());
        mode.setMode("SUNSET");
        assertFalse(time.isVisible());
        mode.setMode("NIGHT");
        assertFalse(time.isVisible());
    }

    @Test
    void turningOffOverridePreservesSelectedTime() {
        module.setEnabled(true);
        assertTrue(module.overridesTime());
        module.setting("override").setBool(false);
        assertFalse(module.overridesTime());
        assertEquals(1000, module.worldTime());
    }
}
