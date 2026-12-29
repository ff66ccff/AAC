package dev.aac.core.command;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandParserTest {
    @Test
    void parsesEmptyInputsAndPrefixOnly() {
        assertParsed("", new String[0], CommandParser.parse(null));
        assertParsed("", new String[0], CommandParser.parse(""));
        assertParsed("", new String[0], CommandParser.parse("."));
        assertParsed("", new String[0], CommandParser.parse("  .  \t"));
    }

    @Test
    void trimsSplitsAndLowercasesOnlyTheLabel() {
        CommandParser.Parsed parsed = CommandParser.parse("  .HeLP   Two\tTHREE  ");
        assertParsed("help", new String[] {"Two", "THREE"}, parsed);
        assertEquals(parsed, new CommandParser.Parsed("help", new String[] {"Two", "THREE"}));
        assertEquals(parsed.hashCode(), new CommandParser.Parsed("help",
                new String[] {"Two", "THREE"}).hashCode());
        assertFalse(parsed.isEmpty());
        assertTrue(parsed.toString().contains("help"));
    }

    @Test
    void nonMatchingPrefixIsPreserved() {
        assertParsed("/foo", new String[0], CommandParser.parse("/foo", '.'));
        assertParsed("bar", new String[0], CommandParser.parse("/bar", '/'));
    }

    @Test
    void detectsPrefix() {
        assertTrue(CommandParser.hasPrefix(".help", '.'));
        assertFalse(CommandParser.hasPrefix("help", '.'));
        assertFalse(CommandParser.hasPrefix("", '.'));
        assertFalse(CommandParser.hasPrefix(null, '.'));
    }

    private static void assertParsed(String label, String[] args, CommandParser.Parsed parsed) {
        assertEquals(label, parsed.label);
        assertArrayEquals(args, parsed.args);
        assertEquals(label.isEmpty(), parsed.isEmpty());
    }
}
