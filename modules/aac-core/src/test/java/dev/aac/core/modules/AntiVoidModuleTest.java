package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

class AntiVoidModuleTest {
    private static AntiVoidModule enabled() {
        AntiVoidModule module = new AntiVoidModule();
        module.setRngForTests(new Rng(123L));
        module.setEnabled(true);
        return module;
    }

    @Test
    void identityAndDefaultSettingsMatchContract() {
        AntiVoidModule module = new AntiVoidModule();
        assertEquals("anti_void", module.id());
        assertEquals(Category.MOVEMENT, module.category());
        assertArrayEquals(new String[] {"LEGIT", "STATIC"}, module.setting("mode").modes());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(64.0, module.setting("height").asNumber(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
        assertEquals(2.0, module.setting("delay").asNumber(), 0.0);
    }

    @Test
    void requiresEnabledModuleWorldAirbornePlayerBelowHeightAndDownwardMotion() {
        AntiVoidModule module = new AntiVoidModule();
        FakeGame game = new FakeGame();
        assertFalse(module.shouldSave(false, 64.0, -0.1, game));
        module.setEnabled(true);
        assertFalse(module.shouldSave(true, 64.0, -0.1, game));
        assertFalse(module.shouldSave(false, 64.01, -0.1, game));
        assertFalse(module.shouldSave(false, 64.0, 0.0, game));
        assertFalse(module.shouldSave(false, 64.0, 0.1, game));
        assertFalse(module.shouldSave(false, 64.0, -0.1, null));
        game.inWorld = false;
        assertFalse(module.shouldSave(false, 64.0, -0.1, game));
    }

    @Test
    void acceptsHeightBoundaryAndAnyNegativeFallSpeed() {
        AntiVoidModule module = enabled();
        FakeGame game = new FakeGame();
        assertTrue(module.shouldSave(false, 64.0, -0.01, game));
    }

    @Test
    void delayStartsAfterSuccessfulSaveAndUsesTickCount() {
        AntiVoidModule module = enabled();
        FakeGame game = new FakeGame();
        assertTrue(module.shouldSave(false, 64.0, -1.0, game));
        assertFalse(module.shouldSave(false, 64.0, -1.0, game));
        game.ticks = 1L;
        assertFalse(module.shouldSave(false, 64.0, -1.0, game));
        game.ticks = 2L;
        assertTrue(module.shouldSave(false, 64.0, -1.0, game));
    }

    @Test
    void zeroChanceFailsWithoutStartingDelay() {
        AntiVoidModule module = enabled();
        FakeGame game = new FakeGame();
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldSave(false, 64.0, -1.0, game));
        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldSave(false, 64.0, -1.0, game));
    }

    @Test
    void disableAndWorldLeaveResetCooldown() {
        AntiVoidModule module = enabled();
        FakeGame game = new FakeGame();
        assertTrue(module.shouldSave(false, 64.0, -1.0, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldSave(false, 64.0, -1.0, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldSave(false, 64.0, -1.0, game));
    }
}
