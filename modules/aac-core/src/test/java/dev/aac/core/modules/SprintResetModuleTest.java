package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SprintResetModuleTest {
    @Test
    void exposesExpectedIdentityAndSettings() {
        SprintResetModule module = new SprintResetModule();

        assertEquals("sprint_reset", module.id());
        assertEquals(Category.COMBAT, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals("LEGIT", module.setting("mode").modes()[0]);
        assertEquals("STATIC", module.setting("mode").modes()[1]);
        assertEquals(1.0, module.setting("delay").asNumber(), 0.0);
        assertEquals(0.0, module.setting("delay").min(), 0.0);
        assertEquals(5.0, module.setting("delay").max(), 0.0);
        assertEquals(1.0, module.setting("delay").step(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
        assertEquals(0.0, module.setting("chance").min(), 0.0);
        assertEquals(100.0, module.setting("chance").max(), 0.0);
        assertEquals(5.0, module.setting("chance").step(), 0.0);
    }

    @Test
    void requiresEnabledWorldSprintingForwardAndAttack() {
        SprintResetModule module = new SprintResetModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldReset(true, true, true, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldReset(true, true, true, game));
        game.inWorld = true;
        assertFalse(module.shouldReset(false, true, true, game));
        assertFalse(module.shouldReset(true, false, true, game));
        assertFalse(module.shouldReset(true, true, false, game));
        assertTrue(module.shouldReset(true, true, true, game));
    }

    @Test
    void enforcesDelayFromSuccessfulResetTick() {
        SprintResetModule module = new SprintResetModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);

        assertTrue(module.shouldReset(true, true, true, game));
        assertFalse(module.shouldReset(true, true, true, game));
        game.ticks = 1L;
        assertTrue(module.shouldReset(true, true, true, game));
    }

    @Test
    void failedChanceDoesNotStartCooldown() {
        SprintResetModule module = new SprintResetModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("chance").setNumber(0.0);

        assertFalse(module.shouldReset(true, true, true, game));
        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldReset(true, true, true, game));
    }

    @Test
    void usesPinnedRandomSourceForIntermediateChance() {
        SprintResetModule module = new SprintResetModule();
        FakeGame game = new FakeGame();
        Rng expected = new Rng(77L);
        module.setRngForTests(new Rng(77L));
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        module.setting("chance").setNumber(50.0);

        assertEquals(expected.chance(0.5), module.shouldReset(true, true, true, game));
        game.ticks = 1L;
        assertEquals(expected.chance(0.5), module.shouldReset(true, true, true, game));
    }

    @Test
    void disablingAndLeavingWorldResetCooldown() {
        SprintResetModule module = new SprintResetModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);

        assertTrue(module.shouldReset(true, true, true, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldReset(true, true, true, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldReset(true, true, true, game));
    }
}
