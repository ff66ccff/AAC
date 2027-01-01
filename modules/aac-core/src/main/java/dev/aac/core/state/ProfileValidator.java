package dev.aac.core.state;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Validates and filters generic profile state maps. */
public final class ProfileValidator {
    private ProfileValidator() {
    }

    /** One validation problem at a state path. */
    public static final class Issue {
        public final String path;
        public final String message;

        public Issue(String path, String message) {
            this.path = path;
            this.message = message;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Issue)) {
                return false;
            }
            Issue issue = (Issue) other;
            return equal(path, issue.path) && equal(message, issue.message);
        }

        @Override
        public int hashCode() {
            int result = path == null ? 0 : path.hashCode();
            return 31 * result + (message == null ? 0 : message.hashCode());
        }

        @Override
        public String toString() {
            return "Issue{" + path + ": " + message + "}";
        }
    }

    /** File-level checks are independent of which modules the current client has registered. */
    static void checkStructure(Map<String, Object> state) {
        for (String section : new String[] {"enabled", "keybinds", "settings"}) {
            if (!state.containsKey(section)) continue;
            Object entries = state.get(section);
            if (!(entries instanceof Map)) throw new IllegalArgumentException("Invalid " + section);
            for (Object value : ((Map<?, ?>) entries).values()) {
                if ("enabled".equals(section) && value instanceof Boolean) continue;
                if ("keybinds".equals(section) && isInteger(value) && ((Number) value).intValue() >= -1) continue;
                if ("settings".equals(section) && value instanceof Map) {
                    for (Object setting : ((Map<?, ?>) value).values()) {
                        if (setting instanceof String || setting instanceof Boolean) continue;
                        if (setting instanceof Number && Double.isFinite(((Number) setting).doubleValue())) continue;
                        throw new IllegalArgumentException("Invalid setting value");
                    }
                    continue;
                }
                throw new IllegalArgumentException("Invalid entry in " + section);
            }
        }
    }

    /** Returns every structural and value problem without throwing for invalid state data. */
    public static List<Issue> validate(Map<String, Object> state, ModuleManager modules) {
        List<Issue> issues = new ArrayList<Issue>();
        if (state == null) {
            return issues;
        }
        validateSection(state, "enabled", modules, issues);
        validateSection(state, "keybinds", modules, issues);
        validateSection(state, "settings", modules, issues);
        return issues;
    }

    private static void validateSection(Map<String, Object> state, String section,
                                        ModuleManager modules, List<Issue> issues) {
        if (!state.containsKey(section)) {
            return;
        }
        Object value = state.get(section);
        if (!(value instanceof Map)) {
            issues.add(new Issue(section, "expected object"));
            return;
        }
        Map<?, ?> entries = (Map<?, ?>) value;
        for (Map.Entry<?, ?> entry : entries.entrySet()) {
            String id = String.valueOf(entry.getKey());
            String path = section + "." + id;
            Object item = entry.getValue();
            if ("enabled".equals(section)) {
                if (modules == null || modules.get(id) == null) {
                    issues.add(new Issue(path, "unknown module"));
                } else if (!(item instanceof Boolean)) {
                    issues.add(new Issue(path, "expected boolean"));
                }
            } else if ("keybinds".equals(section)) {
                if (modules == null || modules.get(id) == null) {
                    issues.add(new Issue(path, "unknown module"));
                } else if (!isInteger(item)) {
                    issues.add(new Issue(path, "expected integer"));
                } else if (((Number) item).doubleValue() < -1.0D) {
                    issues.add(new Issue(path, "must be >= -1"));
                }
            } else {
                validateSettings(id, item, modules, path, issues);
            }
        }
    }

    private static void validateSettings(String moduleId, Object value, ModuleManager modules,
                                         String path, List<Issue> issues) {
        AacModule module = modules == null ? null : modules.get(moduleId);
        if (module == null) {
            issues.add(new Issue(path, "unknown module"));
            return;
        }
        if (!(value instanceof Map)) {
            issues.add(new Issue(path, "expected object"));
            return;
        }
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            String settingId = String.valueOf(entry.getKey());
            String settingPath = path + "." + settingId;
            Setting setting = module.setting(settingId);
            if (setting == null) {
                issues.add(new Issue(settingPath, "unknown setting"));
            } else if (!matches(setting, entry.getValue())) {
                issues.add(new Issue(settingPath, "expected " + setting.kind().name()));
            }
        }
    }

    /** Returns a new state map containing only recognized values with valid types. */
    public static Map<String, Object> sanitize(Map<String, Object> state, ModuleManager modules) {
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        if (state == null) {
            return result;
        }
        copySimpleSection(state, result, "enabled", modules, false);
        copySimpleSection(state, result, "keybinds", modules, true);
        Object rawSettings = state.get("settings");
        if (rawSettings instanceof Map) {
            Map<String, Object> cleanedModules = new LinkedHashMap<String, Object>();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) rawSettings).entrySet()) {
                String moduleId = String.valueOf(entry.getKey());
                AacModule module = modules == null ? null : modules.get(moduleId);
                if (module == null || !(entry.getValue() instanceof Map)) {
                    continue;
                }
                Map<String, Object> cleanedSettings = new LinkedHashMap<String, Object>();
                for (Map.Entry<?, ?> settingEntry : ((Map<?, ?>) entry.getValue()).entrySet()) {
                    String settingId = String.valueOf(settingEntry.getKey());
                    Setting setting = module.setting(settingId);
                    if (setting != null && matches(setting, settingEntry.getValue())) {
                        cleanedSettings.put(settingId, settingEntry.getValue());
                    }
                }
                if (!cleanedSettings.isEmpty()) {
                    cleanedModules.put(moduleId, cleanedSettings);
                }
            }
            result.put("settings", cleanedModules);
        }
        return result;
    }

    private static void copySimpleSection(Map<String, Object> state, Map<String, Object> out,
                                          String section, ModuleManager modules, boolean keybinds) {
        Object raw = state.get(section);
        if (!(raw instanceof Map)) {
            return;
        }
        Map<String, Object> cleaned = new LinkedHashMap<String, Object>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) raw).entrySet()) {
            String id = String.valueOf(entry.getKey());
            Object value = entry.getValue();
            if (modules == null || modules.get(id) == null) {
                continue;
            }
            if (!keybinds && value instanceof Boolean) {
                cleaned.put(id, value);
            } else if (keybinds && isInteger(value)
                    && ((Number) value).doubleValue() >= -1.0D) {
                cleaned.put(id, value);
            }
        }
        out.put(section, cleaned);
    }

    /** Returns whether the state has no validation issues. */
    public static boolean isValid(Map<String, Object> state, ModuleManager modules) {
        return validate(state, modules).isEmpty();
    }

    private static boolean matches(Setting setting, Object value) {
        switch (setting.kind()) {
            case BOOL:
                return value instanceof Boolean;
            case NUMBER:
                return value instanceof Number;
            case MODE:
                if (!(value instanceof String)) {
                    return false;
                }
                for (String mode : setting.modes()) {
                    if (mode.equals(value)) {
                        return true;
                    }
                }
                return false;
            case KEY:
            case COLOR:
                return isInteger(value);
            case TEXT:
                return value instanceof String;
            default:
                return false;
        }
    }

    static boolean isInteger(Object value) {
        if (!(value instanceof Number)) {
            return false;
        }
        double number = ((Number) value).doubleValue();
        return !Double.isNaN(number) && !Double.isInfinite(number)
                && number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE
                && number == Math.rint(number);
    }

    private static boolean equal(Object first, Object second) {
        return first == null ? second == null : first.equals(second);
    }
}
