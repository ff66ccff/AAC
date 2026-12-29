package dev.aac.core.state;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Computes keybind conflicts from module identifiers and key codes. */
public final class KeybindConflictModel {
    /** A key code shared by at least two distinct modules. */
    public static final class Conflict {
        public final int keyCode;
        public final List<String> moduleIds;

        /** Creates a conflict with a sorted, immutable copy of module identifiers. */
        public Conflict(int keyCode, List<String> moduleIds) {
            this.keyCode = keyCode;
            List<String> sorted = new ArrayList<String>(moduleIds);
            Collections.sort(sorted);
            this.moduleIds = Collections.unmodifiableList(sorted);
        }
    }

    /** Returns conflicts ordered by key code, with module identifiers ordered lexically. */
    public List<Conflict> conflicts(Map<String, Integer> keybinds) {
        Map<Integer, Set<String>> modulesByKey = groupedModules(keybinds);
        List<Conflict> result = new ArrayList<Conflict>();
        for (Map.Entry<Integer, Set<String>> entry : modulesByKey.entrySet()) {
            if (entry.getValue().size() >= 2) {
                result.add(new Conflict(entry.getKey().intValue(),
                        new ArrayList<String>(entry.getValue())));
            }
        }
        return Collections.unmodifiableList(result);
    }

    /** Returns the unique module identifiers participating in any conflict, sorted lexically. */
    public List<String> conflictingModules(Map<String, Integer> keybinds) {
        Set<String> result = new TreeSet<String>();
        for (Conflict conflict : conflicts(keybinds)) {
            result.addAll(conflict.moduleIds);
        }
        return Collections.unmodifiableList(new ArrayList<String>(result));
    }

    /** Returns whether assigning the key code to the module would conflict with another module. */
    public boolean hasConflict(Map<String, Integer> keybinds, String moduleId, int keyCode) {
        if (keyCode <= 0 || moduleId == null || moduleId.trim().isEmpty() || keybinds == null) {
            return false;
        }
        for (Map.Entry<String, Integer> entry : keybinds.entrySet()) {
            String otherId = entry.getKey();
            Integer otherKey = entry.getValue();
            if (otherId != null && !otherId.trim().isEmpty() && !moduleId.equals(otherId)
                    && otherKey != null && otherKey.intValue() == keyCode) {
                return true;
            }
        }
        return false;
    }

    private Map<Integer, Set<String>> groupedModules(Map<String, Integer> keybinds) {
        Map<Integer, Set<String>> modulesByKey = new TreeMap<Integer, Set<String>>();
        if (keybinds == null) {
            return modulesByKey;
        }
        for (Map.Entry<String, Integer> entry : keybinds.entrySet()) {
            String moduleId = entry.getKey();
            Integer keyCode = entry.getValue();
            if (moduleId == null || moduleId.trim().isEmpty() || keyCode == null
                    || keyCode.intValue() <= 0) {
                continue;
            }
            Integer key = Integer.valueOf(keyCode.intValue());
            Set<String> moduleIds = modulesByKey.get(key);
            if (moduleIds == null) {
                moduleIds = new TreeSet<String>();
                modulesByKey.put(key, moduleIds);
            }
            moduleIds.add(moduleId);
        }
        return modulesByKey;
    }
}
