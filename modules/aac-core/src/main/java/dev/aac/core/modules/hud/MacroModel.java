package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Stores named chat macros and expands matching commands line by line. */
public final class MacroModel {
    private static final int MAX_MACROS = 32;

    /** One named macro entry. */
    public static final class Macro {
        public final String name;
        public final String command;
        public final int keyCode;

        public Macro(String name, String command, int keyCode) {
            this.name = name;
            this.command = command;
            this.keyCode = keyCode;
        }
    }

    private final List<Macro> macros = new ArrayList<Macro>();
    private final Map<String, Macro> byName = new HashMap<String, Macro>();
    private final List<Macro> readOnlyMacros = Collections.unmodifiableList(macros);
    private boolean caseSensitive = true;

    /** Adds a macro, replacing an existing macro with the same name. */
    public void add(String name, String command, int keyCode) {
        if (name == null || command == null || name.trim().isEmpty()
                || command.trim().isEmpty() || keyCode <= 0) {
            return;
        }

        Macro macro = new Macro(name, command, keyCode);
        Macro previous = byName.put(key(name), macro);
        if (previous != null) {
            int index = macros.indexOf(previous);
            macros.set(index, macro);
            return;
        }
        if (macros.size() >= MAX_MACROS) {
            Macro oldest = macros.remove(0);
            byName.remove(key(oldest.name));
        }
        macros.add(macro);
    }

    /** Controls whether macro names are matched case-sensitively. */
    public void setCaseSensitive(boolean value) {
        if (caseSensitive == value) {
            return;
        }
        caseSensitive = value;
        byName.clear();
        for (Macro macro : macros) {
            byName.put(key(macro.name), macro);
        }
    }

    public boolean caseSensitive() {
        return caseSensitive;
    }

    /** Returns an unmodifiable view of the macros in insertion order. */
    public List<Macro> all() {
        return readOnlyMacros;
    }

    /** Returns the first macro assigned to the key code, or null if absent. */
    public Macro byKey(int keyCode) {
        for (Macro macro : macros) {
            if (macro.keyCode == keyCode) {
                return macro;
            }
        }
        return null;
    }

    /** Removes a macro by name and reports whether it was present. */
    public boolean remove(String name) {
        Macro macro = name == null ? null : byName.remove(key(name));
        return macro != null && macros.remove(macro);
    }

    /** Expands matching slash commands while preserving all other lines. */
    public List<String> expand(String text) {
        if (text == null) {
            return Collections.emptyList();
        }
        String[] lines = text.split("\\r\\n|\\n|\\r", -1);
        List<String> expanded = new ArrayList<String>(lines.length);
        for (String line : lines) {
            Macro macro = macroForLine(line);
            expanded.add(macro == null ? line : macro.command);
        }
        return expanded;
    }

    /** Removes every macro. */
    public void clear() {
        macros.clear();
        byName.clear();
    }

    private Macro macroForLine(String line) {
        if (line.length() == 0 || line.charAt(0) != '/') {
            return null;
        }
        int end = 1;
        while (end < line.length() && !Character.isWhitespace(line.charAt(end))) {
            end++;
        }
        if (end == 1) {
            return null;
        }
        return byName.get(key(line.substring(1, end)));
    }

    private String key(String name) {
        return caseSensitive ? name : name.toLowerCase(Locale.ROOT);
    }
}
