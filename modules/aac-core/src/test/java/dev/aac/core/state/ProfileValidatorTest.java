package dev.aac.core.state;

import dev.aac.core.modules.Modules;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileValidatorTest {
    private static ModuleManager manager() {
        ModuleManager manager = new ModuleManager();
        for (AacModule module : Modules.createAll()) {
            manager.register(module);
        }
        return manager;
    }

    @Test
    void acceptsEmptyAndCompleteValidState() {
        ModuleManager manager = manager();
        assertTrue(ProfileValidator.validate(null, manager).isEmpty());
        assertTrue(ProfileValidator.isValid(new LinkedHashMap<String, Object>(), manager));

        Map<String, Object> state = new LinkedHashMap<String, Object>();
        Map<String, Object> enabled = new LinkedHashMap<String, Object>();
        enabled.put("aim_assist", Boolean.TRUE);
        Map<String, Object> keys = new LinkedHashMap<String, Object>();
        keys.put("sprint", Integer.valueOf(-1));
        Map<String, Object> settings = new LinkedHashMap<String, Object>();
        for (AacModule module : manager.all()) {
            Map<String, Object> values = new LinkedHashMap<String, Object>();
            for (Setting setting : module.settings()) {
                values.put(setting.id(), validValue(setting));
            }
            settings.put(module.id(), values);
        }
        state.put("enabled", enabled);
        state.put("keybinds", keys);
        state.put("settings", settings);
        assertTrue(ProfileValidator.validate(state, manager).isEmpty());
    }

    @Test
    void reportsTopLevelAndSectionShapeProblems() {
        ModuleManager manager = manager();
        Map<String, Object> state = new LinkedHashMap<String, Object>();
        state.put("enabled", "bad");
        state.put("keybinds", Integer.valueOf(2));
        state.put("settings", Boolean.TRUE);
        List<ProfileValidator.Issue> issues = ProfileValidator.validate(state, manager);
        assertEquals(3, issues.size());
        assertTrue(issues.contains(new ProfileValidator.Issue("enabled", "expected object")));
        assertTrue(issues.contains(new ProfileValidator.Issue("keybinds", "expected object")));
        assertTrue(issues.contains(new ProfileValidator.Issue("settings", "expected object")));
        assertEquals(new ProfileValidator.Issue("x", "y"),
                new ProfileValidator.Issue("x", "y"));
        assertEquals(new ProfileValidator.Issue("x", "y").hashCode(),
                new ProfileValidator.Issue("x", "y").hashCode());
        assertTrue(new ProfileValidator.Issue("x", "y").toString().contains("x"));
    }

    @Test
    void reportsUnknownIdsAndInvalidEnabledAndKeybindValues() {
        ModuleManager manager = manager();
        Map<String, Object> state = new LinkedHashMap<String, Object>();
        Map<String, Object> enabled = new LinkedHashMap<String, Object>();
        enabled.put("missing", Boolean.TRUE);
        enabled.put("sprint", "yes");
        Map<String, Object> keys = new LinkedHashMap<String, Object>();
        keys.put("missing", Integer.valueOf(3));
        keys.put("sprint", "3");
        keys.put("strafe", Double.valueOf(1.5D));
        keys.put("w_tap", Integer.valueOf(-2));
        state.put("enabled", enabled);
        state.put("keybinds", keys);
        List<ProfileValidator.Issue> issues = ProfileValidator.validate(state, manager);
        assertEquals(6, issues.size());
        assertTrue(issues.contains(new ProfileValidator.Issue("enabled.missing", "unknown module")));
        assertTrue(issues.contains(new ProfileValidator.Issue("enabled.sprint", "expected boolean")));
        assertTrue(issues.contains(new ProfileValidator.Issue("keybinds.missing", "unknown module")));
        assertTrue(issues.contains(new ProfileValidator.Issue("keybinds.sprint", "expected integer")));
        assertTrue(issues.contains(new ProfileValidator.Issue("keybinds.strafe", "expected integer")));
        assertTrue(issues.contains(new ProfileValidator.Issue("keybinds.w_tap", "must be >= -1")));
    }

    @Test
    void validatesEverySettingKindAndModeNamesExactly() {
        ModuleManager manager = manager();
        Map<String, Object> allSettings = new LinkedHashMap<String, Object>();
        for (AacModule module : manager.all()) {
            Map<String, Object> values = new LinkedHashMap<String, Object>();
            values.put("unknown_setting", Boolean.TRUE);
            for (Setting setting : module.settings()) {
                values.put(setting.id(), invalidValue(setting));
            }
            allSettings.put(module.id(), values);
        }
        allSettings.put("unknown_module", new LinkedHashMap<String, Object>());
        Map<String, Object> state = new LinkedHashMap<String, Object>();
        state.put("settings", allSettings);
        List<ProfileValidator.Issue> issues = ProfileValidator.validate(state, manager);
        assertTrue(issues.size() >= 12, "Expected coverage across all setting kinds and modules");
        assertTrue(issues.contains(new ProfileValidator.Issue(
                "settings.unknown_module", "unknown module")));
        for (AacModule module : manager.all()) {
            assertTrue(issues.contains(new ProfileValidator.Issue(
                    "settings." + module.id() + ".unknown_setting", "unknown setting")));
            for (Setting setting : module.settings()) {
                assertTrue(issues.contains(new ProfileValidator.Issue(
                        "settings." + module.id() + "." + setting.id(),
                        "expected " + setting.kind().name())));
            }
        }
    }

    @Test
    void sanitizeFiltersInvalidValuesWithoutChangingInput() {
        ModuleManager manager = manager();
        AacModule module = manager.get("aim_assist");
        Setting mode = firstKind(module, Setting.Kind.MODE);
        Setting number = firstKind(module, Setting.Kind.NUMBER);
        Map<String, Object> badSettings = new LinkedHashMap<String, Object>();
        badSettings.put(mode.id(), "not-a-mode");
        badSettings.put(number.id(), Double.valueOf(number.max() + 100.0D));
        badSettings.put("unknown_setting", Boolean.TRUE);
        badSettings.put("wrong_type", Integer.valueOf(1));
        Map<String, Object> settings = new LinkedHashMap<String, Object>();
        settings.put(module.id(), badSettings);
        settings.put("unknown_module", new LinkedHashMap<String, Object>());

        Map<String, Object> enabled = new LinkedHashMap<String, Object>();
        enabled.put(module.id(), Boolean.TRUE);
        enabled.put("bad_type", "true");
        enabled.put("ghost", Boolean.TRUE);
        Map<String, Object> keys = new LinkedHashMap<String, Object>();
        keys.put("sprint", Integer.valueOf(22));
        keys.put("strafe", Double.valueOf(2.5D));
        Map<String, Object> original = new LinkedHashMap<String, Object>();
        original.put("enabled", enabled);
        original.put("keybinds", keys);
        original.put("settings", settings);

        Map<String, Object> sanitized = ProfileValidator.sanitize(original, manager);
        assertNotSame(original, sanitized);
        assertEquals(Boolean.TRUE, ((Map<?, ?>) sanitized.get("enabled")).get(module.id()));
        assertEquals(Integer.valueOf(22), ((Map<?, ?>) sanitized.get("keybinds")).get("sprint"));
        Map<?, ?> kept = (Map<?, ?>) ((Map<?, ?>) sanitized.get("settings")).get(module.id());
        assertEquals(Double.valueOf(number.max() + 100.0D), kept.get(number.id()));
        assertFalse(kept.containsKey(mode.id()));
        assertFalse(kept.containsKey("unknown_setting"));
        assertFalse(((Map<?, ?>) sanitized.get("settings")).containsKey("unknown_module"));
        assertTrue(((Map<?, ?>) sanitized.get("enabled")).containsKey("bad_type") == false);
        assertEquals("not-a-mode", badSettings.get(mode.id()));
        assertEquals("true", enabled.get("bad_type"));
        assertTrue(ProfileValidator.isValid(sanitized, manager));
        assertEquals(ProfileValidator.validate(original, manager).isEmpty(),
                ProfileValidator.isValid(original, manager));
    }

    private static Setting firstKind(AacModule module, Setting.Kind kind) {
        for (Setting setting : module.settings()) {
            if (setting.kind() == kind) {
                return setting;
            }
        }
        throw new AssertionError("Missing setting kind " + kind + " on " + module.id());
    }

    private static Object validValue(Setting setting) {
        switch (setting.kind()) {
            case BOOL: return Boolean.TRUE;
            case NUMBER: return Double.valueOf(setting.min());
            case MODE: return setting.asModeName();
            case KEY: return Integer.valueOf(-1);
            case COLOR: return Integer.valueOf(0);
            default: return "text";
        }
    }

    private static Object invalidValue(Setting setting) {
        switch (setting.kind()) {
            case BOOL: return "true";
            case NUMBER: return "1";
            case MODE: return setting.asModeName().toUpperCase(java.util.Locale.ROOT) + "_bad";
            case KEY: return Double.valueOf(1.25D);
            case COLOR: return Double.valueOf(1.5D);
            default: return Integer.valueOf(1);
        }
    }
}
