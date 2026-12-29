package dev.aac.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.api.Environment;
import dev.aac.api.McVersion;
import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tests the pure registry and command-facing behavior of the process state. */
class RootStateTest {
    @Test
    void moduleCatalogIgnoresNullsAndDuplicateIdsAndReturnsCopies() {
        RootState.ModuleCatalog catalog = new RootState.ModuleCatalog();
        TestModule first = new TestModule("first");

        catalog.add(null);
        catalog.add(first);
        catalog.add(new TestModule("first"));

        List<AacModule> all = catalog.all();
        assertEquals(1, all.size());
        assertSame(first, all.get(0));
        all.clear();
        assertEquals(1, catalog.all().size());
    }

    @Test
    void chatHandlerRejectsNonCommandsAndRepliesToHelpCommands() {
        RootState state = RootState.get();
        GameApi previous = state.game();
        CapturingGame game = new CapturingGame();
        state.setGameApi(game);
        try {
            assertFalse(state.handleChatMessage(null));
            assertFalse(state.handleChatMessage("help"));
            assertFalse(state.handleChatMessage("."));
            assertTrue(state.handleChatMessage("  .help  "));
            assertEquals("Commands: help, toggle, modules, profile, lang", game.lastChat);
        } finally {
            state.setGameApi(previous);
        }
    }

    @Test
    void settersIgnoreNullValuesAndAcceptValidRuntimeMetadata() {
        RootState state = RootState.get();
        Environment oldEnvironment = state.environment();
        McVersion oldVersion = state.version();
        try {
            state.setEnvironment(null);
            state.setVersion(null);
            assertSame(oldEnvironment, state.environment());
            assertEquals(oldVersion, state.version());

            state.setEnvironment(Environment.FABRIC);
            state.setVersion(new McVersion(1, 20, 4));
            assertSame(Environment.FABRIC, state.environment());
            assertEquals(new McVersion(1, 20, 4), state.version());
        } finally {
            state.setEnvironment(oldEnvironment);
            state.setVersion(oldVersion);
        }
    }

    @Test
    void disableAllModulesTurnsOffEnabledModulesAndKeepsTheirConfiguration() {
        RootState state = RootState.get();
        TestModule enabled = new TestModule("panic_test_enabled");
        TestModule alreadyDisabled = new TestModule("panic_test_disabled");
        enabled.addFlag();
        enabled.setting("flag").setBool(true);
        enabled.setKeybind(37);
        enabled.setEnabled(true);

        Map<AacModule, Boolean> previouslyEnabled = new LinkedHashMap<AacModule, Boolean>();
        for (AacModule module : state.modules().all()) {
            previouslyEnabled.put(module, Boolean.valueOf(module.isEnabled()));
        }
        state.register(enabled);
        state.register(alreadyDisabled);
        try {
            int expectedDisabled = state.modules().enabled().size();
            assertTrue(enabled.isEnabled());
            assertFalse(alreadyDisabled.isEnabled());

            assertEquals(expectedDisabled, state.disableAllModules());

            assertTrue(state.modules().enabled().isEmpty());
            assertEquals(37, enabled.keybind());
            assertTrue(enabled.setting("flag").asBool());
            assertFalse(alreadyDisabled.isEnabled());
        } finally {
            state.modules().unregister(enabled.id());
            state.modules().unregister(alreadyDisabled.id());
            for (Map.Entry<AacModule, Boolean> entry : previouslyEnabled.entrySet()) {
                entry.getKey().setEnabled(entry.getValue().booleanValue());
            }
        }
    }

    private static final class TestModule extends AacModule {
        private final String moduleId;

        TestModule(String moduleId) {
            this.moduleId = moduleId;
        }

        void addFlag() { add(Setting.bool("flag", false)); }

        @Override public Category category() { return Category.HUD; }
        @Override public String id() { return moduleId; }
    }

    private static final class CapturingGame implements GameApi {
        private String lastChat;

        @Override public boolean inGame() { return true; }
        @Override public boolean inWorld() { return true; }
        @Override public double playerX() { return 0.0D; }
        @Override public double playerY() { return 0.0D; }
        @Override public double playerZ() { return 0.0D; }
        @Override public float yaw() { return 0.0F; }
        @Override public float pitch() { return 0.0F; }
        @Override public void setYaw(float value) { }
        @Override public void setPitch(float value) { }
        @Override public float playerHealth() { return 20.0F; }
        @Override public int playerHurtTime() { return 0; }
        @Override public boolean isSprinting() { return false; }
        @Override public void setSprinting(boolean value) { }
        @Override public boolean attackKeyDown() { return false; }
        @Override public boolean useKeyDown() { return false; }
        @Override public boolean forwardKeyDown() { return false; }
        @Override public boolean jumpKeyDown() { return false; }
        @Override public void leftClick() { }
        @Override public void rightClick() { }
        @Override public int fps() { return 60; }
        @Override public long tickCount() { return 0L; }
        @Override public void chat(String text) { lastChat = text; }
        @Override public void notify(String text) { }
    }
}
