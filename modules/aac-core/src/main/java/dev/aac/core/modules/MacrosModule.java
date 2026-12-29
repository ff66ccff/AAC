package dev.aac.core.modules;

import dev.aac.core.modules.hud.MacroModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/** Stores key-bound macros and optionally expands commands in chat. */
public final class MacrosModule extends AacModule {
    private static final int MODEL_CAPACITY = 32;

    private final Setting max = add(Setting.number("max", 32, 1, 64, 1));
    private final Setting expandChat = add(Setting.bool("expand_chat", true));
    private final Setting prefix = add(Setting.text("prefix", "/"));

    // A single MacroModel evicts its oldest entry after 32 distinct names.
    private final MacroModel model = new MacroModel();
    private final MacroModel overflow = new MacroModel();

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
        enforceLimit();
        MacroModel.Macro macro = model.byKey(keyCode);
        return macro == null ? overflow.byKey(keyCode) : macro;
    }

    /** Expands the original message only when it starts with the configured prefix. */
    public List<String> expand(String text) {
        enforceLimit();
        if (text == null) {
            return Collections.emptyList();
        }
        if (!expandChat.asBool() || !text.startsWith(prefix.asText())) {
            return Arrays.asList(lines(text));
        }
        List<String> result = model.expand(text);
        if (!overflow.all().isEmpty()) {
            // Expand both against the original lines so commands never expand recursively.
            String[] original = lines(text);
            List<String> extra = overflow.expand(text);
            for (int i = 0; i < original.length; i++) {
                if (!extra.get(i).equals(original[i])) {
                    result.set(i, extra.get(i));
                }
            }
        }
        return result;
    }

    /** Returns the distinct bound key codes in insertion order, without duplicates. */
    public List<Integer> boundKeys() {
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

    /** Removes every macro without changing the settings. */
    public void clear() {
        model.clear();
        overflow.clear();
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
}
