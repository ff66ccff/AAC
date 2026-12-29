package dev.aac.game;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanillaBridgeLogicTest extends BridgeTestFixture {

    @Test
    void legacyItemNamesNormalizeAliasesAndPrefixes() throws Exception {
        Method normalize = VanillaBridge.class.getDeclaredMethod("normalizeItem", String.class);
        normalize.setAccessible(true);

        assertEquals("golden_apple", normalize.invoke(null, " MINECRAFT:ITEM.AppleGold "));
        assertEquals("ender_pearl", normalize.invoke(null, "tile.EnderPearl"));
        assertEquals("diamond_sword", normalize.invoke(null, " Diamond Sword "));
    }

    @Test
    void packetObservationsCapNewTypesButKeepKnownCountsAndDirections() throws Exception {
        Class<?> type = Class.forName("dev.aac.game.VanillaBridge$PacketObservations");
        Constructor<?> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        Object observations = constructor.newInstance();
        Method record = type.getDeclaredMethod("record", String.class, boolean.class);
        Method describe = type.getDeclaredMethod("describe");
        record.setAccessible(true);
        describe.setAccessible(true);

        record.invoke(observations, "packet.Type0", true);
        record.invoke(observations, "packet.Type0", true);
        for (int i = 1; i < 256; i++) {
            record.invoke(observations, "packet.Type" + i, true);
        }
        record.invoke(observations, "packet.NewSendType", true);
        record.invoke(observations, "packet.NewReceiveType", false);

        String text = (String) describe.invoke(observations);
        assertTrue(text.contains("send:packet.Type0=2"), text);
        assertTrue(text.contains("send:other=1"), text);
        assertTrue(text.contains("receive:other=1"), text);
    }
}
