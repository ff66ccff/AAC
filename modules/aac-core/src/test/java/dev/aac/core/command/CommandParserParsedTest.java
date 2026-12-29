package dev.aac.core.command;

import dev.aac.core.command.CommandParser.Parsed;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandParserParsedTest {
    @Test
    void missingLabelAndArgumentsAreNormalizedIndependently() {
        Parsed unlabeled = new Parsed(null, new String[] {"help"});
        assertTrue(unlabeled.isEmpty());
        assertEquals("", unlabeled.label);
        assertArrayEquals(new String[] {"help"}, unlabeled.args);

        Parsed noArgs = new Parsed("help", null);
        assertFalse(noArgs.isEmpty());
        assertEquals(CommandParser.parse(".help"), noArgs);
        assertEquals(CommandParser.parse(null), new Parsed(null, null));
    }

    @Test
    void copyingArgumentsProtectsTheParsedValueFromCallerChanges() {
        String[] args = {"Alex", null};
        Parsed parsed = new Parsed("tell", args);
        int hash = parsed.hashCode();

        args[0] = "Steve";
        args[1] = "hello";

        assertArrayEquals(new String[] {"Alex", null}, parsed.args);
        assertEquals(hash, parsed.hashCode());
    }

    @Test
    void equalityRequiresTheSameLabelAndOrderedArguments() {
        Parsed parsed = new Parsed("bind", new String[] {"jump", "J"});
        assertTrue(parsed.equals(parsed));
        assertFalse(parsed.equals(null));
        assertNotEquals(parsed, "bind jump J");
        assertNotEquals(parsed, new Parsed("unbind", parsed.args));
        assertNotEquals(parsed, new Parsed("bind", new String[] {"J", "jump"}));
        assertNotEquals(parsed, new Parsed("bind", new String[] {"jump"}));
    }
}
