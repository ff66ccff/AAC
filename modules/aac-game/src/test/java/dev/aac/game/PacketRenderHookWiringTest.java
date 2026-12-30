package dev.aac.game;

import dev.aac.agent.Hooks;
import dev.aac.core.RootState;
import dev.aac.core.modules.BlinkModule;
import dev.aac.core.modules.ChamsModule;
import dev.aac.core.modules.FakeLagModule;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.ModuleManager;
import dev.aac.mapping.Mappings;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Array;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class PacketRenderHookWiringTest extends BridgeTestFixture {
    private final ModuleManager modules = RootState.get().modules();
    private long now;
    private final VanillaBridge bridge = new VanillaBridge(() -> now);

    private <T extends AacModule> T enable(T module) {
        modules.register(module);
        module.setEnabled(true);
        return module;
    }

    static class Recorder implements CoreBridge.Adapter {
        Object sent, received, returned;
        int calls;
        boolean fail;
        public void install(Object minecraft) {}
        public void tick(Object minecraft) {}
        public void onPacketSend(Object packet) { sent = packet; record(); }
        public void onPacketReceive(Object packet) { received = packet; record(); }
        public void onRenderEntityReturn(Object entity) { returned = entity; record(); }

        private void record() {
            calls++;
            if (fail) throw new AssertionError("adapter failure");
        }
    }

    @Test
    void runtimeForwardsIdentityAndContainsAdapterErrors() {
        Recorder recorder = new Recorder();
        CoreBridge.setAdapter(recorder);
        GameRuntime runtime = GameRuntime.get();
        Object sent = new Object(), received = new Object(), entity = new Object();
        recorder.fail = true;
        runtime.accept("packetSend", sent);
        runtime.accept("packetReceive", received);
        runtime.accept("renderEntityReturn", entity);
        assertSame(sent, recorder.sent);
        assertSame(received, recorder.received);
        assertSame(entity, recorder.returned);
        assertEquals(3, recorder.calls);
    }

    @Test
    void nullsUnknownNamesAndAbsentAdapterAreIgnored() {
        Recorder recorder = new Recorder();
        GameRuntime runtime = GameRuntime.get();
        for (String name : new String[]{"packetSend", "packetReceive", "renderEntityReturn", null, "unknown"}) {
            CoreBridge.setAdapter(null);
            runtime.accept(name, new Object());
            CoreBridge.setAdapter(recorder);
            runtime.accept(name, null);
        }
        runtime.accept(null, new Object());
        runtime.accept("unknown", new Object());
        assertEquals(0, recorder.calls);
    }

    @Test
    void agentUsesIndependentBiConsumersAndCurrentAdapter() {
        Recorder first = new Recorder(), second = new Recorder();
        CoreBridge.setAdapter(first);
        CoreBridge.install(new Object());
        assertTrue(System.getProperties().get(Hooks.PACKET_SEND_KEY) instanceof BiConsumer);
        assertTrue(System.getProperties().get(Hooks.PACKET_RECEIVE_KEY) instanceof BiConsumer);
        assertNull(System.getProperties().get(Hooks.RUNTIME_KEY));
        Object packet = new Object(), chat = new Object(), entity = new Object();
        Hooks.packetSend(packet);
        assertSame(packet, first.sent);
        CoreBridge.setAdapter(second);
        Hooks.packetReceive(chat);
        Hooks.packetSend(packet);
        GameRuntime.get();
        Hooks.renderEntityReturn(entity);
        assertSame(chat, second.received);
        assertSame(packet, second.sent);
        assertSame(entity, second.returned);
        assertEquals(1, first.calls);
        assertEquals(3, second.calls);
    }

    @Test
    void packetDecisionUsesCurrentAdapterAndDefaultsToAllow() {
        Object packet = new Object();
        assertFalse(CoreBridge.cancelPacketSend(packet));
        CoreBridge.setAdapter(new Recorder());
        CoreBridge.install(new Object());
        assertTrue(System.getProperties().get("aac.packetCancel") instanceof Function);
        assertFalse(CoreBridge.cancelPacketSend(packet));
        assertFalse(Hooks.packetCancel(packet));
        CoreBridge.setAdapter(new Recorder() {
            @Override public boolean cancelPacketSend(Object value) {
                if (value != packet) throw new AssertionError("failed decision");
                return true;
            }
        });
        assertTrue(CoreBridge.cancelPacketSend(packet));
        assertTrue(Hooks.packetCancel(packet));
        assertFalse(CoreBridge.cancelPacketSend(new Object()));
        assertFalse(CoreBridge.cancelPacketSend(null));
        CoreBridge.setAdapter(null);
        assertFalse(Hooks.packetCancel(packet));
    }

    @Test
    @SuppressWarnings("unchecked")
    void installedListenersRejectWrongNamesAndKeepDecisionsSeparate() {
        List<Object> decisions = new ArrayList<>();
        Recorder recorder = new Recorder() {
            @Override public boolean cancelPacketSend(Object value) {
                decisions.add(value);
                if (decisions.size() == 1) throw new IllegalStateException("decision failed");
                return true;
            }
        };
        CoreBridge.setAdapter(recorder);
        CoreBridge.install(null);
        BiConsumer<Object, Object> send = (BiConsumer<Object, Object>) System.getProperties().get(Hooks.PACKET_SEND_KEY);
        BiConsumer<Object, Object> receive = (BiConsumer<Object, Object>) System.getProperties().get(Hooks.PACKET_RECEIVE_KEY);
        Object packet = new Object();
        send.accept("packetReceive", packet);
        receive.accept("packetSend", packet);
        send.accept(null, packet);
        receive.accept("packetReceive", null);
        assertEquals(0, recorder.calls);
        Hooks.packetSend(packet);
        Hooks.packetReceive(packet);
        assertTrue(decisions.isEmpty());
        assertFalse(Hooks.packetCancel(null));
        assertTrue(decisions.isEmpty());
        assertFalse(Hooks.packetCancel(packet));
        assertTrue(Hooks.packetCancel(packet));
        assertEquals(Arrays.asList(packet, packet), decisions);
        assertEquals(2, recorder.calls);
    }

    @Test
    void cheatBreakerSkipsNetworkProperties() throws Exception {
        CoreBridge.setAdapter(new Recorder());
        CoreBridge.install(Class.forName("IlIIIlIlIllIllIllIIllIlIl").getDeclaredConstructor().newInstance());
        assertNull(System.getProperties().get(Hooks.PACKET_CANCEL_KEY));
        assertNull(System.getProperties().get(Hooks.PACKET_SEND_KEY));
        assertNull(System.getProperties().get(Hooks.PACKET_RECEIVE_KEY));
        assertNull(System.getProperties().get(Hooks.BLOCK_CANCEL_KEY));
        assertTrue(System.getProperties().get(Hooks.CHAT_KEY) instanceof Function);
    }

    @Test
    void installPreservesExistingNetworkListener() {
        BiConsumer<Object, Object> existing = (name, packet) -> {};
        Function<Object, Boolean> decision = packet -> true;
        System.getProperties().put(Hooks.PACKET_CANCEL_KEY, decision);
        System.getProperties().put(Hooks.PACKET_SEND_KEY, existing);
        CoreBridge.setAdapter(new Recorder());
        CoreBridge.install(new Object());
        assertSame(existing, System.getProperties().get(Hooks.PACKET_SEND_KEY));
        assertSame(decision, System.getProperties().get(Hooks.PACKET_CANCEL_KEY));
        assertTrue(System.getProperties().get(Hooks.PACKET_RECEIVE_KEY) instanceof BiConsumer);
    }

    private static class Client {
        Object world = new Object();
        Object player = new Object();
        Manager manager = new Manager();
        Client getNetHandler() { return this; }
        Manager getNetworkManager() { return manager; }
    }

    private static class Manager {
        boolean open = true;
        boolean failOpenCheck;
        boolean closeOnSend;
        Runnable beforeSend;
        Integer failOn;
        int calls;
        final List<Integer> sent = new ArrayList<>();
        boolean isChannelOpen() {
            if (failOpenCheck) throw new IllegalStateException("connection unavailable");
            return open;
        }
        void sendPacket(Integer packet) {
            calls++;
            if (beforeSend != null) {
                Runnable callback = beforeSend;
                beforeSend = null;
                callback.run();
            }
            Hooks.packetSend(packet);
            if (Hooks.packetCancel(packet)) return;
            if (packet.equals(failOn)) throw new IllegalStateException("send failed");
            sent.add(packet);
            if (closeOnSend) open = false;
        }
    }

    private static class ObfuscatedClient {
        final ObfuscatedManager connection = new ObfuscatedManager();
        ObfuscatedClient u() { return this; }
        ObfuscatedManager a() { return connection; }
    }

    private static class ObfuscatedManager {
        Object sent;
        boolean g() { return true; }
        void a(Integer packet) { sent = packet; }
        void a(Integer packet, Object listener) { throw new AssertionError("wrong overload"); }
    }

    private static class SrgClient {
        final SrgManager connection = new SrgManager();
        SrgClient func_147114_u() { return this; }
        SrgManager func_147298_b() { return connection; }
    }

    private static class SrgManager {
        Object sent;
        boolean func_150724_d() { return true; }
        void func_179290_a(Integer packet) { sent = packet; }
    }

    @Test
    void replayResolvesObfuscatedAndSrgMembersUsingThePacketParameterType() throws Exception {
        Integer packet = 1234;
        ObfuscatedClient obf = new ObfuscatedClient();
        VanillaBridge.PacketAccess vanilla = new VanillaBridge.PacketAccess(
                new NameResolver(NameResolver.Mode.OBF, Mappings.forObf("1.8.9")), obf.getClass(), Integer.class);
        assertTrue(vanilla.available());
        vanilla.send.invoke(vanilla.current(obf), packet);
        assertSame(packet, obf.connection.sent);

        SrgClient srg = new SrgClient();
        VanillaBridge.PacketAccess forge = new VanillaBridge.PacketAccess(
                new NameResolver(NameResolver.Mode.SRG, Mappings.forSrg("1.8.9")), srg.getClass(), Integer.class);
        assertTrue(forge.available());
        forge.send.invoke(forge.current(srg), packet);
        assertSame(packet, srg.connection.sent);
    }

    private Client prepareNetwork() throws Exception {
        CoreBridge.setAdapter(new Recorder());
        CoreBridge.install(new Object());
        CoreBridge.setAdapter(bridge);
        Client client = new Client();
        field(VanillaBridge.class, "minecraft").set(bridge, client);
        field(VanillaBridge.class, "fPlayer").set(bridge, field(Client.class, "player"));
        field(VanillaBridge.class, "fWorld").set(bridge, field(Client.class, "world"));
        NameResolver names = new NameResolver(NameResolver.Mode.NAMED, null);
        field(VanillaBridge.class, "names").set(bridge, names);
        field(VanillaBridge.class, "network").set(bridge,
                new VanillaBridge.PacketAccess(names, Client.class, Integer.class));
        bridge.tick(client);
        return client;
    }

    @Test
    void tickReleasesInOrderAfterBothBlinkAndLagWithoutDoubleCountingDecisions() throws Exception {
        Client client = prepareNetwork();
        BlinkModule blink = enable(new BlinkModule());
        blink.setting("mode").setMode("STATIC");
        blink.setting("max_packets").setNumber(1);
        FakeLagModule lag = enable(new FakeLagModule());
        lag.setting("mode").setMode("STATIC");
        bridge.onPacketReceive("chat");
        Integer first = 1000, second = 2000;
        client.manager.sendPacket(first);
        client.manager.sendPacket(second);
        assertEquals(2, blink.pending());
        assertTrue(client.manager.sent.isEmpty());
        bridge.tick(client);
        assertEquals(1, blink.pending());
        String stats = bridge.describe();
        assertTrue(stats.contains("send:java.lang.Integer=2"), stats);
        assertTrue(stats.contains("receive:java.lang.String=1"), stats);
        assertTrue(stats.contains("blinkDue=1"), stats);
        assertTrue(stats.contains("lagDecisions=2 lastLagMillis=300"), stats);
        now = 299_999_999L;
        bridge.tick(client);
        assertTrue(client.manager.sent.isEmpty());
        now++;
        bridge.tick(client);
        assertEquals(Collections.singletonList(first), client.manager.sent);
        assertSame(first, client.manager.sent.get(0));
        now = 1_500_000_000L;
        bridge.tick(client);
        assertEquals(1, blink.pending());
        now++;
        bridge.tick(client);
        assertEquals(0, blink.pending());
        assertEquals(Arrays.asList(first, second), client.manager.sent);
        assertSame(second, client.manager.sent.get(1));
        assertTrue(bridge.describe().contains("blinkDue=2 lagDecisions=2"));
        assertTrue(bridge.describe().contains("send:java.lang.Integer=4"));
    }

    @Test
    void fakeLagHonorsCombatChanceAndSamplesDelayOnlyOnce() throws Exception {
        Client client = prepareNetwork();
        assertFalse(bridge.cancelPacketSend(1));
        FakeLagModule lag = enable(new FakeLagModule());
        lag.setting("mode").setMode("STATIC");
        lag.setting("only_while_combat").setBool(true);
        assertFalse(bridge.cancelPacketSend(1));
        lag.setting("only_while_combat").setBool(false);
        lag.setting("chance").setNumber(0);
        assertFalse(bridge.cancelPacketSend(1));
        lag.setting("chance").setNumber(100);
        assertTrue(bridge.cancelPacketSend(1));
        lag.setting("delay").setNumber(50);
        assertTrue(bridge.cancelPacketSend(2));
        now = 50_000_000L;
        bridge.tick(client);
        assertTrue(client.manager.sent.isEmpty());
        now = 300_000_000L;
        bridge.tick(client);
        assertEquals(Arrays.asList(1, 2), client.manager.sent);
        assertTrue(bridge.cancelPacketSend(3));
        lag.setEnabled(false);
        bridge.tick(client);
        assertEquals(Arrays.asList(1, 2, 3), client.manager.sent);
    }

    @Test
    void fullQueueAllowsOverflowAndDisableReleasesAcceptedPacketsOnce() throws Exception {
        Client client = prepareNetwork();
        BlinkModule blink = enable(new BlinkModule());
        for (int i = 0; i < 512; i++) assertTrue(bridge.cancelPacketSend(i));
        assertFalse(bridge.cancelPacketSend(512));
        assertEquals(512, blink.pending());
        blink.setEnabled(false);
        bridge.tick(client);
        bridge.tick(client);
        assertEquals(512, client.manager.sent.size());
        for (int i = 0; i < 512; i++) assertEquals(i, client.manager.sent.get(i).intValue());
    }

    @Test
    void fakeLagOverflowPassesThroughAndCapacityReturnsAtTheDeadline() throws Exception {
        Client client = prepareNetwork();
        FakeLagModule lag = enable(new FakeLagModule());
        lag.setting("mode").setMode("STATIC");
        lag.setting("delay").setNumber(50);
        for (int i = 0; i <= 512; i++) client.manager.sendPacket(i);
        assertEquals(Collections.singletonList(512), client.manager.sent);
        assertTrue(bridge.describe().contains("lagDecisions=512 "));

        now = 49_999_999L;
        bridge.tick(client);
        assertEquals(Collections.singletonList(512), client.manager.sent);
        now++;
        bridge.tick(client);
        assertEquals(513, client.manager.sent.size());
        for (int i = 0; i < 512; i++) assertEquals(i, client.manager.sent.get(i + 1).intValue());
        assertTrue(Hooks.packetCancel(513));
        now += 50_000_000L;
        bridge.tick(client);
        assertEquals(514, client.manager.sent.size());
        assertEquals(513, client.manager.sent.get(513).intValue());
        assertTrue(bridge.describe().contains("lagDecisions=513 "));
    }

    @Test
    void blinkRestartBetweenTicksReleasesOnlyOldHoldsAtTheSameTimestamp() throws Exception {
        Client client = prepareNetwork();
        FakeLagModule lag = enable(new FakeLagModule());
        lag.setting("mode").setMode("STATIC");
        lag.setting("delay").setNumber(50);
        assertTrue(Hooks.packetCancel(1)); // Lag only, ahead of both Blink entries.
        BlinkModule blink = enable(new BlinkModule());
        blink.setting("mode").setMode("STATIC");
        blink.setting("window").setNumber(100);
        assertTrue(Hooks.packetCancel(2));
        blink.setEnabled(false);
        blink.setEnabled(true);
        assertTrue(Hooks.packetCancel(3));
        now = 50_000_000L;
        bridge.tick(client);
        assertEquals(Arrays.asList(1, 2), client.manager.sent);
        assertEquals(1, blink.pending());
        now = 100_000_000L;
        bridge.tick(client);
        assertEquals(Arrays.asList(1, 2), client.manager.sent);
        now++;
        bridge.tick(client);
        assertEquals(Arrays.asList(1, 2, 3), client.manager.sent);
        assertEquals(0, blink.pending());
    }

    @Test
    void reentrantTickDuringReplayCannotDrainTheTailOrRequeueTheHead() throws Exception {
        Client client = prepareNetwork();
        FakeLagModule lag = enable(new FakeLagModule());
        lag.setting("mode").setMode("STATIC");
        assertTrue(Hooks.packetCancel(1));
        assertTrue(Hooks.packetCancel(2));
        List<Integer> duringReplay = new ArrayList<>();
        client.manager.beforeSend = () -> {
            bridge.tick(client);
            duringReplay.add(client.manager.calls);
        };
        now = 300_000_000L;
        bridge.tick(client);
        assertEquals(Collections.singletonList(1), duringReplay);
        assertEquals(Arrays.asList(1, 2), client.manager.sent);
        assertEquals(2, client.manager.calls);
        assertTrue(bridge.describe().contains("delayedPackets=0"));
        assertTrue(Hooks.packetCancel(3));
    }

    @Test
    void failedConnectionCheckClearsBothQueuesAndAllowsFreshTraffic() throws Exception {
        Client client = prepareNetwork();
        BlinkModule blink = enable(new BlinkModule());
        assertFalse(bridge.cancelPacketSend(null));
        assertFalse(Hooks.packetCancel(null));
        assertEquals(0, blink.pending());
        assertTrue(Hooks.packetCancel(1));
        client.manager.failOpenCheck = true;
        assertFalse(Hooks.packetCancel(2));
        bridge.tick(client);
        assertEquals(0, blink.pending());
        client.manager.failOpenCheck = false;
        assertTrue(Hooks.packetCancel(3));
        blink.setEnabled(false);
        bridge.tick(client);
        assertEquals(Collections.singletonList(3), client.manager.sent);
    }

    @Test
    void failedReplayDoesNotRetryOrLeaveFlushingSet() throws Exception {
        Client client = prepareNetwork();
        BlinkModule blink = enable(new BlinkModule());
        blink.setting("mode").setMode("STATIC");
        client.manager.failOn = 1;
        assertTrue(bridge.cancelPacketSend(1));
        assertTrue(bridge.cancelPacketSend(2));
        now = 2_000_000_000L;
        bridge.tick(client);
        bridge.tick(client);
        assertEquals(2, client.manager.calls);
        assertEquals(Collections.singletonList(2), client.manager.sent);
        assertTrue(bridge.cancelPacketSend(3));
        assertEquals(1, blink.pending());
    }

    @Test
    void connectionClosingDuringFlushDiscardsRemainder() throws Exception {
        Client client = prepareNetwork();
        BlinkModule blink = enable(new BlinkModule());
        client.manager.closeOnSend = true;
        assertTrue(bridge.cancelPacketSend(1));
        assertTrue(bridge.cancelPacketSend(2));
        blink.setEnabled(false);
        bridge.tick(client);
        client.manager.open = true;
        bridge.tick(client);
        assertEquals(Collections.singletonList(1), client.manager.sent);
        assertEquals(1, client.manager.calls);
    }

    @Test
    void missingSendBindingLeavesOriginalSendAndModelAlone() throws Exception {
        Client client = prepareNetwork();
        BlinkModule blink = enable(new BlinkModule());
        NameResolver names = new NameResolver(NameResolver.Mode.NAMED, null);
        field(VanillaBridge.class, "network").set(bridge,
                new VanillaBridge.PacketAccess(names, Client.class, String.class));
        client.manager.sendPacket(1);
        assertEquals(Collections.singletonList(1), client.manager.sent);
        assertEquals(0, blink.pending());
    }

    @Test
    void disablingLagWhileBlinkHoldsPacketRemovesThatDelayPermanently() throws Exception {
        Client client = prepareNetwork();
        BlinkModule blink = enable(new BlinkModule());
        blink.setting("mode").setMode("STATIC");
        blink.setting("window").setNumber(100);
        FakeLagModule lag = enable(new FakeLagModule());
        lag.setting("mode").setMode("STATIC");
        assertTrue(bridge.cancelPacketSend(1));
        lag.setEnabled(false);
        bridge.tick(client);
        assertTrue(client.manager.sent.isEmpty());
        lag.setEnabled(true);
        now = 100_000_001L;
        bridge.tick(client);
        assertEquals(Collections.singletonList(1), client.manager.sent);
    }

    @Test
    void onlyLiveClientConnectionCanDelayAndStalePacketsNeverCrossSessions() throws Exception {
        Client client = prepareNetwork();
        BlinkModule blink = enable(new BlinkModule());
        assertFalse(CompletableFuture.supplyAsync(() -> bridge.cancelPacketSend(1)).get());
        assertFalse(bridge.cancelPacketSend("wrong packet type"));
        assertTrue(bridge.cancelPacketSend(1));
        client.world = new Object();
        bridge.tick(client);
        assertEquals(0, blink.pending());
        assertTrue(bridge.cancelPacketSend(2));
        Manager old = client.manager;
        client.manager = new Manager();
        now = 6_000_000_000L;
        bridge.tick(client);
        assertTrue(old.sent.isEmpty());
        assertTrue(client.manager.sent.isEmpty());
        assertEquals(0, blink.pending());
        assertTrue(bridge.cancelPacketSend(3));
        client.manager.open = false;
        bridge.tick(client);
        assertEquals(0, blink.pending());
        assertFalse(bridge.cancelPacketSend(4));
        client.manager = null;
        assertFalse(bridge.cancelPacketSend(5));
        client.manager = new Manager();
        client.world = null;
        assertFalse(bridge.cancelPacketSend(6));
        assertEquals(0, blink.pending());
    }

    @Test
    void packetTypeLimitKeepsKnownCountersAndGroupsNewTypesByDirection() {
        // Each array rank gives a distinct class without allocating any elements.
        for (int rank = 1; rank <= 128; rank++) {
            Object packet = Array.newInstance(byte.class, new int[rank]);
            bridge.onPacketSend(packet);
            bridge.onPacketReceive(packet);
        }
        bridge.onPacketSend(new byte[0]);
        bridge.onPacketSend("overflow");
        bridge.onPacketSend(42);
        bridge.onPacketReceive("overflow");
        String stats = bridge.describe();
        assertTrue(stats.contains("send:[B=2"), stats);
        assertTrue(stats.contains("receive:[B=1"), stats);
        assertTrue(stats.contains("send:other=2"), stats);
        assertTrue(stats.contains("receive:other=1"), stats);
        assertFalse(stats.contains("java.lang.String"), stats);
    }

    @Test
    void notificationsCountAcrossThreadsWithoutQueueingPackets() {
        bridge.onPacketSend(null);
        bridge.onPacketReceive(null);
        IntStream.range(0, 1024).parallel().forEach(i -> {
            bridge.onPacketSend(i);
            bridge.onPacketReceive(i);
        });
        String stats = bridge.describe();
        assertTrue(stats.contains("send:java.lang.Integer=1024"), stats);
        assertTrue(stats.contains("receive:java.lang.Integer=1024"), stats);
        assertTrue(stats.contains("delayedPackets=0"), stats);
    }

    public static class FakeGl {
        static float[] color;
        static boolean texture, failColor, failFrontRestore;
        static int front, back;
        static float lineWidth = 1.0f;

        public static void glGetFloat(int key, FloatBuffer out) {
            if (key == 0x0B21) {
                out.put(0, lineWidth);
                return;
            }
            for (int i = 0; i < 4; i++) out.put(i, color[i]);
        }
        public static void glLineWidth(float width) {
            lineWidth = width;
        }
        public static void glGetInteger(int key, IntBuffer out) {
            out.put(0, front);
            out.put(1, back);
        }
        public static boolean glIsEnabled(int key) { return texture; }
        public static void glEnable(int key) { texture = true; }
        public static void glDisable(int key) { texture = false; }
        public static void glPolygonMode(int face, int mode) {
            if (face == 0x0404 && failFrontRestore) {
                failFrontRestore = false;
                throw new IllegalStateException("cannot restore front mode");
            }
            if (face == 0x0404 || face == 0x0408) front = mode;
            if (face == 0x0405 || face == 0x0408) back = mode;
        }
        public static void glColor4f(float r, float g, float b, float a) {
            if (failColor) {
                failColor = false;
                throw new IllegalStateException("no context");
            }
            color = new float[]{r, g, b, a};
        }
    }

    private static final float[] ORIGINAL = {0.2f, 0.4f, 0.6f, 0.8f};

    @SuppressWarnings("unchecked")
    private ChamsModule prepareChams() throws Exception {
        FakeGl.color = ORIGINAL.clone();
        FakeGl.texture = true;
        FakeGl.failColor = false;
        FakeGl.failFrontRestore = false;
        FakeGl.front = 0x1B00;
        FakeGl.back = 0x1B01;
        field(VanillaBridge.class, "names").set(bridge, new NameResolver(NameResolver.Mode.NAMED, null));
        field(VanillaBridge.class, "chamsPlayer").set(bridge, String.class);
        field(VanillaBridge.class, "chamsPlayerBound").setBoolean(bridge, true);
        ThreadLocal<VanillaBridge.ChamsPass> pass =
                (ThreadLocal<VanillaBridge.ChamsPass>) field(VanillaBridge.class, "chamsPass").get(bridge);
        pass.set(new VanillaBridge.ChamsPass(FakeGl.class, bridge));
        return enable(new ChamsModule());
    }

    private static void assertRestored() {
        assertArrayEquals(ORIGINAL, FakeGl.color);
        assertTrue(FakeGl.texture);
        assertEquals(0x1B00, FakeGl.front);
        assertEquals(0x1B01, FakeGl.back);
    }

    @Test
    void chamsFiltersAndRestoresNestedCallsIndependentlyOfCollectionAndToggle() throws Exception {
        ChamsModule module = prepareChams();
        Object player = new String("player"), other = new Object();
        bridge.onRenderEntity(other);
        assertRestored();
        bridge.onRenderEntityReturn(other);
        module.setting("opacity").setNumber(0.5);
        bridge.onRenderEntity(player);
        float[] flat = {0, 1, 1, 128 / 255f};
        assertArrayEquals(flat, FakeGl.color);
        assertFalse(FakeGl.texture);
        assertEquals(0x1B02, FakeGl.front);
        module.setting("mode").setMode("TEXTURED");
        module.setting("visible_color").setColor(0xFFFF0000);
        bridge.onRenderEntity(player);
        assertTrue(FakeGl.texture);
        assertEquals(1f, FakeGl.color[0]);
        module.setEnabled(false);
        bridge.onRenderEntity(player);
        bridge.onRenderEntityReturn(player);
        assertTrue(FakeGl.texture);
        bridge.onRenderEntityReturn(player);
        assertArrayEquals(flat, FakeGl.color);
        assertFalse(FakeGl.texture);
        bridge.onRenderEntityReturn(new String("player"));
        assertFalse(FakeGl.texture);
        bridge.onRenderEntityReturn(player);
        assertRestored();
        assertEquals(2, bridge.renderedEntitiesSnapshot().size());
    }

    @Test
    void wireframeRestoresOnReturnAndAtHudAfterMissingReturn() throws Exception {
        ChamsModule module = prepareChams();
        module.setting("players_only").setBool(false);
        module.setting("mode").setMode("WIREFRAME");
        Object entity = new Object();
        bridge.onRenderEntity(entity);
        assertEquals(0x1B01, FakeGl.front);
        assertFalse(FakeGl.texture);
        bridge.onRenderEntityReturn(entity);
        assertRestored();
        bridge.onRenderEntity(entity);
        bridge.renderOverlay(null);
        assertRestored();
    }

    @Test
    void collectionAndNestingLimitsDoNotLoseTheOuterFrame() throws Exception {
        prepareChams();
        for (int i = 0; i < 128; i++) {
            Object entity = new Object();
            bridge.onRenderEntity(entity);
            bridge.onRenderEntityReturn(entity);
        }
        Object player = "player";
        for (int i = 0; i < 32; i++) bridge.onRenderEntity(player);
        assertEquals(128, bridge.renderedEntitiesSnapshot().size());
        for (int i = 0; i < 31; i++) {
            bridge.onRenderEntityReturn(player);
            assertFalse(FakeGl.texture);
        }
        bridge.onRenderEntityReturn(player);
        assertRestored();
    }

    @Test
    void outerReturnUnwindsMissingInnerReturnAndIgnoresLateCallbacks() throws Exception {
        ChamsModule module = prepareChams();
        FakeGl.texture = false;
        Object outer = "outer", inner = "inner";
        bridge.onRenderEntity(outer);
        module.setting("mode").setMode("TEXTURED");
        module.setting("visible_color").setColor(0xFFFF0000);
        bridge.onRenderEntity(inner);
        bridge.onRenderEntityReturn(null);
        assertTrue(FakeGl.texture);
        assertArrayEquals(new float[]{1, 0, 0, 1}, FakeGl.color);
        bridge.onRenderEntityReturn(outer);
        assertFalse(FakeGl.texture);
        assertArrayEquals(ORIGINAL, FakeGl.color);
        assertEquals(0x1B00, FakeGl.front);
        assertEquals(0x1B01, FakeGl.back);

        bridge.onRenderEntity(outer);
        bridge.onRenderEntityReturn(inner);
        assertTrue(FakeGl.texture);
        bridge.onRenderEntityReturn(outer);
        assertFalse(FakeGl.texture);
    }

    @Test
    void failedPolygonRestoreStillRestoresTextureAndColorAndStopsFurtherPasses() throws Exception {
        prepareChams();
        bridge.onRenderEntity("player");
        assertFalse(FakeGl.texture);
        FakeGl.failFrontRestore = true;
        bridge.onRenderEntityReturn("player");
        assertFalse(FakeGl.failFrontRestore);
        assertTrue(FakeGl.texture);
        assertArrayEquals(ORIGINAL, FakeGl.color);
        bridge.onRenderEntity("next");
        assertTrue(FakeGl.texture);
        assertArrayEquals(ORIGINAL, FakeGl.color);
        assertEquals(Arrays.asList("player", "next"), bridge.renderedEntitiesSnapshot());
    }

    @Test
    void tickUnwindsMissingReturnsIncludingOverflowBeforeTheNextPass() throws Exception {
        prepareChams();
        for (int i = 0; i < 17; i++) bridge.onRenderEntity("player");
        assertFalse(FakeGl.texture);
        bridge.tick(null);
        assertRestored();
        bridge.onRenderEntity("next");
        assertFalse(FakeGl.texture);
        bridge.onRenderEntityReturn("next");
        assertRestored();
    }

    @Test
    void partialGlFailureRollsBackAndDisablesFurtherChanges() throws Exception {
        prepareChams();
        FakeGl.failColor = true;
        bridge.onRenderEntity("player");
        assertRestored();
        bridge.onRenderEntityReturn("player");
        bridge.onRenderEntity("player");
        assertRestored();
    }
}
