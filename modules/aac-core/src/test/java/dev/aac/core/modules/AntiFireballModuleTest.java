package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

class AntiFireballModuleTest {
    private static AntiFireballModule enabled() {
        AntiFireballModule module = new AntiFireballModule();
        module.setRngForTests(new Rng(123L));
        module.setEnabled(true);
        return module;
    }

    @Test
    void identityAndDefaultSettingsMatchContract() {
        AntiFireballModule module = new AntiFireballModule();
        assertEquals("anti_fireball", module.id());
        assertEquals(Category.COMBAT, module.category());
        assertArrayEquals(new String[] {"LEGIT", "AGGRESSIVE"}, module.setting("mode").modes());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(6.0, module.setting("range").asNumber(), 0.0);
        assertEquals(1.0, module.setting("delay").asNumber(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
    }

    @Test
    void requiresEnabledModuleWorldPositiveDistanceAndSpeedWithinRange() {
        AntiFireballModule module = new AntiFireballModule();
        FakeGame game = new FakeGame();
        assertFalse(module.shouldAttack(2.0, 1.0, game));
        module.setEnabled(true);
        assertFalse(module.shouldAttack(0.0, 1.0, game));
        assertFalse(module.shouldAttack(-1.0, 1.0, game));
        assertFalse(module.shouldAttack(6.01, 1.0, game));
        assertFalse(module.shouldAttack(2.0, 0.0, game));
        assertFalse(module.shouldAttack(2.0, -0.1, game));
        assertFalse(module.shouldAttack(2.0, 1.0, null));
        game.inWorld = false;
        assertFalse(module.shouldAttack(2.0, 1.0, game));
    }

    @Test
    void acceptsBothDistanceBoundaries() {
        AntiFireballModule module = enabled();
        FakeGame game = new FakeGame();
        module.setting("delay").setNumber(0.0);
        assertTrue(module.shouldAttack(2.0, 0.01, game));
        assertTrue(module.shouldAttack(6.0, 0.01, game));
    }

    @Test
    void delayStartsAfterSuccessfulAttackAndUsesTickCount() {
        AntiFireballModule module = enabled();
        module.setting("delay").setNumber(2.0);
        FakeGame game = new FakeGame();
        assertTrue(module.shouldAttack(3.0, 1.0, game));
        assertFalse(module.shouldAttack(3.0, 1.0, game));
        game.ticks = 1L;
        assertFalse(module.shouldAttack(3.0, 1.0, game));
        game.ticks = 2L;
        assertTrue(module.shouldAttack(3.0, 1.0, game));
    }

    @Test
    void chanceZeroFailsAndFailedRollDoesNotStartDelay() {
        AntiFireballModule module = enabled();
        module.setting("chance").setNumber(0.0);
        module.setting("delay").setNumber(5.0);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldAttack(3.0, 1.0, game));
        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldAttack(3.0, 1.0, game));
    }

    @Test
    void disableAndWorldLeaveResetCooldown() {
        AntiFireballModule module = enabled();
        module.setting("delay").setNumber(5.0);
        FakeGame game = new FakeGame();
        assertTrue(module.shouldAttack(3.0, 1.0, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldAttack(3.0, 1.0, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldAttack(3.0, 1.0, game));
    }
}
