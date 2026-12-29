package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JumpResetModuleTest {
    @Test
    void exposesExpectedIdentityAndSettings() {
        JumpResetModule module = new JumpResetModule();

        assertEquals("jump_reset", module.id());
        assertEquals(Category.COMBAT, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(2.0, module.setting("delay").asNumber(), 0.0);
        assertEquals(0.0, module.setting("delay").min(), 0.0);
        assertEquals(10.0, module.setting("delay").max(), 0.0);
        assertEquals(1.0, module.setting("delay").step(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
        assertEquals(0.0, module.setting("chance").min(), 0.0);
        assertEquals(100.0, module.setting("chance").max(), 0.0);
        assertEquals(5.0, module.setting("chance").step(), 0.0);
        assertTrue(module.setting("only_while_moving").asBool());
    }

    @Test
    void requiresEnabledWorldGroundAndMovement() {
        JumpResetModule module = new JumpResetModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldJump(true, true, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldJump(true, true, game));
        game.inWorld = true;
        assertFalse(module.shouldJump(true, false, game));
        assertFalse(module.shouldJump(false, true, game));
        assertTrue(module.shouldJump(true, true, game));
    }

    @Test
    void enforcesDelayFromSuccessfulDecisionTick() {
        JumpResetModule module = new JumpResetModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setRngForTests(new Rng(1L));

        assertTrue(module.shouldJump(true, true, game));
        assertFalse(module.shouldJump(true, true, game));
        game.ticks = 1L;
        assertFalse(module.shouldJump(true, true, game));
        game.ticks = 2L;
        assertTrue(module.shouldJump(true, true, game));
    }

    @Test
    void chanceControlsApprovalWithoutStartingCooldownOnFailure() {
        JumpResetModule module = new JumpResetModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldJump(true, true, game));

        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldJump(true, true, game));
    }

    @Test
    void usesThePinnedRandomSourceForIntermediateChance() {
        JumpResetModule module = new JumpResetModule();
        FakeGame game = new FakeGame();
        Rng expected = new Rng(77L);
        module.setRngForTests(new Rng(77L));
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        module.setting("chance").setNumber(50.0);

        assertEquals(expected.chance(0.5), module.shouldJump(true, true, game));
        game.ticks = 1L;
        assertEquals(expected.chance(0.5), module.shouldJump(true, true, game));
    }

    @Test
    void disablingAndLeavingWorldResetCooldown() {
        JumpResetModule module = new JumpResetModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);

        assertTrue(module.shouldJump(true, true, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldJump(true, true, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldJump(true, true, game));
    }
}
