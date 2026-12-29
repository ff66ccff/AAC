package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RearviewModuleTest {
    @Test
    void registersIdentityAndSettings() {
        RearviewModule module = new RearviewModule();

        assertEquals("rearview", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("HOLD", module.setting("mode").asModeName());
        assertEquals(4.0, module.setting("distance").asNumber(), 0.0);
        assertEquals(1.0, module.setting("distance").min(), 0.0);
        assertEquals(16.0, module.setting("distance").max(), 0.0);
        assertEquals(0.5, module.setting("distance").step(), 0.0);
        assertEquals(70.0f, module.fov(), 0.0f);
        assertEquals(30.0, module.setting("fov").min(), 0.0);
        assertEquals(110.0, module.setting("fov").max(), 0.0);
        assertEquals(5.0, module.setting("fov").step(), 0.0);
        assertFalse(module.setting("invert").asBool());
    }

    @Test
    void holdModeActivatesOnPressAndDeactivatesOnRelease() {
        RearviewModule module = new RearviewModule();

        module.onKey(true);
        assertTrue(module.isActive());
        module.onKey(false);
        assertFalse(module.isActive());
    }

    @Test
    void toggleModeChangesOnlyOnPress() {
        RearviewModule module = new RearviewModule();
        module.setting("mode").setMode("TOGGLE");

        module.onKey(false);
        assertFalse(module.isActive());
        module.onKey(true);
        assertTrue(module.isActive());
        module.onKey(false);
        assertTrue(module.isActive());
        module.onKey(true);
        assertFalse(module.isActive());
    }

    @Test
    void cameraOffsetUsesMinecraftYawConventionAndConfiguredDistance() {
        RearviewModule module = new RearviewModule();
        module.setting("distance").setNumber(6.0);

        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, module.cameraOffset(0.0), 0.0);
        module.onKey(true);
        assertArrayEquals(new double[] {0.0, 0.0, 6.0}, module.cameraOffset(0.0), 0.0000001);
        assertArrayEquals(new double[] {-6.0, 0.0, 0.0}, module.cameraOffset(90.0), 0.0000001);
    }

    @Test
    void invertReversesOffsetAndFovTracksItsSetting() {
        RearviewModule module = new RearviewModule();
        module.onKey(true);
        module.setting("invert").setBool(true);

        assertArrayEquals(new double[] {0.0, 0.0, -4.0}, module.cameraOffset(0.0), 0.0000001);
        module.setting("fov").setNumber(95.0);
        assertEquals(95.0f, module.fov(), 0.0f);
    }

    @Test
    void disableAndWorldLeaveClearActiveState() {
        RearviewModule module = new RearviewModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.onKey(true);
        module.setEnabled(false);
        assertFalse(module.isActive());

        module.onKey(true);
        module.onWorldLeave(game);
        assertFalse(module.isActive());
    }
}
