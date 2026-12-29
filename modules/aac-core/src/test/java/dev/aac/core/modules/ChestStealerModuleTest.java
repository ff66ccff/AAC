package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

class ChestStealerModuleTest {
    @Test
    void scansFromStartSlotAndWrapsAround() {
        FakeGame game = new FakeGame();
        ChestStealerModule module = enabled();
        assertEquals(1, module.nextSlot(new int[] {0, 4, 0}, 2, game));
    }

    @Test
    void onlyValuableFiltersValuesBelowTen() {
        FakeGame game = new FakeGame();
        ChestStealerModule module = enabled();
        module.setting("only_valuable").setBool(true);
        assertEquals(2, module.nextSlot(new int[] {9, 0, 10, 20}, 0, game));
    }

    @Test
    void delayPreventsTakingAnotherSlotUntilEnoughTicksPass() {
        FakeGame game = new FakeGame();
        ChestStealerModule module = enabled();
        int[] values = new int[] {1, 2};
        assertEquals(0, module.nextSlot(values, 0, game));
        game.tick();
        assertEquals(-1, module.nextSlot(values, 1, game));
        game.tick();
        assertEquals(1, module.nextSlot(values, 1, game));
    }

    @Test
    void findingNoEligibleSlotDoesNotStartCooldown() {
        FakeGame game = new FakeGame();
        ChestStealerModule module = enabled();
        assertEquals(-1, module.nextSlot(new int[] {0, -1}, 0, game));
        assertEquals(0, module.nextSlot(new int[] {1}, 0, game));
    }

    @Test
    void zeroChanceNeverTakesASlot() {
        FakeGame game = new FakeGame();
        ChestStealerModule module = enabled();
        module.setting("chance").setNumber(0.0);
        assertEquals(-1, module.nextSlot(new int[] {1}, 0, game));
    }

    @Test
    void disabledModuleDoesNotSelectASlot() {
        ChestStealerModule module = new ChestStealerModule();
        assertEquals(-1, module.nextSlot(new int[] {1}, 0, new FakeGame()));
    }

    @Test
    void worldLeaveAndDisableResetCooldown() {
        FakeGame game = new FakeGame();
        ChestStealerModule module = enabled();
        int[] values = new int[] {1};
        assertEquals(0, module.nextSlot(values, 0, game));
        assertEquals(-1, module.nextSlot(values, 0, game));

        module.onWorldLeave(game);
        assertEquals(0, module.nextSlot(values, 0, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertEquals(0, module.nextSlot(values, 0, game));
    }

    private ChestStealerModule enabled() {
        ChestStealerModule module = new ChestStealerModule();
        module.setRngForTests(new Rng(1L));
        module.setEnabled(true);
        return module;
    }
}
