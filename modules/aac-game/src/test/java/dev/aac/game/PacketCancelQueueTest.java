package dev.aac.game;

import dev.aac.agent.Hooks;
import dev.aac.core.RootState;
import dev.aac.core.modules.BlinkModule;
import dev.aac.core.modules.FakeLagModule;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class PacketCancelQueueTest extends BridgeTestFixture {
    private static final long MS = 1_000_000L;
    private final NameResolver names = new NameResolver(NameResolver.Mode.NAMED, null);
    private final Client client = new Client();
    private final BlinkModule blink = new BlinkModule();
    private final FakeLagModule lag = new FakeLagModule();
    private long now;
    private final VanillaBridge bridge = new VanillaBridge(() -> now);

    private static class Client {
        final Object player = new Object();
        final Object world = new Object();
        final List<Integer> sent = new ArrayList<>();
        Client handler = this;
        boolean open = true;
        boolean failCheck;
        Runnable beforeSend;

        Client getNetHandler() { return handler; }
        Client getNetworkManager() { return this; }
        boolean isChannelOpen() {
            if (failCheck) throw new IllegalStateException();
            return open;
        }
        boolean sendPacket(String packet) { return true; }
        void sendPacket(Integer packet) {
            if (beforeSend != null) {
                Runnable action = beforeSend;
                beforeSend = null;
                action.run();
            }
            sent.add(packet);
        }
    }

    private void prepareNetwork() throws Exception {
        field(VanillaBridge.class, "minecraft").set(bridge, client);
        field(VanillaBridge.class, "fPlayer").set(bridge, field(Client.class, "player"));
        field(VanillaBridge.class, "fWorld").set(bridge, field(Client.class, "world"));
        field(VanillaBridge.class, "names").set(bridge, names);
        field(VanillaBridge.class, "network").set(bridge,
                new VanillaBridge.PacketAccess(names, Client.class, Integer.class));
        RootState.get().modules().register(blink);
        RootState.get().modules().register(lag);
        blink.setting("mode").setMode("STATIC");
        blink.setting("window").setNumber(100);
        lag.setting("mode").setMode("STATIC");
        lag.setting("delay").setNumber(50);
        bridge.tick(client);
    }

    @Test
    void packetAccessRequiresVoidSendAndAnOpenConnection() throws Exception {
        assertFalse(new VanillaBridge.PacketAccess(names, Client.class, String.class).available());
        assertFalse(new VanillaBridge.PacketAccess(names, Client.class, null).available());
        VanillaBridge.PacketAccess access = new VanillaBridge.PacketAccess(names, Client.class, Integer.class);
        assertTrue(access.available());
        client.handler = null;
        assertNull(access.current(client));
        Client connection = new Client();
        client.handler = connection;
        connection.open = false;
        assertNull(access.current(client));
        connection.open = true;
        assertSame(connection, access.current(client));
    }

    @Test
    void disabledModulesAllowNewPacketsEvenBeforeTheNextFlush() throws Exception {
        prepareNetwork();
        assertFalse(bridge.cancelPacketSend(1));
        blink.setEnabled(true);
        lag.setEnabled(true);
        assertTrue(bridge.cancelPacketSend(2));
        assertEquals(1, blink.pending());
        blink.setEnabled(false);
        lag.setEnabled(false);
        assertFalse(bridge.cancelPacketSend(3));
        assertTrue(client.sent.isEmpty());
        bridge.tick(client);
        bridge.tick(client);
        assertEquals(Collections.singletonList(2), client.sent);
    }

    @Test
    void lagAndBlinkShareCapacityAndOnlyOneSlotReopensAfterOneReplay() throws Exception {
        prepareNetwork();
        lag.setEnabled(true);
        assertTrue(bridge.cancelPacketSend(0));
        now++;
        for (int i = 1; i < 511; i++) assertTrue(bridge.cancelPacketSend(i));
        blink.setEnabled(true);
        assertTrue(bridge.cancelPacketSend(511));
        assertFalse(bridge.cancelPacketSend(-1));
        assertEquals(1, blink.pending());

        now = 50 * MS;
        bridge.tick(client);
        assertEquals(Collections.singletonList(0), client.sent);
        assertTrue(bridge.cancelPacketSend(512));
        assertFalse(bridge.cancelPacketSend(-2));
        assertEquals(2, blink.pending());

        now++;
        bridge.tick(client);
        assertEquals(IntStream.range(0, 511).boxed().collect(Collectors.toList()), client.sent);
        blink.setEnabled(false);
        lag.setEnabled(false);
        bridge.tick(client);
        assertEquals(IntStream.rangeClosed(0, 512).boxed().collect(Collectors.toList()), client.sent);
    }

    @Test
    void repeatedPacketInstanceKeepsSeparateDeadlinesAcrossClockWraparound() throws Exception {
        prepareNetwork();
        lag.setEnabled(true);
        Integer packet = 1234;
        now = Long.MAX_VALUE - 25 * MS;
        assertTrue(bridge.cancelPacketSend(packet));
        now += 10 * MS;
        assertTrue(bridge.cancelPacketSend(packet));
        // Both deadlines have wrapped, but the clock is still positive.
        bridge.tick(client);
        assertTrue(client.sent.isEmpty());

        now += 40 * MS - 1;
        bridge.tick(client);
        assertTrue(client.sent.isEmpty());
        now++;
        bridge.tick(client);
        assertEquals(1, client.sent.size());
        assertSame(packet, client.sent.get(0));

        now += 10 * MS - 1;
        bridge.tick(client);
        assertEquals(1, client.sent.size());
        now++;
        bridge.tick(client);
        assertEquals(2, client.sent.size());
        assertSame(packet, client.sent.get(1));
    }

    @Test
    void replayAllowsNestedPacketDecisionAndPreventsNestedTickFromSendingTheTail() throws Exception {
        prepareNetwork();
        CoreBridge.install(null);
        CoreBridge.setAdapter(bridge);
        blink.setEnabled(true);
        lag.setEnabled(true);
        assertTrue(Hooks.packetCancel(1));
        assertTrue(Hooks.packetCancel(2));
        List<Boolean> decisions = new ArrayList<>();
        client.beforeSend = () -> {
            decisions.add(Hooks.packetCancel(3));
            bridge.tick(client);
            decisions.add(Hooks.packetCancel(3));
        };
        now = 100 * MS + 1;
        bridge.tick(client);
        assertEquals(Arrays.asList(false, false), decisions);
        assertEquals(Arrays.asList(1, 2), client.sent);
        assertEquals(0, blink.pending());
        assertTrue(Hooks.packetCancel(3));
        now += 100 * MS + 1;
        bridge.tick(client);
        assertEquals(Arrays.asList(1, 2, 3), client.sent);
    }

    @Test
    void errorCheckingConnectionAtEnqueueCannotReplayStalePacketsLater() throws Exception {
        prepareNetwork();
        blink.setEnabled(true);
        lag.setEnabled(true);
        assertTrue(bridge.cancelPacketSend(1));
        client.failCheck = true;
        assertFalse(bridge.cancelPacketSend(2));
        assertEquals(0, blink.pending());
        client.failCheck = false;
        assertTrue(bridge.cancelPacketSend(3));
        now = 101 * MS;
        bridge.tick(client);
        assertEquals(Collections.singletonList(3), client.sent);
    }

    @Test
    void panicDropsQueuedPacketsInsteadOfFlushingThemOnNextTick() throws Exception {
        prepareNetwork();
        RootState.get().setGameApi(bridge);
        blink.setEnabled(true);
        lag.setEnabled(true);
        assertTrue(bridge.cancelPacketSend(1));
        RootState.get().disableAllModules();
        assertEquals(0, blink.pending());
        now = 101 * MS;
        bridge.tick(client);
        assertTrue(client.sent.isEmpty());
        assertFalse(bridge.cancelPacketSend(2));
    }

    private static class DefaultAdapter implements CoreBridge.Adapter {
        public void install(Object minecraft) {}
        public void tick(Object minecraft) {}
    }

    @Test
    void coreForwardsEachNonNullDecisionOnceAndDefaultsToAllow() {
        Object first = new Object(), second = new Object();
        assertFalse(CoreBridge.cancelPacketSend(first));
        CoreBridge.setAdapter(new DefaultAdapter());
        assertFalse(CoreBridge.cancelPacketSend(first));

        List<Object> calls = new ArrayList<>();
        CoreBridge.setAdapter(new DefaultAdapter() {
            @Override public boolean cancelPacketSend(Object packet) {
                calls.add(packet);
                return packet == first;
            }
        });
        assertTrue(CoreBridge.cancelPacketSend(first));
        assertFalse(CoreBridge.cancelPacketSend(null));
        assertFalse(CoreBridge.cancelPacketSend(second));
        CoreBridge.setAdapter(null);
        assertFalse(CoreBridge.cancelPacketSend(first));
        assertEquals(Arrays.asList(first, second), calls);
    }
}
