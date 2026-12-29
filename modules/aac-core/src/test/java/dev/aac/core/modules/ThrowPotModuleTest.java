package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThrowPotModuleTest {
    @Test
    void requiresEnabledWorldValidHealthAndPotion() {
        ThrowPotModule module = new ThrowPotModule();
        FakeGame game = new FakeGame();
        module.setRngForTests(new Rng(1L));
        assertFalse(module.shouldThrow(10.0f, 1, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldThrow(10.0f, 1, game));
        game.inWorld = true;
        assertFalse(module.shouldThrow(0.0f, 1, game));
        assertFalse(module.shouldThrow(-1.0f, 1, game));
        assertFalse(module.shouldThrow(14.5f, 1, game));
        assertFalse(module.shouldThrow(10.0f, 0, game));
        assertTrue(module.shouldThrow(14.0f, 1, game));
    }

    @Test
    void chanceAndDelayAreDeterministicAndUseSuccessfulDecisionTick() {
        ThrowPotModule module = new ThrowPotModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setRngForTests(new Rng(2L));
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldThrow(10.0f, 1, game));
        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldThrow(10.0f, 1, game));
        assertFalse(module.shouldThrow(10.0f, 1, game));
        game.ticks = 1L;
        assertFalse(module.shouldThrow(10.0f, 1, game));
        game.ticks = 2L;
        assertTrue(module.shouldThrow(10.0f, 1, game));
    }

    @Test
    void disableAndWorldLeaveResetCooldown() {
        ThrowPotModule module = new ThrowPotModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setRngForTests(new Rng(3L));
        assertTrue(module.shouldThrow(10.0f, 1, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldThrow(10.0f, 1, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldThrow(10.0f, 1, game));
    }
}
