package dev.aac.core.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoHealModuleTest {
    @Test
    void checksEnableWorldHealthAndSelectedItemCount() {
        AutoHealModule module = new AutoHealModule();
        FakeGame game = new FakeGame();
        assertFalse(module.shouldHeal(10.0f, 1, 1, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldHeal(10.0f, 1, 1, game));
        game.inWorld = true;
        assertFalse(module.shouldHeal(0.0f, 1, 1, game));
        assertFalse(module.shouldHeal(-1.0f, 1, 1, game));
        assertFalse(module.shouldHeal(12.5f, 1, 1, game));
        assertFalse(module.shouldHeal(10.0f, 0, 1, game));
        assertTrue(module.shouldHeal(12.0f, 1, 1, game));
        module.setting("mode").setMode("GAPPLE");
        game.ticks = 4L;
        assertFalse(module.shouldHeal(10.0f, 1, 0, game));
        assertTrue(module.shouldHeal(10.0f, 1, 1, game));
    }

    @Test
    void delayAndDisplayOnlyHoldingSettingDoNotChangeContract() {
        AutoHealModule module = new AutoHealModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        assertTrue(module.shouldHeal(10.0f, 1, 1, game));
        assertFalse(module.shouldHeal(10.0f, 1, 1, game));
        module.setting("only_when_holding").setBool(true);
        game.ticks = 4L;
        assertTrue(module.shouldHeal(10.0f, 1, 1, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldHeal(10.0f, 1, 1, game));
    }

    @Test
    void disableResetsCooldown() {
        AutoHealModule module = new AutoHealModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        assertTrue(module.shouldHeal(10.0f, 1, 1, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldHeal(10.0f, 1, 1, game));
    }
}
