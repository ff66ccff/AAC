package dev.aac.game;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CbBridgeChatTest {

    static final class FakeMc {
        FakePlayer player;
        Object world;
        Object screen;
    }

    static final class FakePlayer {
        String added;
        String sent;

        void addChatMessage(FakeText text) {
            added = text.text;
        }

        void sendChatMessage(String text) {
            sent = text;
        }
    }

    static final class FakeText {
        final String text;

        FakeText(String text) {
            this.text = text;
        }
    }

    @Test
    void chatAndNotifyUseLocalGuiAndSendChatUsesPlayerSend() throws Exception {
        CbBridge bridge = bridgeWithFakes();
        FakePlayer player = ((FakeMc) value(bridge, "minecraft")).player;

        bridge.chat("hello local");
        assertEquals("hello local", player.added);
        assertNull(player.sent);

        player.added = null;
        bridge.notify("hello notify");
        assertEquals("hello notify", player.added);
        assertNull(player.sent);

        bridge.sendChat("hello server");
        assertEquals("hello server", player.sent);
        assertEquals("hello notify", player.added);
    }

    @Test
    void chatAndSendAreSafeWithoutPlayerOrWorld() throws Exception {
        CbBridge bridge = bridgeWithFakes();
        FakeMc mc = (FakeMc) value(bridge, "minecraft");
        FakePlayer player = mc.player;

        mc.player = null;
        bridge.chat("no player");
        bridge.sendChat("no player");
        bridge.notify("no player");
        assertNull(player.added);
        assertNull(player.sent);

        mc.player = player;
        mc.world = null;
        bridge.chat("no world");
        bridge.sendChat("no world");
        assertNull(player.added);
        assertNull(player.sent);

        mc.world = new Object();
        bridge.chat(null);
        bridge.sendChat(null);
        assertNull(player.added);
        assertNull(player.sent);
    }

    @Test
    void chatWithoutBoundFallbackIsSafe() throws Exception {
        CbBridge bridge = new CbBridge();
        bridge.chat("missing");
        bridge.notify("missing");
        bridge.sendChat("missing");
    }

    @Test
    void chatNamesSelectPerBuild() {
        assertEquals(CbNames.CHAT_COMPONENT_2026_11_0, CbNames.V_2026_11_0.chatComponentClass());
        assertEquals(CbNames.CHAT_COMPONENT_2026_12_3, CbNames.V_2026_12_3.chatComponentClass());
        assertEquals(CbNames.CHAT_TEXT_2026_11_0, CbNames.V_2026_11_0.chatTextClass());
        assertEquals(CbNames.CHAT_TEXT_2026_12_3, CbNames.V_2026_12_3.chatTextClass());
        assertEquals(CbNames.METHOD_ADD_CHAT_MESSAGE_2026_11_0,
                CbNames.V_2026_11_0.methodAddChatMessage());
        assertEquals(CbNames.METHOD_ADD_CHAT_MESSAGE_2026_12_3,
                CbNames.V_2026_12_3.methodAddChatMessage());
    }

    private static CbBridge bridgeWithFakes() throws Exception {
        CbBridge bridge = new CbBridge();
        FakeMc mc = new FakeMc();
        mc.player = new FakePlayer();
        mc.world = new Object();
        set(bridge, "minecraft", mc);
        set(bridge, "fPlayer", FakeMc.class.getDeclaredField("player"));
        set(bridge, "fWorld", FakeMc.class.getDeclaredField("world"));
        set(bridge, "fScreen", FakeMc.class.getDeclaredField("screen"));
        set(bridge, "chatBound", true);
        Constructor<FakeText> ctor = FakeText.class.getDeclaredConstructor(String.class);
        ctor.setAccessible(true);
        set(bridge, "ctChatText", ctor);
        Method add = FakePlayer.class.getDeclaredMethod("addChatMessage", FakeText.class);
        add.setAccessible(true);
        set(bridge, "mAddChatMessage", add);
        Method send = FakePlayer.class.getDeclaredMethod("sendChatMessage", String.class);
        send.setAccessible(true);
        set(bridge, "mChatSend", send);
        return bridge;
    }

    private static Object value(Object target, String name) throws Exception {
        Field f = CbBridge.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = CbBridge.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
