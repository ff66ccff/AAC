package dev.aac.core.modules.hud;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests named macro storage and command expansion. */
public final class MacroModelTest {
    @Test
    void addStoresMacrosAndAllIsReadOnly() {
        MacroModel model = new MacroModel();

        model.add("home", "/warp home", 21);

        assertEquals(1, model.all().size());
        assertEquals("home", model.all().get(0).name);
        assertEquals("/warp home", model.all().get(0).command);
        assertEquals(21, model.all().get(0).keyCode);
        assertThrows(UnsupportedOperationException.class,
                () -> model.all().clear());
    }

    @Test
    void sameNameReplacesExistingMacro() {
        MacroModel model = new MacroModel();
        model.add("home", "/warp home", 21);

        model.add("home", "/spawn", 22);

        assertEquals(1, model.all().size());
        assertEquals("/spawn", model.all().get(0).command);
        assertEquals(22, model.all().get(0).keyCode);
    }

    @Test
    void fullModelDiscardsOldestNewMacro() {
        MacroModel model = new MacroModel();
        for (int i = 1; i <= 33; i++) {
            model.add("macro" + i, "/command" + i, i);
        }

        assertEquals(32, model.all().size());
        assertNull(model.byKey(1));
        assertEquals("macro2", model.all().get(0).name);
        assertEquals("macro33", model.all().get(31).name);
    }

    @Test
    void findsMacroByKeyCode() {
        MacroModel model = new MacroModel();
        model.add("home", "/warp home", 21);

        assertNotNull(model.byKey(21));
        assertEquals("home", model.byKey(21).name);
        assertNull(model.byKey(99));
    }

    @Test
    void removesMacroByName() {
        MacroModel model = new MacroModel();
        model.add("home", "/warp home", 21);

        assertTrue(model.remove("home"));
        assertFalse(model.remove("home"));
        assertTrue(model.all().isEmpty());
    }

    @Test
    void expandsMatchingSlashCommandsAndKeepsOtherLines() {
        MacroModel model = new MacroModel();
        model.add("home", "/warp home", 21);

        assertEquals(Arrays.asList("/warp home", "hello", "", "/missing", ""),
                model.expand("/home extra\nhello\n\n/missing\n"));
    }

    @Test
    void nullTextExpandsToEmptyList() {
        MacroModel model = new MacroModel();

        assertTrue(model.expand(null).isEmpty());
    }

    @Test
    void ignoresBlankNamesCommandsAndInvalidKeys() {
        MacroModel model = new MacroModel();

        model.add(null, "/command", 1);
        model.add("   ", "/command", 2);
        model.add("name", null, 3);
        model.add("name", "   ", 4);
        model.add("name", "/command", 0);
        model.add("name", "/command", -1);

        assertTrue(model.all().isEmpty());
    }
}
