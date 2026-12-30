package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

class AutoBlockModuleTest {
    @Test
    void exposesExpectedIdentityAndDefaults() {
        AutoBlockModule module = new AutoBlockModule();

        assertEquals("auto_block", module.id());
        assertEquals(Category.COMBAT, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(5, module.setting("mode").modes().length);
        assertEquals(3.5D, module.setting("range").asNumber(), 0.0D);
        assertEquals(100.0D, module.setting("chance").asNumber(), 0.0D);
        assertEquals(1.0D, module.setting("delay").asNumber(), 0.0D);
    }

    @Test
    void rejectsDisabledNullWorldAndOutOfWorld() {
        AutoBlockModule module = new AutoBlockModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldBlock(true, 2.0D, false, game));
        module.setEnabled(true);
        assertFalse(module.shouldBlock(true, 2.0D, false, null));
        game.inWorld = false;
        assertFalse(module.shouldBlock(true, 2.0D, false, game));
    }

    @Test
    void rejectsMissingSwordInvalidDistanceAndUseKey() {
        AutoBlockModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldBlock(false, 2.0D, false, game));
        assertFalse(module.shouldBlock(true, 0.0D, false, game));
        assertFalse(module.shouldBlock(true, -1.0D, false, game));
        assertFalse(module.shouldBlock(true, 3.6D, false, game));
        assertFalse(module.shouldBlock(true, 2.0D, true, game));
    }

    @Test
    void acceptsDistanceAtRangeBoundary() {
        AutoBlockModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertTrue(module.shouldBlock(true, 3.5D, false, game));
    }

    @Test
    void successfulBlockStartsTickCooldown() {
        AutoBlockModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertTrue(module.shouldBlock(true, 2.0D, false, game));
        assertFalse(module.shouldBlock(true, 2.0D, false, game));
        game.tick();
        assertTrue(module.shouldBlock(true, 2.0D, false, game));
    }

    @Test
    void zeroDelayAllowsEachEligibleTick() {
        AutoBlockModule module = enabledModule();
        module.setting("delay").setNumber(0.0D);
        FakeGame game = new FakeGame();

        assertTrue(module.shouldBlock(true, 2.0D, false, game));
        assertTrue(module.shouldBlock(true, 2.0D, false, game));
    }

    @Test
    void chanceCanRejectAndCanBeDeterministicallyAccepted() {
        AutoBlockModule rejected = enabledModule();
        rejected.setting("chance").setNumber(0.0D);
        rejected.setRngForTests(new Rng(7L));
        assertFalse(rejected.shouldBlock(true, 2.0D, false, new FakeGame()));

        AutoBlockModule accepted = enabledModule();
        accepted.setting("chance").setNumber(100.0D);
        accepted.setRngForTests(new Rng(7L));
        assertTrue(accepted.shouldBlock(true, 2.0D, false, new FakeGame()));
    }

    @Test
    void worldLeaveAndDisableResetCooldown() {
        AutoBlockModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertTrue(module.shouldBlock(true, 2.0D, false, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldBlock(true, 2.0D, false, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldBlock(true, 2.0D, false, game));
    }

    private static AutoBlockModule enabledModule() {
        AutoBlockModule module = new AutoBlockModule();
        module.setEnabled(true);
        return module;
    }
    @Test
    void exposesInteractSwapDualModesAndDualAllowsHeldUseKey() {
        AutoBlockModule module = new AutoBlockModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        module.setting("chance").setNumber(100.0);
        module.setting("delay").setNumber(0.0);
        assertFalse(module.shouldBlock(true, 2.0, true, game));
        module.setting("mode").setMode("INTERACT");
        assertTrue(module.isInteractMode());
        assertFalse(module.isSwapMode());
        assertFalse(module.isDualMode());
        module.setting("mode").setMode("SWAP");
        assertTrue(module.isSwapMode());
        module.setting("mode").setMode("DUAL");
        assertTrue(module.isDualMode());
        assertTrue(module.shouldBlock(true, 2.0, true, game));
    }

}
