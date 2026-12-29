package dev.aac.game;

import dev.aac.agent.Hooks;
import dev.aac.core.RootState;
import dev.aac.core.modules.ChatFilterModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatReceiveHookTest extends BridgeTestFixture {
    private final RootState root = RootState.get();

    @BeforeEach
    void clearChatReceiveProperty() {
        System.getProperties().remove(Hooks.CHAT_RECEIVE_KEY);
    }

    @AfterEach
    void removeChatReceiveProperty() {
        System.getProperties().remove(Hooks.CHAT_RECEIVE_KEY);
    }

    @Test
    void adapterForwardingAndDefaultAreFailOpen() {
        Object packet = new Object();
        assertFalse(CoreBridge.filterReceivedChat(packet));
        assertFalse(CoreBridge.filterReceivedChat(null));

        CoreBridge.Adapter adapter = new CoreBridge.Adapter() {
            @Override public void install(Object minecraft) {}
            @Override public void tick(Object minecraft) {}
            @Override public boolean filterReceivedChat(Object value) {
                assertSame(packet, value);
                return true;
            }
        };
        CoreBridge.setAdapter(adapter);
        assertTrue(CoreBridge.filterReceivedChat(packet));
        assertFalse(CoreBridge.filterReceivedChat(null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void installPublishesChatReceiveFunctionAndPreservesExistingValue() throws Exception {
        CoreBridge.Adapter adapter = new CoreBridge.Adapter() {
            @Override public void install(Object minecraft) {}
            @Override public void tick(Object minecraft) {}
            @Override public boolean filterReceivedChat(Object packet) { return packet == SENTINEL; }
        };
        CoreBridge.setAdapter(adapter);
        CoreBridge.install(null);
        Object value = System.getProperties().get(Hooks.CHAT_RECEIVE_KEY);
        assertNotNull(value);
        assertTrue(value instanceof Function);
        assertTrue(((Function<Object, Boolean>) value).apply(SENTINEL));
        assertFalse(((Function<Object, Boolean>) value).apply(new Object()));

        Function<Object, Boolean> existing = packet -> Boolean.TRUE;
        System.getProperties().put(Hooks.CHAT_RECEIVE_KEY, existing);
        field(CoreBridge.class, "installed").setBoolean(null, false);
        CoreBridge.install(null);
        assertSame(existing, System.getProperties().get(Hooks.CHAT_RECEIVE_KEY));
    }

    @Test
    void vanillaFilterHandlesMissingModulesAndReflectionFailures() throws Exception {
        VanillaBridge bridge = bridge();
        assertFalse(bridge.filterReceivedChat(null));
        assertFalse(bridge.filterReceivedChat(new Object()));

        ChatFilterModule filter = new ChatFilterModule();
        root.modules().register(filter);
        filter.setEnabled(true);
        assertFalse(bridge.filterReceivedChat(new BrokenPacket()));
    }

    @Test
    void vanillaFilterHidesMatchingTextButLeavesCensorAndDisabledOwnFilteringOpen() throws Exception {
        VanillaBridge bridge = bridge();
        ChatFilterModule filter = new ChatFilterModule();
        root.modules().register(filter);
        filter.setWordsText("bad");
        filter.setEnabled(true);

        filter.setting("mode").setMode("HIDE");
        assertTrue(bridge.filterReceivedChat(new Packet(new Component("very bad message"))));
        assertFalse(bridge.filterReceivedChat(new Packet(new Component("clean message"))));

        filter.setting("mode").setMode("CENSOR");
        assertFalse(bridge.filterReceivedChat(new Packet(new Component("very bad message"))));

        filter.setting("mode").setMode("HIDE");
        filter.setting("filter_own").setBool(false);
        assertFalse(bridge.filterReceivedChat(new Packet(new Component("very bad message"))));
    }

    private static final Object SENTINEL = new Object();

    private static VanillaBridge bridge() throws Exception {
        VanillaBridge bridge = new VanillaBridge();
        BridgeTestFixture.field(VanillaBridge.class, "names").set(bridge,
                new NameResolver(NameResolver.Mode.NAMED, null));
        return bridge;
    }

    public static final class Packet {
        private final Object chatComponent;

        Packet(Object chatComponent) {
            this.chatComponent = chatComponent;
        }

        public Object getChatComponent() {
            return chatComponent;
        }
    }

    public static final class Component {
        private final String text;

        Component(String text) {
            this.text = text;
        }

        public String getUnformattedText() {
            return text;
        }
    }

    public static final class BrokenPacket {
        public Object getChatComponent() {
            throw new IllegalStateException("component unavailable");
        }
    }
}
