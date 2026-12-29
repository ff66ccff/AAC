package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks metadata and effective defaults for every built-in module. */
class ModuleSettingsSanityTest {
    @Test
    void moduleIdsAreLowercaseWithUnderscoresAndUnique() {
        Set<String> ids = new HashSet<String>();
        for (AacModule module : Modules.createAll()) {
            String id = module.id();
            String type = module.getClass().getSimpleName();
            assertNotNull(id, type + " has a null id");
            assertTrue(id.matches("[a-z_]+"), type + " has invalid id '" + id + "'");
            assertTrue(ids.add(id), type + " has duplicate module id '" + id + "'");
        }
        assertFalse(ids.isEmpty(), "No built-in modules returned by Modules.createAll()");
    }

    @Test
    void settingIdsAreNonEmptyAndUniqueWithinEachModule() {
        for (AacModule module : Modules.createAll()) {
            Set<String> ids = new HashSet<String>();
            for (Setting setting : module.settings()) {
                String id = setting.id();
                assertNonBlank(id, module.id() + " setting id");
                assertTrue(ids.add(id), module.id() + " has duplicate setting id '" + id + "'");
            }
        }
    }

    @Test
    void numberSettingsHaveValidBoundsStepsAndDefaults() {
        for (AacModule module : Modules.createAll()) {
            for (Setting setting : module.settings()) {
                if (setting.kind() != Setting.Kind.NUMBER) {
                    continue;
                }
                String key = module.id() + "." + setting.id();
                double min = setting.min();
                double max = setting.max();
                double value = setting.asNumber();
                assertTrue(max > min, key + " max " + max + " must exceed min " + min);
                assertTrue(setting.step() > 0, key + " has non-positive step " + setting.step());
                assertTrue(min <= value && value <= max,
                        key + " default " + value + " outside [" + min + ", " + max + "]");
            }
        }
    }

    @Test
    void modeDefaultsSelectAnExistingOption() {
        for (AacModule module : Modules.createAll()) {
            for (Setting setting : module.settings()) {
                if (setting.kind() != Setting.Kind.MODE) {
                    continue;
                }
                int index = setting.asMode();
                int count = setting.modes().length;
                assertTrue(0 <= index && index < count,
                        module.id() + "." + setting.id() + " default index " + index
                                + " outside [0, " + count + ")");
            }
        }
    }

    @Test
    void everyModuleReturnsANonNullSettingsList() {
        for (AacModule module : Modules.createAll()) {
            assertNotNull(module.settings(), module.id() + " returned null settings");
        }
    }

    @Test
    void everyModuleHasACategoryAndTranslationKeys() {
        for (AacModule module : Modules.createAll()) {
            assertNotNull(module.category(), module.id() + " has no category");
            assertNonBlank(module.nameKey(), module.id() + " name key");
            assertNonBlank(module.descKey(), module.id() + " description key");
        }
    }

    private static void assertNonBlank(String value, String label) {
        assertNotNull(value, label + " is null");
        assertFalse(value.trim().isEmpty(), label + " is blank");
    }
}
