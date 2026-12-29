package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NoHitDelayModuleTest {
    @Test
    void alwaysModeAlwaysAllowsAttack() {
        NoHitDelayModule module = new NoHitDelayModule();
        module.setting("mode").setMode("ALWAYS");
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        module.onAttack(game);
        assertTrue(module.canAttack(game));
        game.tick();
        assertTrue(module.canAttack(game));
    }

    @Test
    void legitModeWithZeroDelayAlwaysAllowsAttack() {
        NoHitDelayModule module = new NoHitDelayModule();
        module.setting("delay_ticks").setNumber(0.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        module.onAttack(game);
        assertTrue(module.canAttack(game));
        game.tick();
        assertTrue(module.canAttack(game));
    }

    @Test
    void legitModeWithTwoTickDelayWaitsForTwoTicks() {
        NoHitDelayModule module = new NoHitDelayModule();
        module.setting("delay_ticks").setNumber(2.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        module.onAttack(game);
        assertFalse(module.canAttack(game));
        game.tick();
        assertFalse(module.canAttack(game));
        game.tick();
        assertTrue(module.canAttack(game));
    }

    @Test
    void noRecordedAttackMeansAttackIsAllowed() {
        NoHitDelayModule module = new NoHitDelayModule();
        module.setting("delay_ticks").setNumber(4.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertTrue(module.canAttack(game));
        assertEquals(Long.MAX_VALUE, module.ticksSinceAttack(game));
    }

    @Test
    void ticksSinceAttackTracksTheGameClock() {
        NoHitDelayModule module = new NoHitDelayModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        game.tick();
        game.tick();
        module.onAttack(game);
        assertEquals(0L, module.ticksSinceAttack(game));
        game.tick();
        assertEquals(1L, module.ticksSinceAttack(game));
    }

    @Test
    void disabledOrOutOfWorldAlwaysAllowsAttack() {
        NoHitDelayModule module = new NoHitDelayModule();
        FakeGame game = new FakeGame();
        assertTrue(module.canAttack(game));
        module.setEnabled(true);
        game.inWorld = false;
        assertTrue(module.canAttack(game));
    }

    @Test
    void worldLeaveResetsAttackWindow() {
        NoHitDelayModule module = new NoHitDelayModule();
        module.setting("delay_ticks").setNumber(4.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        module.onAttack(game);
        assertFalse(module.canAttack(game));
        module.onWorldLeave(game);
        assertTrue(module.canAttack(game));
        assertEquals(Long.MAX_VALUE, module.ticksSinceAttack(game));
    }

    @Test
    void disablingResetsAttackWindow() {
        NoHitDelayModule module = new NoHitDelayModule();
        module.setting("delay_ticks").setNumber(4.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        module.onAttack(game);
        module.setEnabled(false);
        module.setEnabled(true);
        assertEquals(Long.MAX_VALUE, module.ticksSinceAttack(game));
    }
}
