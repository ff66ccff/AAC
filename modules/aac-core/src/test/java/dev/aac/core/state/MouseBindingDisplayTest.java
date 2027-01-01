package dev.aac.core.state;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MouseBindingDisplayTest {
    @ParameterizedTest
    @CsvSource({"0,LMB", "1,RMB", "2,MMB"})
    void mixedChordKeepsCaptureOrderButFormatsAStableShortcut(int button, String label) {
        int mouse = KeyNames.mouseCode(button);
        int control = 29;
        int shift = 42;
        KeyChordModel chord = new KeyChordModel();
        chord.addKey(mouse);
        chord.addKey(shift);
        chord.addKey(control);
        chord.addKey(mouse);

        assertEquals(label + "+LSHIFT+LCONTROL", chord.label(KeyNames::name));
        int[] held = {control, mouse, mouse, shift};
        assertTrue(chord.matches(held));
        assertEquals("LCONTROL+LSHIFT+" + label, KeyChordModel.format(held, KeyNames::name));

        BindManager input = new BindManager(new ModuleManager());
        input.onKeyDown(control);
        input.onKeyDown(shift);
        assertFalse(chord.isPressed(input::isDown));
        input.onKeyDown(mouse);
        assertTrue(chord.isPressed(input::isDown));
        input.onKeyUp(mouse);
        assertFalse(chord.isPressed(input::isDown));
        assertEquals(label + "+LSHIFT+LCONTROL", chord.label(KeyNames::name));
    }

    @Test
    void conflictListSeparatesKeyboardAndMouseLabelsAndSurvivesRebinding() {
        int right = KeyNames.mouseCode(1);
        Map<String, Integer> bindings = new LinkedHashMap<>();
        bindings.put("second", right);
        bindings.put("next", 1);
        bindings.put("first", right);
        bindings.put("back", 1);
        bindings.put("other", KeyNames.mouseCode(0));

        KeybindConflictModel model = new KeybindConflictModel();
        List<KeybindConflictModel.Conflict> shown = model.conflicts(bindings);
        assertEquals(2, shown.size());
        assertEquals("ESCAPE", KeyNames.name(shown.get(0).keyCode));
        assertEquals(Arrays.asList("back", "next"), shown.get(0).moduleIds);
        assertEquals("RMB", KeyNames.name(shown.get(1).keyCode));
        assertEquals(Arrays.asList("first", "second"), shown.get(1).moduleIds);

        bindings.put("second", -1);
        assertEquals(Arrays.asList("back", "next"), model.conflictingModules(bindings));
        assertFalse(model.hasConflict(bindings, "first", right));
        assertTrue(model.hasConflict(bindings, "second", right));
        assertEquals(Arrays.asList("first", "second"), shown.get(1).moduleIds);
    }
}
