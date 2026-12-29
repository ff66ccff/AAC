package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.command.CommandParser;
import org.junit.jupiter.api.Test;

import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies the local chat command dispatcher used by the agent chat hook. */
class ChatCommandHookTest {
    @Test
    void normalChatIsNotConsumed() {
        assertFalse(RootState.get().handleChatMessage("hello world"));
        assertFalse(RootState.get().handleChatMessage(""));
        assertFalse(RootState.get().handleChatMessage(null));
        assertFalse(RootState.get().handleChatMessage("."));
    }

    @Test
    void dotCommandsAreConsumedAndUnknownCommandsStillBlocked() {
        assertTrue(RootState.get().handleChatMessage(".help"));
        assertTrue(RootState.get().handleChatMessage(".unknowncmd"));
        assertFalse(RootState.get().handleChatMessage(" /help"));
    }

    @Test
    void coreBridgeInstallsChatFunction() {
        CoreBridge.install(null);
        Object prop = System.getProperties().get("aac.chat");
        assertNotNull(prop);
        assertTrue(prop instanceof Function);
        @SuppressWarnings("unchecked")
        Function<String, Boolean> fn = (Function<String, Boolean>) prop;
        assertFalse(fn.apply("just chatting").booleanValue());
        assertTrue(fn.apply(".help").booleanValue());
    }

    @Test
    void parserRecognizesDotPrefix() {
        CommandParser.Parsed parsed = CommandParser.parse(".toggle sprint", '.');
        assertEquals("toggle", parsed.label);
        assertEquals("sprint", parsed.args[0]);
    }
}
