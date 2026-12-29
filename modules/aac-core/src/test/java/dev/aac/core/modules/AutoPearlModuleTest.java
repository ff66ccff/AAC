package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoPearlModuleTest {
    @Test
    void exposesExpectedIdentityAndSettings() {
        AutoPearlModule module = new AutoPearlModule();

        assertEquals("auto_pearl", module.id());
        assertEquals(Category.MOVEMENT, module.category());
        assertEquals("SMART", module.setting("mode").asModeName());
        assertEquals(8.0, module.setting("distance").asNumber(), 0.0);
        assertEquals(2.0, module.setting("delay").asNumber(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
        assertFalse(module.setting("only_while_falling").asBool());
    }

    @Test
    void requiresEnabledModuleAndWorld() {
        AutoPearlModule module = new AutoPearlModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldThrow(8.0, false, false, 1, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldThrow(8.0, false, false, 1, game));
    }

    @Test
    void validatesPearlsDistanceAndFallingSetting() {
        AutoPearlModule module = new AutoPearlModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);

        assertFalse(module.shouldThrow(8.0, false, false, 0, game));
        assertFalse(module.shouldThrow(0.0, false, false, 1, game));
        assertFalse(module.shouldThrow(-1.0, false, false, 1, game));
        assertFalse(module.shouldThrow(7.5, false, false, 1, game));
        assertTrue(module.shouldThrow(8.0, false, false, 1, game));

        module.setting("only_while_falling").setBool(true);
        module.setting("delay").setNumber(0.0);
        assertFalse(module.shouldThrow(8.0, true, false, 1, game));
        assertTrue(module.shouldThrow(8.0, false, false, 1, game));
    }

    @Test
    void enforcesDelayFromSuccessfulDecisionTick() {
        AutoPearlModule module = new AutoPearlModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setRngForTests(new Rng(1L));

        assertTrue(module.shouldThrow(8.0, false, false, 1, game));
        assertFalse(module.shouldThrow(8.0, false, false, 1, game));
        game.ticks = 1L;
        assertFalse(module.shouldThrow(8.0, false, false, 1, game));
        game.ticks = 2L;
        assertTrue(module.shouldThrow(8.0, false, false, 1, game));
    }

    @Test
    void chanceZeroRejectsAndChanceOneHundredAccepts() {
        AutoPearlModule module = new AutoPearlModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setRngForTests(new Rng(2L));
        module.setting("delay").setNumber(0.0);
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldThrow(8.0, false, false, 1, game));

        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldThrow(8.0, false, false, 1, game));
    }

    @Test
    void disablingAndLeavingWorldResetCooldown() {
        AutoPearlModule module = new AutoPearlModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);

        assertTrue(module.shouldThrow(8.0, false, false, 1, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldThrow(8.0, false, false, 1, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldThrow(8.0, false, false, 1, game));
    }
}
