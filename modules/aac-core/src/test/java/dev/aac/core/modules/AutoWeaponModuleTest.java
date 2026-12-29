package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoWeaponModuleTest {
    @Test
    void exposesCombatIdentityAndExpectedSettings() {
        AutoWeaponModule module = new AutoWeaponModule();

        assertEquals("auto_weapon", module.id());
        assertEquals(Category.COMBAT, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(Setting.Kind.MODE, module.setting("mode").kind());
        assertTrue(module.setting("sword").asBool());
        assertTrue(module.setting("axe").asBool());
        assertEquals(1, module.setting("delay").asInt());
        assertEquals(0.0, module.setting("delay").min());
        assertEquals(5.0, module.setting("delay").max());
        assertEquals(1.0, module.setting("delay").step());
    }

    @Test
    void selectsHighestDamageAmongAllowedWeaponKinds() {
        AutoWeaponModule module = enabledModule();
        int[] kinds = new int[] {0, 1, 2, 1, 2};
        double[] damage = new double[] {99.0, 5.0, 8.0, 7.0, 6.0};

        assertEquals(2, module.bestSlot(kinds, damage, 0));
    }

    @Test
    void returnsCurrentSlotWhenTypesAreDisabledOrDamageIsNotPositive() {
        AutoWeaponModule module = enabledModule();
        module.setting("sword").setBool(false);
        module.setting("axe").setBool(false);

        assertEquals(4, module.bestSlot(new int[] {1, 2}, new double[] {9.0, 8.0}, 4));
        module.setting("axe").setBool(true);
        assertEquals(4, module.bestSlot(new int[] {2, 0}, new double[] {0.0, 50.0}, 4));
        assertEquals(4, module.bestSlot(new int[] {2}, new double[] {-1.0}, 4));
    }

    @Test
    void swordAndAxeTogglesFilterIndependently() {
        AutoWeaponModule module = enabledModule();
        module.setting("sword").setBool(false);
        assertEquals(1, module.bestSlot(new int[] {1, 2}, new double[] {10.0, 4.0}, 0));

        module.setting("sword").setBool(true);
        module.setting("axe").setBool(false);
        assertEquals(0, module.bestSlot(new int[] {1, 2}, new double[] {3.0, 10.0}, 0));
    }

    @Test
    void appliesDelayAndResetsCooldownWhenWorldIsLeft() {
        AutoWeaponModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertTrue(module.shouldSwitch(2, 0, game));
        assertFalse(module.shouldSwitch(3, 0, game));
        game.tick();
        assertTrue(module.shouldSwitch(3, 0, game));
        assertFalse(module.shouldSwitch(0, 0, game));

        module.onWorldLeave(game);
        assertTrue(module.shouldSwitch(4, 0, game));
        game.inWorld = false;
        assertFalse(module.shouldSwitch(5, 0, game));
    }

    @Test
    void disabledModuleDoesNotSelectOrSwitchAndDisableResetsCooldown() {
        AutoWeaponModule module = enabledModule();
        FakeGame game = new FakeGame();
        assertTrue(module.shouldSwitch(1, 0, game));
        module.setEnabled(false);

        assertEquals(0, module.bestSlot(new int[] {1}, new double[] {5.0}, 0));
        assertFalse(module.shouldSwitch(2, 0, game));
        module.setEnabled(true);
        assertTrue(module.shouldSwitch(2, 0, game));
    }

    private static AutoWeaponModule enabledModule() {
        AutoWeaponModule module = new AutoWeaponModule();
        module.setEnabled(true);
        return module;
    }
}
