package dev.aac.core.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoJumpDelayModuleTest {
    @Test
    void gatesJumpRequestsByConfiguredTicks() {
        NoJumpDelayModule module = new NoJumpDelayModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("delay").setNumber(2.0D);
        game.jumpKey = true;
        assertTrue(module.canJump(game));
        assertEquals(0L, module.ticksSinceJump(game));
        assertFalse(module.canJump(game));
        game.tick();
        assertFalse(module.canJump(game));
        game.tick();
        assertTrue(module.canJump(game));
    }

    @Test
    void bypassesWhenKeyNotHeldDisabledOrOutsideWorld() {
        NoJumpDelayModule module = new NoJumpDelayModule();
        FakeGame game = new FakeGame();
        assertTrue(module.canJump(game));
        module.setEnabled(true);
        module.setting("delay").setNumber(4.0D);
        game.jumpKey = true;
        assertTrue(module.canJump(game));
        game.jumpKey = false;
        assertTrue(module.canJump(game));
        game.inWorld = false;
        assertTrue(module.canJump(game));
    }

    @Test
    void confirmedJumpAndLifecycleResetAreTracked() {
        NoJumpDelayModule module = new NoJumpDelayModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.onJump(game);
        assertEquals(0L, module.ticksSinceJump(game));
        module.onWorldLeave(game);
        assertEquals(Long.MAX_VALUE, module.ticksSinceJump(game));
    }
}
