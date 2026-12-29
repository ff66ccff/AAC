package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoItemModuleTest {
    @Test
    void exposesExpectedIdentityAndSettings() {
        AutoItemModule module = new AutoItemModule();

        assertEquals("auto_item", module.id());
        assertEquals(Category.INVENTORY, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(2.0, module.setting("delay").asNumber());
        assertEquals(12.0, module.setting("health").asNumber());
        assertEquals("golden_apple", module.setting("item").asText());
        assertEquals(100.0, module.setting("chance").asNumber());
        assertEquals(0.0, module.setting("delay").min());
        assertEquals(20.0, module.setting("delay").max());
        assertEquals(1.0, module.setting("delay").step());
        assertEquals(0.5, module.setting("health").step());
        assertEquals(5.0, module.setting("chance").step());
        assertEquals(Setting.Kind.MODE, module.setting("mode").kind());
    }

    @Test
    void requiresEnabledModuleWorldHotbarItemAndLowEnoughHealth() {
        AutoItemModule module = enabledModule();
        FakeGame game = new FakeGame();

        module.setEnabled(false);
        assertFalse(module.shouldUse(null, 5.0, true, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldUse(null, 5.0, true, game));
        game.inWorld = true;
        assertFalse(module.shouldUse(null, 5.0, false, game));
        assertFalse(module.shouldUse(null, 12.5, true, game));
        assertTrue(module.shouldUse(null, 12.0, true, game));
    }

    @Test
    void rejectsConfiguredItemAlreadyHeldIgnoringCase() {
        AutoItemModule module = enabledModule();

        assertFalse(module.shouldUse("Enchanted_Golden_Apple", 4.0, true, new FakeGame()));
        assertTrue(module.shouldUse("diamond_sword", 4.0, true, new FakeGame()));
    }

    @Test
    void appliesCooldownAfterSuccessAndAllowsUseAtBoundary() {
        AutoItemModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertTrue(module.shouldUse(null, 5.0, true, game));
        game.ticks = 1L;
        assertFalse(module.shouldUse(null, 5.0, true, game));
        game.ticks = 2L;
        assertTrue(module.shouldUse(null, 5.0, true, game));
    }

    @Test
    void failedChanceDoesNotStartCooldown() {
        AutoItemModule module = enabledModule();
        module.setting("chance").setNumber(0.0);
        FakeGame game = new FakeGame();
        module.setRngForTests(new Rng(7L));

        assertFalse(module.shouldUse(null, 5.0, true, game));
        game.ticks = 1L;
        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldUse(null, 5.0, true, game));
    }

    @Test
    void disableAndWorldLeaveResetCooldown() {
        AutoItemModule module = enabledModule();
        FakeGame game = new FakeGame();
        assertTrue(module.shouldUse(null, 5.0, true, game));

        game.ticks = 1L;
        module.onWorldLeave(game);
        assertTrue(module.shouldUse(null, 5.0, true, game));

        game.ticks = 2L;
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldUse(null, 5.0, true, game));
    }

    private static AutoItemModule enabledModule() {
        AutoItemModule module = new AutoItemModule();
        module.setRngForTests(new Rng(123L));
        module.setEnabled(true);
        return module;
    }
}
