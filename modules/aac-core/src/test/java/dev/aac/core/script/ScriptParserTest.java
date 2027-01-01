package dev.aac.core.script;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScriptParserTest {
    @Test
    void parsesValidScriptAndKeepsCollectionsImmutable() {
        String source = "{\"version\":1,\"name\":\"combat_macro\","
                + "\"parameters\":[\"target\"],"
                + "\"permissions\":[\"chat.send\",\"input.read\"],"
                + "\"commands\":[{\"name\":\"say\",\"args\":[\"hello world\",\"target\"]},"
                + "{\"name\":\"wait\",\"args\":[\"20\"]}]}";

        ScriptDefinition definition = ScriptParser.parse(source);

        assertEquals(1, definition.version);
        assertEquals("combat_macro", definition.name);
        assertEquals(1, definition.parameters.size());
        assertEquals("target", definition.parameters.get(0).name);
        assertEquals(2, definition.permissions.size());
        assertEquals("chat.send", definition.permissions.get(0));
        assertEquals(2, definition.commands.size());
        assertEquals("say", definition.commands.get(0).name);
        assertEquals("hello world", definition.commands.get(0).args.get(0));
        assertThrows(UnsupportedOperationException.class,
                () -> definition.commands.add(new ScriptCommand("wait", java.util.Collections.<String>emptyList())));
    }

    @Test
    void acceptsAnEmptyCommandSequence() {
        ScriptDefinition definition = ScriptParser.parse(
                "{\"version\":1,\"name\":\"empty\",\"commands\":[]}");

        assertTrue(definition.parameters.isEmpty());
        assertTrue(definition.permissions.isEmpty());
        assertTrue(definition.commands.isEmpty());
    }

    @Test
    void reportsEmptyInputWithPositionAndPath() {
        ScriptParseException exception = assertThrows(ScriptParseException.class,
                () -> ScriptParser.parse(" \n\t"));

        assertEquals(ScriptParseException.Code.EMPTY_INPUT, exception.code);
        assertEquals(0, exception.position);
        assertEquals(1, exception.line);
        assertEquals(1, exception.column);
        assertEquals("$", exception.path);
        assertFalse(exception.getMessage().isEmpty());
    }

    @Test
    void rejectsOversizedSource() {
        StringBuilder source = new StringBuilder("{\"version\":1,\"name\":\"");
        for (int i = 0; i < ScriptParser.MAX_SOURCE_LENGTH; i++) {
            source.append('a');
        }
        source.append("\"}");

        ScriptParseException exception = assertThrows(ScriptParseException.class,
                () -> ScriptParser.parse(source.toString()));

        assertEquals(ScriptParseException.Code.INPUT_TOO_LONG, exception.code);
        assertEquals("$", exception.path);
    }

    @Test
    void rejectsDuplicateKeysAndReportsTheSecondKeyPosition() {
        String source = "{\"version\":1,\"name\":\"first\",\"name\":\"second\"}";

        ScriptParseException exception = assertThrows(ScriptParseException.class,
                () -> ScriptParser.parse(source));

        assertEquals(ScriptParseException.Code.DUPLICATE_KEY, exception.code);
        assertTrue(exception.position >= source.indexOf("\"name\":\"second\""));
        assertEquals("$", exception.path);
    }

    @Test
    void rejectsNestedInputBeyondTheSafeDepth() {
        StringBuilder source = new StringBuilder();
        source.append("{\"version\":1,\"name\":\"deep\",\"commands\":");
        for (int i = 0; i < ScriptParser.MAX_NESTING_DEPTH + 2; i++) {
            source.append('[');
        }
        source.append("0");
        for (int i = 0; i < ScriptParser.MAX_NESTING_DEPTH + 2; i++) {
            source.append(']');
        }
        source.append('}');

        ScriptParseException exception = assertThrows(ScriptParseException.class,
                () -> ScriptParser.parse(source.toString()));

        assertEquals(ScriptParseException.Code.NESTING_TOO_DEEP, exception.code);
        assertTrue(exception.path.startsWith("$.commands"));
    }

    @Test
    void rejectsIllegalCharactersInNamesAndArguments() {
        ScriptParseException nameError = assertThrows(ScriptParseException.class,
                () -> ScriptParser.parse(
                        "{\"version\":1,\"name\":\"bad name\",\"commands\":[]}"));
        assertEquals(ScriptParseException.Code.INVALID_NAME, nameError.code);
        assertEquals("$.name", nameError.path);

        ScriptParseException argumentError = assertThrows(ScriptParseException.class,
                () -> ScriptParser.parse(
                        "{\"version\":1,\"name\":\"safe\",\"commands\":["
                                + "{\"name\":\"say\",\"args\":[\"bad\\u0001\"]}]}"));
        assertEquals(ScriptParseException.Code.INVALID_ARGUMENT, argumentError.code);
        assertEquals("$.commands[0].args[0]", argumentError.path);
    }

    @Test
    void rejectsIncompatibleVersion() {
        ScriptParseException exception = assertThrows(ScriptParseException.class,
                () -> ScriptParser.parse("{\"version\":2,\"name\":\"safe\"}"));

        assertEquals(ScriptParseException.Code.INCOMPATIBLE_VERSION, exception.code);
        assertEquals("$.version", exception.path);
    }

    @Test
    void parsesPermissionsAndRejectsInvalidPermissionDeclaration() {
        ScriptDefinition definition = ScriptParser.parse(
                "{\"version\":1,\"name\":\"safe\",\"permissions\":[\"chat.send\"]}");
        assertEquals("chat.send", definition.permissions.get(0));

        ScriptParseException exception = assertThrows(ScriptParseException.class,
                () -> ScriptParser.parse(
                        "{\"version\":1,\"name\":\"safe\","
                                + "\"permissions\":[\"Chat Send\"]}"));
        assertEquals(ScriptParseException.Code.INVALID_PERMISSION, exception.code);
        assertEquals("$.permissions[0]", exception.path);
    }

    @Test
    void enforcesFieldAndCollectionLengthLimits() {
        StringBuilder longName = new StringBuilder();
        longName.append("{\"version\":1,\"name\":\"");
        for (int i = 0; i < ScriptParser.MAX_NAME_LENGTH + 1; i++) {
            longName.append('a');
        }
        longName.append("\"}");
        ScriptParseException nameError = assertThrows(ScriptParseException.class,
                () -> ScriptParser.parse(longName.toString()));
        assertEquals(ScriptParseException.Code.TOO_LONG, nameError.code);

        StringBuilder permissions = new StringBuilder(
                "{\"version\":1,\"name\":\"safe\",\"permissions\":[");
        for (int i = 0; i < ScriptParser.MAX_PERMISSIONS + 1; i++) {
            if (i > 0) {
                permissions.append(',');
            }
            permissions.append("\"p").append(i).append("\"");
        }
        permissions.append("]}");
        ScriptParseException permissionError = assertThrows(ScriptParseException.class,
                () -> ScriptParser.parse(permissions.toString()));
        assertEquals(ScriptParseException.Code.TOO_MANY_PERMISSIONS, permissionError.code);
    }
}
