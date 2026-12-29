package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FreeCamModuleTest {
    @Test
    void registersIdentityAndSettings() {
        FreeCamModule module = new FreeCamModule();

        assertEquals("freecam", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("HOLD", module.setting("mode").asModeName());
        assertEquals(1.0, module.setting("speed").asNumber(), 0.0);
        assertEquals(0.1, module.setting("speed").min(), 0.0);
        assertEquals(5.0, module.setting("speed").max(), 0.0);
        assertEquals(0.1, module.setting("speed").step(), 0.0);
        assertFalse(module.setting("tracers").asBool());
    }

    @Test
    void holdModeActivatesOnPressAndDeactivatesOnRelease() {
        FreeCamModule module = new FreeCamModule();

        module.onKey(true);
        assertTrue(module.isActive());
        module.move(1.0, 2.0, 3.0);
        assertArrayEquals(new double[] {1.0, 2.0, 3.0}, module.position(), 0.0);

        module.onKey(false);
        assertFalse(module.isActive());
        module.move(4.0, 5.0, 6.0);
        assertArrayEquals(new double[] {1.0, 2.0, 3.0}, module.position(), 0.0);
    }

    @Test
    void toggleModeChangesOnlyOnPress() {
        FreeCamModule module = new FreeCamModule();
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
    void speedScalesAndAccumulatesPosition() {
        FreeCamModule module = new FreeCamModule();
        module.setting("speed").setNumber(2.5);
        module.onKey(true);

        module.move(1.0, -2.0, 0.5);
        module.move(-0.4, 1.0, 2.0);

        assertArrayEquals(new double[] {1.5, -2.5, 6.25}, module.position(), 0.0000001);
    }

    @Test
    void resetDisableAndWorldLeaveClearState() {
        FreeCamModule module = new FreeCamModule();
        FakeGame game = new FakeGame();
        module.onKey(true);
        module.move(3.0, 4.0, 5.0);

        module.reset();
        assertFalse(module.isActive());
        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, module.position(), 0.0);

        module.onKey(true);
        module.move(1.0, 1.0, 1.0);
        module.setEnabled(true);
        module.setEnabled(false);
        assertFalse(module.isActive());
        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, module.position(), 0.0);

        module.onKey(true);
        module.move(2.0, 2.0, 2.0);
        module.onWorldLeave(game);
        assertFalse(module.isActive());
        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, module.position(), 0.0);
    }
}
