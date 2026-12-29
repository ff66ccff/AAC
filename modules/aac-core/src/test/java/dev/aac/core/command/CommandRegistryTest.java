package dev.aac.core.command;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandRegistryTest {
    @Test
    void registersNamesAndAliasesCaseInsensitively() {
        CommandRegistry registry = new CommandRegistry();
        CommandRegistry.Command command = command("Teleport", Arrays.asList("tp", "warp"));
        registry.register(command);

        assertSame(command, registry.find("teleport"));
        assertSame(command, registry.find("TP"));
        assertNull(registry.find("missing"));
        assertEquals(Arrays.asList("teleport"), registry.names());
        assertThrows(UnsupportedOperationException.class, () -> registry.names().add("x"));
    }

    @Test
    void rejectsDuplicateNamesAliasesAndEmptyLabels() {
        CommandRegistry registry = new CommandRegistry();
        registry.register(command("home", Arrays.asList("h")));
        assertThrows(IllegalArgumentException.class,
                () -> registry.register(command("HOME", null)));
        assertThrows(IllegalArgumentException.class,
                () -> registry.register(command("back", Arrays.asList("H"))));
        assertThrows(IllegalArgumentException.class,
                () -> registry.register(command("", null)));
        assertThrows(IllegalArgumentException.class,
                () -> registry.register(command("ok", Arrays.asList((String) null))));
        assertEquals(Arrays.asList("home"), registry.names());
    }

    @Test
    void rejectsDuplicateAliasesWithinOneCommandWithoutRegisteringIt() {
        CommandRegistry registry = new CommandRegistry();

        assertThrows(IllegalArgumentException.class,
                () -> registry.register(command("repeat", Arrays.asList("r", "R"))));
        assertTrue(registry.names().isEmpty());
        assertNull(registry.find("repeat"));
        assertNull(registry.find("r"));
    }

    @Test
    void listsNamesInRegistrationOrderAndSuggestsSortedCanonicalNames() {
        CommandRegistry registry = new CommandRegistry();
        registry.register(command("zebra", Arrays.asList("z")));
        registry.register(command("Alpha", Arrays.asList("a")));
        registry.register(command("alpine", null));

        assertEquals(Arrays.asList("zebra", "alpha", "alpine"), registry.names());
        assertEquals(Arrays.asList("alpha", "alpine"), registry.suggestions("AL"));
        assertEquals(Arrays.asList("alpha", "alpine", "zebra"), registry.suggestions(""));
        assertThrows(UnsupportedOperationException.class,
                () -> registry.suggestions("a").clear());
    }

    @Test
    void dispatchesAndHandlesUnknownFailuresAndNullInput() {
        CommandRegistry registry = new CommandRegistry();
        registry.register("echo", new String[] {"e"}, args -> args[0] + ":" + args[1]);
        registry.register("broken", null, args -> {
            throw new IllegalStateException("failure");
        });

        assertEquals("hello:one", registry.dispatch(".E hello one two", '.'));
        assertEquals("Unknown command: nope", registry.dispatch(".NOPE", '.'));
        assertEquals("Command failed: broken", registry.dispatch(".broken", '.'));
        assertNull(registry.dispatch(null, '.'));
        assertNull(registry.dispatch("   .  ", '.'));
    }

    private static CommandRegistry.Command command(final String name, final List<String> aliases) {
        return new CommandRegistry.Command() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public List<String> aliases() {
                return aliases;
            }

            @Override
            public String execute(String[] args) {
                return null;
            }
        };
    }
}
