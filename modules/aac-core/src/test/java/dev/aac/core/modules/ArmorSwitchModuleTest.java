package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArmorSwitchModuleTest {
    @Test
    void exposesInventoryIdentityAndExpectedSettings() {
        ArmorSwitchModule module = new ArmorSwitchModule();

        assertEquals("armor_switch", module.id());
        assertEquals(Category.INVENTORY, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(Setting.Kind.MODE, module.setting("mode").kind());
        assertEquals(2, module.setting("delay").asInt());
        assertEquals(0.0, module.setting("delay").min());
        assertEquals(20.0, module.setting("delay").max());
        assertEquals(1.0, module.setting("delay").step());
        assertEquals(50.0, module.setting("durability_threshold").asNumber());
        assertEquals(0.0, module.setting("durability_threshold").min());
        assertEquals(100.0, module.setting("durability_threshold").max());
        assertEquals(5.0, module.setting("durability_threshold").step());
        assertEquals(100.0, module.setting("chance").asNumber());
    }

    @Test
    void rejectsInvalidSwitchRequests() {
        ArmorSwitchModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldSwitch(40, 60, false, game));
        assertFalse(module.shouldSwitch(60, 60, true, game));
        assertFalse(module.shouldSwitch(60, 50, true, game));

        game.inWorld = false;
        assertFalse(module.shouldSwitch(40, 60, true, game));
        game.inWorld = true;
        module.setEnabled(false);
        assertFalse(module.shouldSwitch(40, 60, true, game));
    }

    @Test
    void acceptsAnyCandidateWithHigherDurability() {
        ArmorSwitchModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertTrue(module.shouldSwitch(10, 11, true, game));
        game.tick();
        game.tick();
        assertTrue(module.shouldSwitch(60, 61, true, game));
    }

    @Test
    void appliesTickCooldown() {
        ArmorSwitchModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertTrue(module.shouldSwitch(20, 30, true, game));
        assertFalse(module.shouldSwitch(20, 30, true, game));
        game.tick();
        assertFalse(module.shouldSwitch(20, 30, true, game));
        game.tick();
        assertTrue(module.shouldSwitch(20, 30, true, game));
    }

    @Test
    void appliesConfiguredChanceWithDeterministicRng() {
        ArmorSwitchModule module = enabledModule();
        FakeGame game = new FakeGame();
        Rng actual = new Rng(42L);
        Rng expected = new Rng(42L);
        module.setRngForTests(actual);
        module.setting("delay").setNumber(0.0);
        module.setting("chance").setNumber(35.0);

        for (int i = 0; i < 8; i++) {
            assertEquals(expected.chance(0.35),
                    module.shouldSwitch(20, 30, true, game));
        }
    }

    @Test
    void chanceBoundariesAndLifecycleResetAreHonored() {
        ArmorSwitchModule module = enabledModule();
        FakeGame game = new FakeGame();
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldSwitch(20, 30, true, game));

        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldSwitch(20, 30, true, game));
        assertFalse(module.shouldSwitch(20, 30, true, game));

        module.onWorldLeave(game);
        assertTrue(module.shouldSwitch(20, 30, true, game));
        assertFalse(module.shouldSwitch(20, 30, true, game));

        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldSwitch(20, 30, true, game));
    }

    private static ArmorSwitchModule enabledModule() {
        ArmorSwitchModule module = new ArmorSwitchModule();
        module.setEnabled(true);
        return module;
    }
}
