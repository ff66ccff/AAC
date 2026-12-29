package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FreeLookModuleTest {
    @Test
    void registersIdentityAndSettings() {
        FreeLookModule module = new FreeLookModule();

        assertEquals("freelook", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("HOLD", module.setting("mode").asModeName());
        assertEquals(1.0, module.setting("sensitivity").asNumber());
        assertEquals(0.2, module.setting("sensitivity").min());
        assertEquals(3.0, module.setting("sensitivity").max());
        assertEquals(0.1, module.setting("sensitivity").step());
    }

    @Test
    void holdModeActivatesOnPressAndDeactivatesOnRelease() {
        FreeLookModule module = new FreeLookModule();
        FakeGame game = new FakeGame();
        game.yaw = 35.0f;
        game.pitch = 12.0f;

        module.onKey(true, game);
        assertTrue(module.isActive());
        game.yaw = 80.0f;
        game.pitch = -5.0f;
        assertArrayEquals(new float[] {35.0f, 12.0f}, module.onMouse(0.0f, 0.0f, game));

        module.onKey(false, game);
        assertFalse(module.isActive());
    }

    @Test
    void toggleModeChangesOnlyOnPress() {
        FreeLookModule module = new FreeLookModule();
        FakeGame game = new FakeGame();
        module.setting("mode").setMode("TOGGLE");

        module.onKey(false, game);
        assertFalse(module.isActive());
        module.onKey(true, game);
        assertTrue(module.isActive());
        module.onKey(false, game);
        assertTrue(module.isActive());
        module.onKey(true, game);
        assertFalse(module.isActive());
    }

    @Test
    void sensitivityScalesMouseDeltas() {
        FreeLookModule module = new FreeLookModule();
        FakeGame game = new FakeGame();
        game.yaw = 10.0f;
        game.pitch = 20.0f;
        module.setting("sensitivity").setNumber(2.0);
        module.onKey(true, game);

        assertArrayEquals(new float[] {16.0f, 14.0f}, module.onMouse(3.0f, -3.0f, game));
    }

    @Test
    void inactiveMouseReturnsCurrentViewAndRestoreIsNull() {
        FreeLookModule module = new FreeLookModule();
        FakeGame game = new FakeGame();
        game.yaw = -42.0f;
        game.pitch = 27.0f;

        assertArrayEquals(new float[] {-42.0f, 27.0f}, module.onMouse(8.0f, 9.0f, game));
        assertNull(module.restoreLook());
    }

    @Test
    void restoreDisableAndWorldLeaveCloseActiveState() {
        FreeLookModule module = new FreeLookModule();
        FakeGame game = new FakeGame();
        game.yaw = 25.0f;
        game.pitch = -15.0f;
        module.onKey(true, game);

        assertArrayEquals(new float[] {25.0f, -15.0f}, module.restoreLook());
        assertFalse(module.isActive());

        module.onKey(true, game);
        module.setEnabled(true);
        module.setEnabled(false);
        assertFalse(module.isActive());

        module.onKey(true, game);
        module.onWorldLeave(game);
        assertFalse(module.isActive());
    }
}
