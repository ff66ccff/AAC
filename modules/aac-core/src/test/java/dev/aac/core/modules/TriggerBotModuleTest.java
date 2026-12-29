package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

class TriggerBotModuleTest {
    private static TriggerBotModule enabled() {
        TriggerBotModule module = new TriggerBotModule();
        module.setRngForTests(new Rng(123L));
        module.setEnabled(true);
        return module;
    }

    @Test
    void identityAndDefaultSettingsMatchContract() {
        TriggerBotModule module = new TriggerBotModule();
        assertEquals("triggerbot", module.id());
        assertEquals(Category.COMBAT, module.category());
        assertArrayEquals(new String[] {"SINGLE", "MULTI"}, module.setting("mode").modes());
        assertEquals("SINGLE", module.setting("mode").asModeName());
        assertEquals(3.2, module.setting("range").asNumber(), 0.0);
        assertEquals(0.0, module.setting("delay").asNumber(), 0.0);
        assertFalse(module.setting("only_while_holding").asBool());
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
    }

    @Test
    void noTargetAndOutsideRangeClearThePreviousTarget() {
        TriggerBotModule module = enabled();
        FakeGame game = new FakeGame();
        assertFalse(module.shouldAttack(game));
        module.onTarget(true, 2.0, 1L);
        assertTrue(module.shouldAttack(game));
        module.onTarget(false, 1.0, 2L);
        assertFalse(module.shouldAttack(game));
        module.onTarget(true, 2.0, 3L);
        assertTrue(module.shouldAttack(game));
        module.onTarget(true, 3.21, 4L);
        assertFalse(module.shouldAttack(game));
    }

    @Test
    void targetAtRangeBoundaryTriggers() {
        TriggerBotModule module = enabled();
        FakeGame game = new FakeGame();
        module.setting("mode").setMode("MULTI");
        module.onTarget(true, 3.2, 10L);
        assertTrue(module.shouldAttack(game));
        assertEquals(0, game.leftClicks);
    }

    @Test
    void delayRequiresTheConfiguredTickGap() {
        TriggerBotModule module = enabled();
        module.setting("delay").setNumber(2.0);
        FakeGame game = new FakeGame();
        module.onTarget(true, 2.0, 0L);
        assertTrue(module.shouldAttack(game));
        assertFalse(module.shouldAttack(game));
        module.onTarget(false, 0.0, 1L);
        module.onTarget(true, 2.0, 1L);
        assertFalse(module.shouldAttack(game));
        module.onTarget(true, 2.0, 2L);
        assertTrue(module.shouldAttack(game));
    }

    @Test
    void zeroChanceNeverTriggers() {
        TriggerBotModule module = enabled();
        module.setting("chance").setNumber(0.0);
        FakeGame game = new FakeGame();
        module.onTarget(true, 2.0, 4L);
        assertFalse(module.shouldAttack(game));
        module.onTarget(true, 2.0, 5L);
        assertFalse(module.shouldAttack(game));
    }

    @Test
    void seededChanceDoesNotStartDelayWhenTheRollFails() {
        TriggerBotModule module = enabled();
        module.setRngForTests(new Rng(1L));
        module.setting("chance").setNumber(50.0);
        module.setting("delay").setNumber(5.0);
        FakeGame game = new FakeGame();
        module.onTarget(true, 2.0, 3L);
        assertFalse(module.shouldAttack(game));
        module.setting("chance").setNumber(75.0);
        module.onTarget(true, 2.0, 4L);
        assertTrue(module.shouldAttack(game));
    }

    @Test
    void onlyWhileHoldingUsesGameUseKeyState() {
        TriggerBotModule module = enabled();
        module.setting("only_while_holding").setBool(true);
        FakeGame game = new FakeGame();
        module.onTarget(true, 2.0, 7L);
        game.useKey = false;
        assertFalse(module.shouldAttack(game));
        game.useKey = true;
        assertTrue(module.shouldAttack(game));
    }

    @Test
    void disabledAndWorldLeaveClearTargetAndAttackState() {
        TriggerBotModule module = enabled();
        module.setting("delay").setNumber(5.0);
        FakeGame game = new FakeGame();
        module.onTarget(true, 2.0, 20L);
        assertTrue(module.shouldAttack(game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertFalse(module.shouldAttack(game));
        module.onTarget(true, 2.0, 21L);
        assertTrue(module.shouldAttack(game));
        module.onWorldLeave(game);
        assertFalse(module.shouldAttack(game));
        module.onTarget(true, 2.0, 22L);
        assertTrue(module.shouldAttack(game));
    }

    @Test
    void disabledOrOutOfWorldNeverTriggers() {
        TriggerBotModule module = new TriggerBotModule();
        FakeGame game = new FakeGame();
        module.onTarget(true, 2.0, 1L);
        assertFalse(module.shouldAttack(game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldAttack(game));
        assertFalse(module.shouldAttack(null));
    }
}
