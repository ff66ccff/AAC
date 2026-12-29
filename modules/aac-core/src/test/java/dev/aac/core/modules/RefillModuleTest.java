package dev.aac.core.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests refill threshold, cooldown, and slot selection behavior. */
final class RefillModuleTest {
    @Test
    void thresholdIsStrictAndDefaultsToEight() {
        RefillModule module = new RefillModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);

        assertEquals("SMART", module.mode());
        assertFalse(module.shouldRefill(8, game));
        assertTrue(module.shouldRefill(7, game));
    }

    @Test
    void delayBlocksUntilEnoughTicksPass() {
        RefillModule module = new RefillModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);

        assertTrue(module.shouldRefill(0, game));
        assertFalse(module.shouldRefill(0, game));
        game.tick();
        assertFalse(module.shouldRefill(0, game));
        game.tick();
        assertTrue(module.shouldRefill(0, game));
    }

    @Test
    void zeroDelayAllowsAnotherRefillOnTheSameTick() {
        RefillModule module = new RefillModule();
        FakeGame game = new FakeGame();
        module.setting("delay").setNumber(0.0);
        module.setEnabled(true);

        assertTrue(module.shouldRefill(0, game));
        assertTrue(module.shouldRefill(0, game));
    }

    @Test
    void nextSlotFindsOccupiedSlotAndWrapsAround() {
        RefillModule module = new RefillModule();
        FakeGame game = new FakeGame();

        assertEquals(1, module.nextSlot(new int[] {0, 4, 0, 2}, 0, game));
        game.tick();
        assertEquals(0, module.nextSlot(new int[] {5, 0, 0, 0}, 2, game));
        assertEquals(3, module.nextSlot(new int[] {0, 0, 0, 1}, -1, game));
        assertEquals(1, module.nextSlot(new int[] {0, 1, 0, 0}, 5, game));
    }

    @Test
    void disabledOrOutsideWorldDoesNotRefill() {
        RefillModule module = new RefillModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldRefill(0, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldRefill(0, game));
    }

    @Test
    void returnsMinusOneWhenNoSlotHasItems() {
        RefillModule module = new RefillModule();
        FakeGame game = new FakeGame();

        assertEquals(-1, module.nextSlot(new int[] {0, 0, -1}, 1, game));
        assertEquals(-1, module.nextSlot(new int[0], 0, game));
        assertEquals(-1, module.nextSlot(null, 0, game));
    }

    @Test
    void worldLeaveAndDisableResetCooldown() {
        RefillModule module = new RefillModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);

        assertTrue(module.shouldRefill(0, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldRefill(0, game));

        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldRefill(0, game));
    }
}
