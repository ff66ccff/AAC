package dev.aac.core.state;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeybindConflictModelTest {
    private final KeybindConflictModel model = new KeybindConflictModel();

    @Test
    void groupsRepeatedKeysAndSortsResults() {
        Map<String, Integer> keybinds = new HashMap<String, Integer>();
        keybinds.put("zeta", Integer.valueOf(42));
        keybinds.put("beta", Integer.valueOf(7));
        keybinds.put("alpha", Integer.valueOf(42));
        keybinds.put("gamma", Integer.valueOf(7));

        List<KeybindConflictModel.Conflict> conflicts = model.conflicts(keybinds);

        assertEquals(2, conflicts.size());
        assertEquals(7, conflicts.get(0).keyCode);
        assertEquals(Arrays.asList("beta", "gamma"), conflicts.get(0).moduleIds);
        assertEquals(42, conflicts.get(1).keyCode);
        assertEquals(Arrays.asList("alpha", "zeta"), conflicts.get(1).moduleIds);
    }

    @Test
    void ignoresNonPositiveKeysAndBlankIdentifiers() {
        Map<String, Integer> keybinds = new HashMap<String, Integer>();
        keybinds.put("zero-a", Integer.valueOf(0));
        keybinds.put("zero-b", Integer.valueOf(0));
        keybinds.put("negative", Integer.valueOf(-1));
        keybinds.put(" ", Integer.valueOf(12));
        keybinds.put("valid", Integer.valueOf(12));

        assertTrue(model.conflicts(keybinds).isEmpty());
    }

    @Test
    void conflictingModulesAreUniqueAndSorted() {
        Map<String, Integer> keybinds = new HashMap<String, Integer>();
        keybinds.put("charlie", Integer.valueOf(9));
        keybinds.put("alpha", Integer.valueOf(9));
        keybinds.put("bravo", Integer.valueOf(9));
        keybinds.put("alpha-two-key", Integer.valueOf(3));
        keybinds.put("bravo-two-key", Integer.valueOf(3));

        assertEquals(Arrays.asList("alpha", "alpha-two-key", "bravo", "bravo-two-key",
                "charlie"), model.conflictingModules(keybinds));
    }

    @Test
    void conflictModuleIdsAreCopiedAndSorted() {
        List<String> source = new ArrayList<String>(Arrays.asList("zeta", "alpha"));
        KeybindConflictModel.Conflict conflict = new KeybindConflictModel.Conflict(4, source);
        source.set(0, "changed");

        assertEquals(Arrays.asList("alpha", "zeta"), conflict.moduleIds);
        assertThrows(UnsupportedOperationException.class, new Executable() {
            @Override
            public void execute() {
                conflict.moduleIds.add("changed");
            }
        });
    }

    @Test
    void hasConflictChecksOtherModulesAndIgnoresOwnOldBinding() {
        Map<String, Integer> keybinds = new HashMap<String, Integer>();
        keybinds.put("self", Integer.valueOf(5));
        keybinds.put("other", Integer.valueOf(8));

        assertTrue(model.hasConflict(keybinds, "self", 8));
        assertFalse(model.hasConflict(keybinds, "self", 5));
        assertFalse(model.hasConflict(keybinds, "new", 6));
    }

    @Test
    void hasConflictReturnsFalseForInvalidInputsAndEmptyMap() {
        assertFalse(model.hasConflict(null, "module", 2));
        assertFalse(model.hasConflict(Collections.<String, Integer>emptyMap(), "module", 2));
        assertFalse(model.hasConflict(Collections.<String, Integer>emptyMap(), null, 2));
        assertFalse(model.hasConflict(Collections.<String, Integer>emptyMap(), "module", 0));
        assertFalse(model.hasConflict(Collections.<String, Integer>emptyMap(), "module", -1));
        assertTrue(model.conflicts(null).isEmpty());
        assertTrue(model.conflictingModules(null).isEmpty());
    }

    @Test
    void ignoresNullModuleIdsAndKeyCodes() {
        Map<String, Integer> keybinds = new HashMap<String, Integer>();
        keybinds.put(null, Integer.valueOf(11));
        keybinds.put("missing-key", null);
        keybinds.put("valid", Integer.valueOf(11));

        assertTrue(model.conflicts(keybinds).isEmpty());
        assertTrue(model.hasConflict(keybinds, "new", 11));
    }
}
