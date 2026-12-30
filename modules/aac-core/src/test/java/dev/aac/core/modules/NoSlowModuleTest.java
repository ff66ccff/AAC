package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

class NoSlowModuleTest {
    @Test
    void exposesExpectedIdentityAndSettings() {
        NoSlowModule module = new NoSlowModule();

        assertEquals("no_slow", module.id());
        assertEquals(Category.MOVEMENT, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
        assertEquals(0.0, module.setting("chance").min(), 0.0);
        assertEquals(100.0, module.setting("chance").max(), 0.0);
        assertEquals(5.0, module.setting("chance").step(), 0.0);
        assertEquals(0.0, module.setting("delay").asNumber(), 0.0);
        assertEquals(0.0, module.setting("delay").min(), 0.0);
        assertEquals(5.0, module.setting("delay").max(), 0.0);
        assertEquals(1.0, module.setting("delay").step(), 0.0);
    }

    @Test
    void requiresEnabledWorldItemUseAndSprintKey() {
        NoSlowModule module = new NoSlowModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldKeepSprinting(true, true, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldKeepSprinting(true, true, game));
        game.inWorld = true;
        assertFalse(module.shouldKeepSprinting(false, true, game));
        assertFalse(module.shouldKeepSprinting(true, false, game));
        assertTrue(module.shouldKeepSprinting(true, true, game));
    }

    @Test
    void enforcesDelayFromSuccessfulDecisionTick() {
        NoSlowModule module = new NoSlowModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("delay").setNumber(2.0);

        assertTrue(module.shouldKeepSprinting(true, true, game));
        assertFalse(module.shouldKeepSprinting(true, true, game));
        game.ticks = 1L;
        assertFalse(module.shouldKeepSprinting(true, true, game));
        game.ticks = 2L;
        assertTrue(module.shouldKeepSprinting(true, true, game));
    }

    @Test
    void failedChanceDoesNotStartCooldown() {
        NoSlowModule module = new NoSlowModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("delay").setNumber(5.0);
        module.setting("chance").setNumber(0.0);

        assertFalse(module.shouldKeepSprinting(true, true, game));
        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldKeepSprinting(true, true, game));
    }

    @Test
    void usesPinnedRandomSourceForChance() {
        NoSlowModule module = new NoSlowModule();
        FakeGame game = new FakeGame();
        Rng expected = new Rng(77L);
        module.setRngForTests(new Rng(77L));
        module.setEnabled(true);
        module.setting("chance").setNumber(50.0);

        assertEquals(expected.chance(0.5), module.shouldKeepSprinting(true, true, game));
        game.ticks = 1L;
        assertEquals(expected.chance(0.5), module.shouldKeepSprinting(true, true, game));
    }

    @Test
    void ncpAndInteractModesExposeGateAndSlowFactor() {
        NoSlowModule module = new NoSlowModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        assertFalse(module.isNcpMode());
        assertFalse(module.isInteractMode());
        module.setting("slow_amount").setNumber(30.0);
        assertEquals(0.7, module.slowdownFactor(true, "OTHER", game), 1e-9);
        assertEquals(-1.0, module.slowdownFactor(false, "OTHER", game), 1e-9);
        module.setting("allow_consume").setBool(false);
        assertEquals(-1.0, module.slowdownFactor(true, "CONSUME", game), 1e-9);
        module.setting("allow_consume").setBool(true);
        module.setting("only_while_moving").setBool(true);
        game.forwardKey = false;
        game.backKey = false;
        assertEquals(-1.0, module.slowdownFactor(true, "OTHER", game), 1e-9);
        game.forwardKey = true;
        assertEquals(0.7, module.slowdownFactor(true, "OTHER", game), 1e-9);
        module.setting("only_while_moving").setBool(false);
        module.setting("pause_on_sneak").setBool(true);
        game.sneaking = true;
        assertEquals(-1.0, module.slowdownFactor(true, "OTHER", game), 1e-9);
        game.sneaking = false;

        module.setting("mode").setMode("NCP");
        assertTrue(module.isNcpMode());
        assertTrue(module.shouldSendNcp(true, true, "OTHER", game));
        assertFalse(module.shouldSendNcp(true, false, "OTHER", game));
        assertFalse(module.shouldSendNcp(false, true, "OTHER", game));
        assertFalse(module.shouldInterceptInteract("OTHER", game));

        module.setting("mode").setMode("INTERACT");
        assertTrue(module.isInteractMode());
        assertTrue(module.shouldInterceptInteract("OTHER", game));
        module.setting("allow_consume").setBool(false);
        assertFalse(module.shouldInterceptInteract("CONSUME", game));
        assertFalse(module.shouldSendNcp(true, true, "OTHER", game));
    }

    @Test
    void disablingAndLeavingWorldResetCooldown() {
        NoSlowModule module = new NoSlowModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("delay").setNumber(5.0);

        assertTrue(module.shouldKeepSprinting(true, true, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldKeepSprinting(true, true, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldKeepSprinting(true, true, game));
    }
}
