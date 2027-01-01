package dev.aac.core.state;

import dev.aac.api.Environment;
import dev.aac.api.Resources;
import dev.aac.core.i18n.Language;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/** Read-only reasons for built-in controls. An absent audit never enables a setting. */
public enum SettingAvailability {
    AVAILABLE("", ""),
    UNKNOWN("Unknown setting", "\u8bbe\u7f6e\u672a\u7ecf\u786e\u8ba4"),
    NO_READER("Not connected yet", "\u5c1a\u672a\u63a5\u5165\u6e38\u620f"),
    UNSUPPORTED_CLIENT("Unavailable here", "\u6b64\u5ba2\u6237\u7aef\u4e0d\u652f\u6301"),
    NO_OFFHAND("No offhand slot", "\u6ca1\u6709\u53ef\u7528\u7684\u526f\u624b\u69fd"),
    NO_ELYTRA("No elytra in 1.8.9", "1.8.9 \u6ca1\u6709\u9798\u7fc5"),
    LOCAL_ONLY("Local cape only", "\u4ec5\u652f\u6301\u81ea\u5df1\u7684\u62ab\u98ce"),
    NO_SOURCE("No live data source", "\u7f3a\u5c11\u6e38\u620f\u6570\u636e\u6e90"),
    NO_FRAMEBUFFER("Dim only on CB", "CB \u4ec5\u652f\u6301\u6697\u5316");

    private final String english;
    private final String chinese;

    SettingAvailability(String english, String chinese) {
        this.english = english;
        this.chinese = chinese;
    }

    public String label(Language language) {
        return language == Language.ZH_CN ? chinese : english;
    }

    private enum Scope { SHARED, VANILLA, CB, NONE }

    private static final Map<String, Map<String, Scope>> READERS = load();

    private static Map<String, Map<String, Scope>> load() {
        Map<String, Map<String, Scope>> result = new HashMap<>();
        try (InputStream input = Resources.open(SettingAvailability.class, "/assets/aac/setting-readers.properties")) {
            if (input == null) return result;
            Properties properties = new Properties();
            properties.load(input);
            for (String module : properties.stringPropertyNames()) {
                Map<String, Scope> entries = new HashMap<>();
                for (String item : properties.getProperty(module).split(" ")) {
                    if (item.startsWith("-")) entries.put(item.substring(1), Scope.NONE);
                    else if (item.startsWith("v:")) entries.put(item.substring(2), Scope.VANILLA);
                    else if (item.startsWith("c:")) entries.put(item.substring(2), Scope.CB);
                    else entries.put(item, Scope.SHARED);
                }
                result.put(module, entries);
            }
        } catch (IOException | IllegalArgumentException ignored) {
            result.clear();
        }
        return result;
    }

    static SettingAvailability lookup(String module, String id, Environment environment, boolean hasOffhand) {
        Map<String, Scope> entries = READERS.get(module);
        Scope scope = entries == null ? null : entries.get(id);
        if (scope == null) return UNKNOWN;
        if (!hasOffhand && ("auto_totem".equals(module) || "include_offhand".equals(id))) return NO_OFFHAND;
        if ("cape".equals(module)) {
            // Both current bridges call isVisibleFor(false, true).
            if ("show_elytra".equals(id)) return NO_ELYTRA;
            if ("show_others".equals(id)) return LOCAL_ONLY;
        }
        if (scope == Scope.NONE) return NO_READER;
        // There is no caller of NameProtectModule.setRealName or DuelInfoModule.begin yet.
        if ("name_protect".equals(module) || ("duel_info".equals(module) && id.startsWith("show_"))) {
            return NO_SOURCE;
        }
        if (environment == Environment.CHEATBREAKER && "inventory_blur".equals(module)
                && ("radius".equals(id) || "max_levels".equals(id))) return NO_FRAMEBUFFER;
        if (scope == Scope.SHARED) return AVAILABLE;
        boolean vanilla = environment == Environment.VANILLA || environment == Environment.OPTIFINE
                || environment == Environment.FORGE || environment == Environment.LUNAR;
        if ((scope == Scope.VANILLA && vanilla) || (scope == Scope.CB && environment == Environment.CHEATBREAKER)) {
            return AVAILABLE;
        }
        return UNSUPPORTED_CLIENT;
    }
}
