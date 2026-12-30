package dev.aac.core.modules;

import dev.aac.core.modules.hud.MacroModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Stores key-bound macros and optionally expands commands in chat. */
public final class MacrosModule extends AacModule {
    private static final int MODEL_CAPACITY = 32;

    private final Setting max = add(Setting.number("max", 32, 1, 64, 1));
    private final Setting expandChat = add(Setting.bool("expand_chat", true));
    private final Setting prefix = add(Setting.text("prefix", "/"));
    private final Setting mode = add(Setting.mode("mode", 0, "CHAT", "COMMAND", "KEY"));
    private final Setting repeat = add(Setting.number("repeat", 1, 1, 10, 1));
    private final Setting cooldown = add(Setting.number("cooldown", 0, 0, 5000, 50));
    private final Setting caseSensitive = add(Setting.bool("case_sensitive", true));
    private final Setting allowChain = add(Setting.bool("allow_chain", false));
    private final Setting list = add(Setting.text("list", ""));
    private final Setting showNotification = add(Setting.bool("show_notification", false));
    private final Setting cancelOwn = add(Setting.bool("cancel_own", false));

    // A single MacroModel evicts its oldest entry after 32 distinct names.
    private final MacroModel model = new MacroModel();
    private final MacroModel overflow = new MacroModel();
    private final Map<Integer, Long> lastTriggerMillis = new HashMap<Integer, Long>();

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "macros";
    }

    /** Keeps the earliest macros when reducing the limit. */
    public void setMax(int n) {
        max.setNumber(n);
        enforceLimit();
    }

    /** Adds a macro if space remains, or updates an existing name in place. */
    public void add(String name, String command, int keyCode) {
        syncModels();
        enforceLimit();
        if (containsName(model, name)) {
            model.add(name, command, keyCode);
            return;
        }
        int size = model.all().size() + overflow.all().size();
        if (size < max.asInt() || containsName(overflow, name)) {
            MacroModel target = size < MODEL_CAPACITY ? model : overflow;
            target.add(name, command, keyCode);
        }
    }

    /** Returns the first macro bound to the key, or null if none is bound. */
    public MacroModel.Macro byKey(int keyCode) {
        syncModels();
        enforceLimit();
        MacroModel.Macro macro = model.byKey(keyCode);
        return macro == null ? overflow.byKey(keyCode) : macro;
    }

    /** Expands the original message only when it starts with the configured prefix. */
    public List<String> expand(String text) {
        syncModels();
        enforceLimit();
        if (text == null) {
            return Collections.emptyList();
        }
        if (!expandChat.asBool() || "KEY".equals(mode.asModeName())) {
            return Arrays.asList(lines(text));
        }
        if ("COMMAND".equals(mode.asModeName())) {
            if (!text.startsWith("/")) {
                return Arrays.asList(lines(text));
            }
        } else if (!text.startsWith(prefix.asText())) {
            return Arrays.asList(lines(text));
        }
        List<String> result = expandOnce(text);
        if (allowChain.asBool()) {
            for (int pass = 0; pass < 8; pass++) {
                String joined = joinLines(result);
                List<String> next = expandOnce(joined);
                if (next.equals(result)) {
                    break;
                }
                result = next;
            }
        }
        int repeatCount = repeat.asInt();
        if (repeatCount > 1) {
            String[] original = lines(text);
            if (result.size() == original.length) {
                List<String> repeated = new ArrayList<String>();
                for (int i = 0; i < result.size(); i++) {
                    repeated.add(result.get(i));
                    if (!result.get(i).equals(original[i])) {
                        for (int r = 1; r < repeatCount; r++) {
                            repeated.add(result.get(i));
                        }
                    }
                }
                result = repeated;
            }
        }
        return result;
    }

    /** Returns the distinct bound key codes in insertion order, without duplicates. */
    public List<Integer> boundKeys() {
        syncModels();
        enforceLimit();
        LinkedHashSet<Integer> keys = new LinkedHashSet<Integer>();
        for (MacroModel.Macro macro : model.all()) {
            keys.add(Integer.valueOf(macro.keyCode));
        }
        for (MacroModel.Macro macro : overflow.all()) {
            keys.add(Integer.valueOf(macro.keyCode));
        }
        return Collections.unmodifiableList(new ArrayList<Integer>(keys));
    }

    /** Returns whether the key macro may trigger again at the given time. */
    public boolean canTrigger(int keyCode, long nowMillis) {
        long cd = Math.round(cooldown.asNumber());
        if (cd <= 0) {
            return true;
        }
        Long last = lastTriggerMillis.get(Integer.valueOf(keyCode));
        return last == null || nowMillis - last.longValue() >= cd;
    }

    /** Records a successful key macro trigger for cooldown tracking. */
    public void recordTrigger(int keyCode, long nowMillis) {
        lastTriggerMillis.put(Integer.valueOf(keyCode), Long.valueOf(nowMillis));
    }

    /** Imports semicolon or newline separated entries in name|command|key format. */
    public void loadList(String spec) {
        list.setText(spec == null ? "" : spec);
        importListFromSetting();
    }

    /** Imports the macro definitions currently stored in the list setting. */
    public void importListFromSetting() {
        String spec = list.asText();
        if (spec == null || spec.trim().isEmpty()) {
            return;
        }
        for (String entry : spec.split("[;\\r\\n]+")) {
            String trimmed = entry.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String[] parts = trimmed.split("\\|", 3);
            if (parts.length != 3) {
                continue;
            }
            try {
                int key = Integer.parseInt(parts[2].trim());
                add(parts[0].trim(), parts[1].trim(), key);
            } catch (NumberFormatException ignored) {
                // Ignore malformed key values instead of failing the whole import.
            }
        }
    }

    /** Removes every macro without changing the settings. */
    public void clear() {
        model.clear();
        overflow.clear();
        lastTriggerMillis.clear();
    }

    public String triggerMode() {
        return mode.asModeName();
    }

    public int repeat() {
        return repeat.asInt();
    }

    public double cooldownMs() {
        return cooldown.asNumber();
    }

    public boolean caseSensitive() {
        return caseSensitive.asBool();
    }

    public boolean allowChain() {
        return allowChain.asBool();
    }

    public String listText() {
        return list.asText();
    }

    public boolean showNotification() {
        return showNotification.asBool();
    }

    public boolean cancelOwn() {
        return cancelOwn.asBool();
    }

    private List<String> expandOnce(String text) {
        String[] original = lines(text);
        List<String> result = model.expand(text);
        if (!overflow.all().isEmpty()) {
            // Expand both against the original lines so commands never expand recursively.
            List<String> extra = overflow.expand(text);
            for (int i = 0; i < original.length; i++) {
                if (!extra.get(i).equals(original[i])) {
                    result.set(i, extra.get(i));
                }
            }
        }
        return result;
    }

    private void syncModels() {
        boolean sensitive = caseSensitive.asBool();
        model.setCaseSensitive(sensitive);
        overflow.setCaseSensitive(sensitive);
    }

    private void enforceLimit() {
        trim(model, max.asInt());
        trim(overflow, Math.max(0, max.asInt() - MODEL_CAPACITY));
    }

    private static void trim(MacroModel target, int limit) {
        List<MacroModel.Macro> entries = target.all();
        while (entries.size() > limit) {
            target.remove(entries.get(entries.size() - 1).name);
        }
    }

    private static boolean containsName(MacroModel target, String name) {
        for (MacroModel.Macro macro : target.all()) {
            if (macro.name.equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static String[] lines(String text) {
        return text.split("\\r\\n|\\n|\\r", -1);
    }

    private static String joinLines(List<String> lines) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                result.append('\n');
            }
            result.append(lines.get(i));
        }
        return result.toString();
    }
}
