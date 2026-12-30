package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.ChatFilterModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CbBridgeCensorTest extends BridgeTestFixture {

    @Test
    void censorRewritesPacketComponentAndHideStillCancels() throws Exception {
        ChatFilterModule filter = new ChatFilterModule();
        RootState.get().modules().register(filter);
        filter.setWordsText("bad,toxic");
        filter.setEnabled(true);

        CbBridge bridge = new CbBridge();
        set(bridge, "n", CbNames.V_2026_12_3);
        set(bridge, "fChatComponent", accessible(FakePacket.class.getDeclaredField("component")));
        set(bridge, "ctChatText", FakeText.class.getConstructor(String.class));
        set(bridge, "mChatUnformatted", accessible(FakeComponent.class.getDeclaredMethod("unformatted")));

        filter.setting("mode").setMode("CENSOR");
        FakePacket packet = new FakePacket("you are very bad and toxic");
        FakeComponent original = packet.component;
        assertFalse(bridge.filterReceivedChat(packet));
        assertNotNull(packet.component);
        assertTrue(packet.component instanceof FakeText);
        assertEquals("you are very *** and ***", packet.component.unformatted());
        assertFalse(original == packet.component);

        filter.setting("mode").setMode("HIDE");
        FakePacket hidden = new FakePacket("you are bad");
        FakeComponent hiddenComponent = hidden.component;
        assertTrue(bridge.filterReceivedChat(hidden));
        assertSame(hiddenComponent, hidden.component);
        assertEquals("you are bad", hidden.component.unformatted());

        filter.setting("mode").setMode("CENSOR");
        filter.setting("filter_own").setBool(false);
        FakePacket own = new FakePacket("you are bad");
        FakeComponent ownComponent = own.component;
        assertFalse(bridge.filterReceivedChat(own));
        assertSame(ownComponent, own.component);

        filter.setting("filter_own").setBool(true);
        FakePacket clean = new FakePacket("hello world");
        FakeComponent cleanComponent = clean.component;
        assertFalse(bridge.filterReceivedChat(clean));
        assertSame(cleanComponent, clean.component);
    }

    @Test
    void censorFallsBackToHideWhenPacketFieldCannotBeRewritten() throws Exception {
        ChatFilterModule filter = new ChatFilterModule();
        RootState.get().modules().register(filter);
        filter.setWordsText("bad");
        filter.setEnabled(true);
        filter.setting("mode").setMode("CENSOR");

        CbBridge bridge = new CbBridge();
        set(bridge, "n", CbNames.V_2026_12_3);
        set(bridge, "fChatComponent", accessible(FakeStringPacket.class.getDeclaredField("component")));
        set(bridge, "ctChatText", FakeText.class.getConstructor(String.class));

        FakeStringPacket packet = new FakeStringPacket("you are bad");
        assertTrue(bridge.filterReceivedChat(packet));
        assertEquals("you are bad", packet.component);
    }

    static class FakeComponent {
        final String text;

        FakeComponent(String text) {
            this.text = text;
        }

        public String unformatted() {
            return text;
        }
    }

    static final class FakeText extends FakeComponent {
        public FakeText(String text) {
            super(text);
        }
    }

    static final class FakePacket {
        public FakeComponent component;

        FakePacket(String text) {
            this.component = new FakeComponent(text);
        }
    }

    static final class FakeStringPacket {
        public String component;

        FakeStringPacket(String text) {
            this.component = text;
        }
    }

    private static Field accessible(Field field) {
        field.setAccessible(true);
        return field;
    }

    private static Method accessible(Method method) {
        method.setAccessible(true);
        return method;
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = CbBridge.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
