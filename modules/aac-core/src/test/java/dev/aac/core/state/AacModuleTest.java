package dev.aac.core.state;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AacModuleTest {

    @Test
    void exposesIdentitySettingsAndMutableDisplayOptions() {
        TestModule module = new TestModule("demo");
        assertEquals(Category.HUD, module.category());
        assertEquals("demo", module.id());
        assertEquals("module.demo.name", module.nameKey());
        assertEquals("module.demo.desc", module.descKey());
        assertEquals(2, module.settings().size());
        assertEquals(module.enabledSetting, module.setting("enabled"));
        assertEquals(module.valueSetting, module.settingsById().get("value"));
        assertEquals(null, module.setting(null));
        assertEquals(null, module.setting("missing"));

        assertThrows(UnsupportedOperationException.class,
                () -> module.settings().add(Setting.bool("extra", false)));
        assertThrows(UnsupportedOperationException.class,
                () -> module.settingsById().put("extra", Setting.bool("extra", false)));

        module.setKeybind(-9);
        assertEquals(-1, module.keybind());
        module.setKeybind(65);
        assertEquals(65, module.keybind());
        module.setShowInHud(false);
        assertFalse(module.showInHud());
    }

    @Test
    void enableTransitionsFireHooksOnceAndResetSettings() {
        TestModule module = new TestModule("demo");
        module.enabledSetting.setBool(true);
        module.valueSetting.setNumber(9.0);
        module.setEnabled(true);
        module.setEnabled(true);
        assertTrue(module.isEnabled());
        assertEquals(1, module.enableCalls);
        assertEquals(0, module.disableCalls);

        module.toggle();
        module.toggle();
        assertTrue(module.isEnabled());
        assertEquals(2, module.enableCalls);
        assertEquals(1, module.disableCalls);

        module.resetSettings();
        assertFalse(module.enabledSetting.asBool());
        assertEquals(1.0, module.valueSetting.asNumber());
    }

    @Test
    void duplicateAndNullSettingsAreRejectedAndIdentityUsesId() {
        TestModule module = new TestModule("same");
        assertThrows(IllegalArgumentException.class, module::addNullSetting);
        assertThrows(IllegalArgumentException.class, module::addDuplicateSetting);

        TestModule sameId = new TestModule("same");
        TestModule other = new TestModule("other");
        assertEquals(module, sameId);
        assertEquals(module.hashCode(), sameId.hashCode());
        assertNotEquals(module, other);
        assertNotEquals(module, "same");
        assertNotEquals(module, null);
        assertEquals("TestModule{same off}", module.toString());
    }

    private static final class TestModule extends AacModule {
        private final Setting enabledSetting = add(Setting.bool("enabled", false));
        private final Setting valueSetting = add(Setting.number("value", 1.0, 0.0, 10.0, 1.0));
        private final String moduleId;
        private int enableCalls;
        private int disableCalls;

        private TestModule(String moduleId) {
            this.moduleId = moduleId;
        }

        @Override
        public Category category() {
            return Category.HUD;
        }

        @Override
        public String id() {
            return moduleId;
        }

        private void addNullSetting() {
            add((Setting) null);
        }

        private void addDuplicateSetting() {
            add(Setting.bool("enabled", true));
        }

        @Override
        protected void onEnable() {
            enableCalls++;
        }

        @Override
        protected void onDisable() {
            disableCalls++;
        }
    }
}
