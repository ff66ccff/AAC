package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

class PitchLockModuleTest {
    private final PitchLockModule module = new PitchLockModule();
    private final Setting mode = module.setting("mode");
    private final Setting min = module.setting("min");
    private final Setting max = module.setting("max");

    @Test
    void registersRenderModuleWithDefaultSettings() {
        assertEquals("pitch_lock", module.id());
        assertEquals(Category.RENDER, module.category());
        assertArrayEquals(new String[] {"OFF", "LOCK", "RANGE"}, mode.modes());
        assertEquals("OFF", mode.asModeName());
        assertEquals(-90.0, min.asNumber());
        assertEquals(90.0, max.asNumber());
        for (Setting bound : new Setting[] {min, max}) {
            assertEquals(-90.0, bound.min());
            assertEquals(90.0, bound.max());
            assertEquals(5.0, bound.step());
        }
    }

    @Test
    void showsBoundsOnlyInRangeMode() {
        assertFalse(min.isVisible());
        assertFalse(max.isVisible());
        mode.setMode("RANGE");
        assertTrue(min.isVisible());
        assertTrue(max.isVisible());
        mode.setMode("LOCK");
        assertFalse(min.isVisible());
        assertFalse(max.isVisible());
    }

    @Test
    void offPreservesValidPitchAndClampsBothExtremes() {
        module.setEnabled(true);
        assertEquals(-90.0f, module.applyPitch(-120.0f));
        assertEquals(32.5f, module.applyPitch(32.5f));
        assertEquals(90.0f, module.applyPitch(120.0f));
    }

    @Test
    void disabledModuleIgnoresLockAndRangeButStillClampsPitch() {
        mode.setMode("LOCK");
        assertEquals(-42.5f, module.applyPitch(-42.5f));
        assertEquals(-90.0f, module.applyPitch(-100.0f));
        mode.setMode("RANGE");
        max.setNumber(15.0);
        assertEquals(60.0f, module.applyPitch(60.0f));
        assertEquals(90.0f, module.applyPitch(100.0f));
    }

    @Test
    void lockReturnsZeroEvenForOutOfBoundsPitch() {
        module.setEnabled(true);
        mode.setMode("LOCK");
        assertEquals(0.0f, module.applyPitch(-35.5f));
        assertEquals(0.0f, module.applyPitch(135.0f));
    }

    @Test
    void rangeClampsBothEndsAndPreservesFractionalPitch() {
        module.setEnabled(true);
        mode.setMode("RANGE");
        min.setNumber(-25.0);
        max.setNumber(40.0);
        assertEquals(-25.0f, module.applyPitch(-45.0f));
        assertEquals(12.75f, module.applyPitch(12.75f));
        assertEquals(40.0f, module.applyPitch(110.0f));
    }

    @Test
    void rangeOrdersReversedBoundsWithoutChangingSettings() {
        module.setEnabled(true);
        mode.setMode("RANGE");
        min.setNumber(35.0);
        max.setNumber(-10.0);
        assertEquals(-10.0f, module.applyPitch(-80.0f));
        assertEquals(20.0f, module.applyPitch(20.0f));
        assertEquals(35.0f, module.applyPitch(80.0f));
        assertEquals(35.0, min.asNumber());
        assertEquals(-10.0, max.asNumber());
    }

    @Test
    void equalBoundsFixPitchAtTheirSharedValue() {
        module.setEnabled(true);
        mode.setMode("RANGE");
        min.setNumber(15.0);
        max.setNumber(15.0);
        assertEquals(15.0f, module.applyPitch(-30.0f));
        assertEquals(15.0f, module.applyPitch(70.0f));
    }
}
