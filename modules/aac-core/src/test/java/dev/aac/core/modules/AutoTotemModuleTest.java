package dev.aac.core.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoTotemModuleTest {
    @Test
    void requiresEnabledWorldInventoryAndEmptyOffhand() {
        AutoTotemModule module = new AutoTotemModule();
        FakeGame game = new FakeGame();
        assertFalse(module.shouldEquipTotem(5.0f, 1, false, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldEquipTotem(5.0f, 1, false, game));
        game.inWorld = true;
        assertFalse(module.shouldEquipTotem(5.0f, 0, false, game));
        assertFalse(module.shouldEquipTotem(5.0f, 1, true, game));
        assertFalse(module.shouldEquipTotem(6.5f, 1, false, game));
        assertFalse(module.shouldEquipTotem(0.0f, 1, false, game));
        assertTrue(module.shouldEquipTotem(6.0f, 1, false, game));
    }

    @Test
    void alwaysModeAndSmartModeRespectHealthAndDelay() {
        AutoTotemModule module = new AutoTotemModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("mode").setMode("ALWAYS");
        assertTrue(module.shouldEquipTotem(20.0f, 1, false, game));
        assertFalse(module.shouldEquipTotem(2.0f, 1, false, game));
        game.ticks = 1L;
        module.setting("mode").setMode("SMART");
        assertTrue(module.shouldEquipTotem(6.0f, 1, false, game));
        assertFalse(module.shouldEquipTotem(6.0f, 1, false, game));
        game.ticks = 2L;
        assertFalse(module.shouldEquipTotem(6.5f, 1, false, game));
        assertFalse(module.shouldEquipTotem(-1.0f, 1, false, game));
    }

    @Test
    void holdingSettingIsDisplayOnlyAndLifecycleResetsCooldown() {
        AutoTotemModule module = new AutoTotemModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("mode").setMode("ALWAYS");
        assertTrue(module.shouldEquipTotem(20.0f, 1, false, game));
        module.setting("only_while_holding").setBool(true);
        game.ticks = 1L;
        assertTrue(module.shouldEquipTotem(20.0f, 1, false, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldEquipTotem(20.0f, 1, false, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldEquipTotem(20.0f, 1, false, game));
    }
}
