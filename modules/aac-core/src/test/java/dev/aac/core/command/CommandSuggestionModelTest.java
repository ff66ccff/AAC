package dev.aac.core.command;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandSuggestionModelTest {
    @Test
    void suggestsPrefixedCommandsAndHandlesEmptyInput() {
        CommandSuggestionModel model = model("toggle", "teleport", "help");

        assertEquals(Arrays.asList(".teleport", ".toggle"), model.suggest(".t"));
        assertEquals(Arrays.asList(".help", ".teleport", ".toggle"), model.suggest("."));
        assertEquals(Collections.emptyList(), model.suggest(null));
        assertEquals(Collections.emptyList(), model.suggest("  \t"));
    }

    @Test
    void ignoresCaseAndDoesNotSuggestAfterArgumentsStart() {
        CommandSuggestionModel model = model("toggle", "teleport");

        assertEquals(Arrays.asList(".toggle"), model.suggest(".TOG"));
        assertEquals(Collections.emptyList(), model.suggest(".toggle "));
        assertEquals(Collections.emptyList(), model.suggest(".toggle target"));
        assertTrue(model.isComplete(".TOGGLE"));
        assertFalse(model.isComplete(".tog"));
    }

    @Test
    void appliesOnlyUniqueMatchesAndPreservesAmbiguousInput() {
        CommandSuggestionModel model = model("toggle", "teleport", "help");

        assertEquals(".toggle ", model.apply(".TOG"));
        assertEquals(".help ", model.apply("HELP"));
        assertEquals(".t", model.apply(".t"));
        assertEquals(".toggle target", model.apply(".toggle target"));
        assertEquals("", model.apply(null));
    }

    @Test
    void limitsSuggestionsToEight() {
        CommandSuggestionModel model = model("alpha", "alpine", "amber", "amigo", "apply",
                "apricot", "arc", "arrow", "atom", "azure");

        assertEquals(8, model.suggest("a").size());
    }

    @Test
    void computesSharedPrefixAndRejectsNullRegistry() {
        CommandSuggestionModel model = model("help");

        assertEquals(".hel", model.commonPrefix(
                Arrays.asList(".help", ".hello", ".helium")));
        assertEquals("", model.commonPrefix(null));
        assertEquals("", model.commonPrefix(Collections.<String>emptyList()));
        assertThrows(IllegalArgumentException.class, () -> new CommandSuggestionModel(null));
    }

    private static CommandSuggestionModel model(String... names) {
        CommandRegistry registry = new CommandRegistry();
        for (String name : names) {
            registry.register(name, null, args -> null);
        }
        return new CommandSuggestionModel(registry);
    }
}
