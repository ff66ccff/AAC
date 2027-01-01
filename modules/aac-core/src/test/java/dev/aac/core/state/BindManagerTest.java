package dev.aac.core.state;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BindManagerTest {
    @Test
    void togglesAllMatchingModulesInRegistrationOrder() {
        ModuleManager modules = new ModuleManager();
        DummyModule first = register(modules, "first", 42);
        DummyModule second = register(modules, "second", 42);
        BindManager binds = new BindManager(modules);

        assertEquals(Arrays.asList("first", "second"), binds.onKey(42));
        assertTrue(first.isEnabled());
        assertTrue(second.isEnabled());
    }

    @Test
    void ignoresModulesWithoutAKeybind() {
        ModuleManager modules = new ModuleManager();
        DummyModule unbound = register(modules, "unbound", -1);
        BindManager binds = new BindManager(modules);

        assertTrue(binds.onKey(42).isEmpty());
        assertFalse(unbound.isEnabled());
    }

    @Test
    void keyDownIsDebouncedUntilKeyUp() {
        ModuleManager modules = new ModuleManager();
        DummyModule module = register(modules, "toggle", 42);
        BindManager binds = new BindManager(modules);

        assertEquals(Arrays.asList("toggle"), binds.onKeyDown(42));
        assertTrue(binds.isDown(42));
        assertTrue(binds.onKeyDown(42).isEmpty());
        assertTrue(module.isEnabled());
        binds.onKeyUp(42);
        assertFalse(binds.isDown(42));
        assertEquals(Arrays.asList("toggle"), binds.onKeyDown(42));
        assertFalse(module.isEnabled());
    }

    @Test
    void releaseAllClearsEveryTrackedKey() {
        BindManager binds = new BindManager(new ModuleManager());
        binds.onKeyDown(10);
        binds.onKeyDown(20);

        binds.releaseAll();

        assertFalse(binds.isDown(10));
        assertFalse(binds.isDown(20));
    }

    @Test
    void bindingsAreSortedAndKeepRegistrationOrder() {
        ModuleManager modules = new ModuleManager();
        register(modules, "late-key", 90);
        register(modules, "second-at-key", 12);
        register(modules, "unbound", -1);
        register(modules, "first-at-key", 12);
        BindManager binds = new BindManager(modules);

        Map<Integer, List<String>> result = binds.bindings();

        assertEquals(Arrays.asList(Integer.valueOf(12), Integer.valueOf(90)),
                new ArrayList<Integer>(result.keySet()));
        assertEquals(Arrays.asList("second-at-key", "first-at-key"), result.get(Integer.valueOf(12)));
        assertEquals(Arrays.asList("late-key"), result.get(Integer.valueOf(90)));
        assertThrows(UnsupportedOperationException.class,
                () -> result.put(Integer.valueOf(1), new ArrayList<String>()));
        assertThrows(UnsupportedOperationException.class,
                () -> result.get(Integer.valueOf(12)).add("extra"));
    }

    @Test
    void sharedKeyConflictDisappearsAfterRebinding() {
        ModuleManager modules = new ModuleManager();
        DummyModule second = register(modules, "second", 42);
        register(modules, "first", 42);
        BindManager binds = new BindManager(modules);

        List<KeybindConflictModel.Conflict> conflicts = binds.conflicts();
        assertEquals(1, conflicts.size());
        assertEquals(42, conflicts.get(0).keyCode);
        assertEquals(Arrays.asList("first", "second"), conflicts.get(0).moduleIds);
        assertTrue(binds.wouldConflict("first", 42));

        second.setKeybind(7);

        assertTrue(binds.conflicts().isEmpty());
        assertFalse(binds.wouldConflict("first", 42));
    }

    @Test
    void checksProposedKeyWithoutChangingBindings() {
        ModuleManager modules = new ModuleManager();
        register(modules, "first", 42);
        DummyModule second = register(modules, "second", 7);
        BindManager binds = new BindManager(modules);

        assertTrue(binds.wouldConflict("second", 42));
        assertFalse(binds.wouldConflict("second", 7));
        assertEquals(7, second.keybind());
        assertTrue(binds.conflicts().isEmpty());
    }

    @Test
    void panicRequiresAnArmedNonReservedKeyAndDebouncesBothModes() {
        ModuleManager modules = new ModuleManager();
        dev.aac.core.modules.PanicModule panic = new dev.aac.core.modules.PanicModule();
        modules.register(panic);
        BindManager binds = new BindManager(modules);
        panic.setKeybind(41);
        panic.setting("emergency_keys").setKey(1);
        panic.setEnabled(true);
        assertFalse(binds.panicPressed(panic, 41, k -> true, null));
        panic.setting("emergency_keys").setKey(35);
        for (String mode : Arrays.asList("TOGGLE", "HOLD")) {
            panic.setting("mode").setMode(mode);
            assertTrue(binds.panicPressed(panic, 41, k -> k == 35, null));
            assertFalse(binds.panicPressed(panic, 41, k -> k == 35, null));
            assertFalse(binds.panicPressed(panic, 41, k -> false, null));
        }
        panic.setEnabled(false);
        assertFalse(binds.panicPressed(panic, 41, k -> true, null));
    }

    @Test
    void constructorRejectsNullModuleManager() {
        assertThrows(IllegalArgumentException.class, () -> new BindManager(null));
    }

    @Test
    void togglesBothDisabledAndEnabledModules() {
        ModuleManager modules = new ModuleManager();
        DummyModule disabled = register(modules, "disabled", 7);
        DummyModule enabled = register(modules, "enabled", 7);
        enabled.setEnabled(true);
        BindManager binds = new BindManager(modules);

        binds.onKey(7);

        assertTrue(disabled.isEnabled());
        assertFalse(enabled.isEnabled());
    }

    private static DummyModule register(ModuleManager modules, String id, int keyCode) {
        DummyModule module = new DummyModule(id);
        module.setKeybind(keyCode);
        modules.register(module);
        return module;
    }

    private static final class DummyModule extends AacModule {
        private final String moduleId;

        private DummyModule(String id) {
            this.moduleId = id;
        }

        @Override
        public Category category() {
            return Category.COMBAT;
        }

        @Override
        public String id() {
            return moduleId;
        }

        @Override
        public void onTick(dev.aac.core.game.GameApi game) {
        }
    }
}
