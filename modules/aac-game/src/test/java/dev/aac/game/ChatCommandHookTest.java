package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.command.CommandParser;
import dev.aac.core.game.GameApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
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
    void helpCommandSendsFeedbackWithoutRecursing() {
        RootState state = RootState.get();
        GameApi previous = state.game();
        RecordingGameApi fake = new RecordingGameApi();
        state.setGameApi(fake);
        try {
            assertTrue(state.handleChatMessage(".help"));
            assertEquals(1, fake.sent.size());
            String feedback = fake.sent.get(0);
            assertFalse(feedback.startsWith("."));
            assertFalse(state.handleChatMessage(feedback));
            assertEquals(1, fake.sent.size());
        } finally {
            state.setGameApi(previous);
        }
    }

    @Test
    void toggleAndModulesFeedbackDoNotReenterChatCommandHandling() {
        RootState state = RootState.get();
        GameApi previous = state.game();
        RecordingGameApi fake = new RecordingGameApi();
        final String moduleId = "chat-hook-recursion-test";
        dev.aac.core.state.AacModule module = new dev.aac.core.state.AacModule() {
            @Override public dev.aac.core.state.Category category() { return dev.aac.core.state.Category.HUD; }
            @Override public String id() { return moduleId; }
        };
        state.modules().register(module);
        state.setGameApi(fake);
        try {
            assertTrue(state.handleChatMessage(".toggle"));
            assertEquals(1, fake.sent.size());
            assertTrue(fake.sent.get(0).startsWith("Usage:"));
            assertFalse(state.handleChatMessage(fake.sent.get(0)));
            assertEquals(1, fake.sent.size());

            assertTrue(state.handleChatMessage(".modules"));
            assertEquals(2, fake.sent.size());
            assertTrue(fake.sent.get(1).contains(moduleId + "(off)"));
            assertFalse(state.handleChatMessage(fake.sent.get(1)));
            assertEquals(2, fake.sent.size());
        } finally {
            state.setGameApi(previous);
            state.modules().unregister(moduleId);
        }
    }

    @Test
    void ordinaryChatDoesNotSendFeedback() {
        RootState state = RootState.get();
        GameApi previous = state.game();
        RecordingGameApi fake = new RecordingGameApi();
        state.setGameApi(fake);
        try {
            assertFalse(state.handleChatMessage("hello"));
            assertTrue(fake.sent.isEmpty());
        } finally {
            state.setGameApi(previous);
        }
    }

    @Test
    void repeatedHelpCommandsDoNotLeaveChatHandlingSet() {
        RootState state = RootState.get();
        GameApi previous = state.game();
        RecordingGameApi fake = new RecordingGameApi();
        state.setGameApi(fake);
        try {
            assertTrue(state.handleChatMessage(".help"));
            assertTrue(state.handleChatMessage(".help"));
            assertTrue(state.handleChatMessage(".help"));
            assertEquals(3, fake.sent.size());
        } finally {
            state.setGameApi(previous);
        }
    }

    @Test
    void installedChatFunctionReturnsFalseForNull() {
        CoreBridge.install(null);
        Object prop = System.getProperties().get("aac.chat");
        assertTrue(prop instanceof Function);
        @SuppressWarnings("unchecked")
        Function<String, Boolean> fn = (Function<String, Boolean>) prop;
        assertFalse(fn.apply(null).booleanValue());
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

    private static final class RecordingGameApi implements GameApi {
        private final List<String> sent = new ArrayList<String>();

        @Override public boolean inGame() { return true; }
        @Override public boolean inWorld() { return true; }
        @Override public double playerX() { return 0.0D; }
        @Override public double playerY() { return 0.0D; }
        @Override public double playerZ() { return 0.0D; }
        @Override public float yaw() { return 0.0F; }
        @Override public float pitch() { return 0.0F; }
        @Override public void setYaw(float value) { }
        @Override public void setPitch(float value) { }
        @Override public float playerHealth() { return 20.0F; }
        @Override public int playerHurtTime() { return 0; }
        @Override public boolean isSprinting() { return false; }
        @Override public void setSprinting(boolean value) { }
        @Override public boolean attackKeyDown() { return false; }
        @Override public boolean useKeyDown() { return false; }
        @Override public boolean forwardKeyDown() { return false; }
        @Override public boolean jumpKeyDown() { return false; }
        @Override public void leftClick() { }
        @Override public void rightClick() { }
        @Override public int fps() { return 60; }
        @Override public long tickCount() { return 0L; }
        @Override public void chat(String text) { }
        @Override public void notify(String text) { }
        @Override public void sendChat(String text) { sent.add(text); }
    }
}
