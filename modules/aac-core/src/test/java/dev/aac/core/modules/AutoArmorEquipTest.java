package dev.aac.core.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the health gate, item comparison and swap delay together. */
class AutoArmorEquipTest {
    private final AutoArmorModule module = new AutoArmorModule();
    private final FakeGame game = new FakeGame();

    @Test
    void lowHealthModeRequiresAPlayerStrictlyBelowTenHealth() {
        module.setEnabled(true);
        module.setting("only_while_low").setBool(true);

        assertFalse(canEquipUpgrade(null));
        game.health = 10.0F;
        assertFalse(canEquipUpgrade(game));
        game.health = Math.nextDown(10.0F);
        assertTrue(canEquipUpgrade(game));
    }

    @Test
    void defaultModeAllowsFullHealthAndEnforcesTheTwoTickDelay() {
        module.setEnabled(true);
        assertFalse(canEquipUpgrade(null));
        assertTrue(canEquipUpgrade(game));
        game.tick();
        assertFalse(canEquipUpgrade(game));
        game.tick();
        assertTrue(canEquipUpgrade(game));
    }

    @Test
    void materialTierBreaksATieButCannotOutweighAnUnbreakableItem() {
        module.setEnabled(true);
        assertFalse(module.shouldEquip("Boots", 0, 2, 5, 10, false, 2, 5, 10, false, game));
        assertFalse(module.shouldEquip("Boots", 1, 2, 5, 10, false, 2, 5, 10, true, game));
        assertTrue(module.shouldEquip("Boots", 1, 2, 5, 10, false, 2, 5, 10, false, game));
    }

    private boolean canEquipUpgrade(FakeGame player) {
        return module.shouldEquip("Helmet", 0, 3, 10, 10, false, 2, 10, 10, false, player);
    }
}
