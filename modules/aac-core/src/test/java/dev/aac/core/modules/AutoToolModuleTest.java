package dev.aac.core.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoToolModuleTest {
    @Test
    void selectsHighestDurabilityEligibleTool() {
        AutoToolModule module = new AutoToolModule();
        int[] tiers = new int[] {0, 2, 3, 3, 4};
        int[] durability = new int[] {100, 900, 0, 500, -1};
        assertEquals(1, module.bestSlot(tiers, durability, 1, 5));
        module.setEnabled(true);
        assertEquals(3, module.bestSlot(tiers, durability, 1, 3));
        assertEquals(1, module.bestSlot(tiers, durability, 1, 5));
    }

    @Test
    void disabledAndNoCandidateKeepCurrentSlot() {
        AutoToolModule module = new AutoToolModule();
        assertEquals(4, module.bestSlot(new int[] {3}, new int[] {100}, 4, 1));
        module.setEnabled(true);
        assertEquals(4, module.bestSlot(new int[] {3}, new int[] {0}, 4, 1));
    }

    @Test
    void switchingUsesCooldownAndWorldState() {
        AutoToolModule module = new AutoToolModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        assertFalse(module.shouldSwitch(2, 2, game));
        assertTrue(module.shouldSwitch(2, 1, game));
        assertFalse(module.shouldSwitch(3, 1, game));
        game.tick();
        assertTrue(module.shouldSwitch(3, 1, game));
        game.inWorld = false;
        assertFalse(module.shouldSwitch(4, 1, game));
    }
}
