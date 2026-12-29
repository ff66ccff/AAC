package dev.aac.core.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoArmorModuleTest {
    @Test
    void scoreUsesDefenseTierDurabilityAndUnbreakableWeights() {
        assertEquals(46.0D, AutoArmorModule.score(3, 2, 5, 10, false), 1.0e-9D);
        assertEquals(28.0D, AutoArmorModule.score(0, 0, 0, 0, true), 1.0e-9D);
        assertEquals(38.0D, AutoArmorModule.score(3, 0, 20, 10, false), 1.0e-9D);
        assertEquals(30.0D, AutoArmorModule.score(3, 0, -1, 10, false), 1.0e-9D);
    }

    @Test
    void swapRequiresUpgradeAndHonorsTickCooldown() {
        AutoArmorModule module = new AutoArmorModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        assertFalse(module.shouldSwap(10.0D, 10.0D, game));
        assertFalse(module.shouldSwap(10.0D, 10.0D - 1.0e-10D, game));
        assertTrue(module.shouldSwap(11.0D, 10.0D, game));
        assertFalse(module.shouldSwap(12.0D, 10.0D, game));
        game.tick();
        assertFalse(module.shouldSwap(12.0D, 10.0D, game));
        game.tick();
        assertTrue(module.shouldSwap(12.0D, 10.0D, game));
    }

    @Test
    void swapRejectsDisabledAndOutOfWorld() {
        AutoArmorModule module = new AutoArmorModule();
        FakeGame game = new FakeGame();
        assertFalse(module.shouldSwap(2.0D, 1.0D, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldSwap(2.0D, 1.0D, game));
    }
}
