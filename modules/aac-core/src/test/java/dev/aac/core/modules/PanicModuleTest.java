package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests panic key decision rules and settings. */
final class PanicModuleTest {
    @Test
    void defaultsToToggleAndTriggersOnlyOnPressEdge() {
        PanicModule module = new PanicModule();
        FakeGame game = new FakeGame();

        assertEquals("panic", module.id());
        assertEquals(Category.WORLD, module.category());
        assertEquals("TOGGLE", module.setting("mode").asModeName());
        assertTrue(module.setting("fade").asBool());
        assertTrue(module.shouldDisableAll(true, false, false, game));
        assertTrue(module.shouldDisableAll(true, false, true, game));
        assertFalse(module.shouldDisableAll(true, true, false, game));
        assertFalse(module.shouldDisableAll(false, false, false, game));
    }

    @Test
    void holdTriggersOnlyWhilePressedAndPanicIsNotActive() {
        PanicModule module = new PanicModule();
        FakeGame game = new FakeGame();
        Setting mode = module.setting("mode");
        assertNotNull(mode);
        mode.setMode("HOLD");

        assertTrue(module.shouldDisableAll(true, true, false, game));
        assertFalse(module.shouldDisableAll(true, false, true, game));
        assertFalse(module.shouldDisableAll(false, false, false, game));
    }

    @Test
    void lifecycleHooksClearTriggerState() {
        PanicModule module = new PanicModule();
        FakeGame game = new FakeGame();
        module.shouldDisableAll(true, false, false, game);

        module.onWorldLeave(game);
        assertFalse(module.wasTriggered());
        module.shouldDisableAll(true, false, false, game);
        assertTrue(module.wasTriggered());
        module.setEnabled(true);
        module.setEnabled(false);

        assertFalse(module.wasTriggered());
        assertFalse(module.shouldDisableAll(false, false, false, game));
    }
}
