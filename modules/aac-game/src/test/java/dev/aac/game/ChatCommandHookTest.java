package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.command.CommandParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies the local chat command dispatcher used by the agent chat hook. */
class ChatCommandHookTest {
    private Object previousAdapter;
    private Object previousChat;
    private boolean previousInstalled;

    @BeforeEach
    void isolateCoreBridge() throws Exception {
        previousAdapter = CoreBridge.adapter();
        previousChat = System.getProperties().get("aac.chat");
        previousInstalled = installedFlag();
        CoreBridge.setAdapter(null);
        setInstalled(false);
        System.getProperties().remove("aac.chat");
    }

    @AfterEach
    void restoreCoreBridge() throws Exception {
        if (previousAdapter instanceof CoreBridge.Adapter) {
            CoreBridge.setAdapter((CoreBridge.Adapter) previousAdapter);
        } else {
            CoreBridge.setAdapter(null);
        }
        setInstalled(previousInstalled);
        if (previousChat == null) {
            System.getProperties().remove("aac.chat");
        } else {
            System.getProperties().put("aac.chat", previousChat);
        }
    }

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

    private static boolean installedFlag() throws Exception {
        Field field = CoreBridge.class.getDeclaredField("installed");
        field.setAccessible(true);
        return field.getBoolean(null);
    }

    private static void setInstalled(boolean value) throws Exception {
        Field field = CoreBridge.class.getDeclaredField("installed");
        field.setAccessible(true);
        field.setBoolean(null, value);
    }
}
