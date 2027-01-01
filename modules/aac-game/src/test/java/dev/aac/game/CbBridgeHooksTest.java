package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;
import dev.aac.core.modules.AntiBotModule;
import dev.aac.core.modules.BlinkModule;
import dev.aac.core.modules.ChatFilterModule;
import dev.aac.core.modules.FakeLagModule;
import dev.aac.core.modules.XrayModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CbBridgeHooksTest extends BridgeTestFixture {

    static final class FakeOldPacket {
        private final String text;
        FakeOldPacket(String text) { this.text = text; }
        public String IlIIllllIIIIIlIIIIllIIIll() { return text; }
    }

    static final class FakeComponent {
        private final String text;
        FakeComponent(String text) { this.text = text; }
        public String IlIllIllIlIIlIIIIIlIllIll() { return text; }
    }

    static final class FakeNewPacket {
        private final FakeComponent component;
        FakeNewPacket(String text) { component = new FakeComponent(text); }
        public FakeComponent IlIlllIlIllIIIIlIlllIIIII() { return component; }
    }

    @Test
    void chatFilterReadsOldStringAndNewComponentPackets() throws Exception {
        ChatFilterModule filter = new ChatFilterModule();
        RootState.get().modules().register(filter);
        filter.setEnabled(true);
        filter.setting("mode").setMode("HIDE");
        filter.setWordsText("bad,toxic");
        CbBridge bridge = new CbBridge();
        set(bridge, "n", CbNames.V_2026_11_0);
        set(bridge, "mChatGetComponent",
                FakeOldPacket.class.getDeclaredMethod("IlIIllllIIIIIlIIIIllIIIll"));
        assertFalse(bridge.filterReceivedChat(null));
        assertTrue(bridge.filterReceivedChat(new FakeOldPacket("you are bad")));
        assertFalse(bridge.filterReceivedChat(new FakeOldPacket("hello")));
        filter.setting("filter_own").setBool(false);
        assertFalse(bridge.filterReceivedChat(new FakeOldPacket("you are bad")));
        filter.setting("filter_own").setBool(true);

        set(bridge, "n", CbNames.V_2026_12_3);
        set(bridge, "mChatGetComponent",
                FakeNewPacket.class.getDeclaredMethod("IlIlllIlIllIIIIlIlllIIIII"));
        set(bridge, "mChatUnformatted",
                FakeComponent.class.getDeclaredMethod("IlIllIllIlIIlIIIIIlIllIll"));
        assertTrue(bridge.filterReceivedChat(new FakeNewPacket("toxic chat")));
        assertFalse(bridge.filterReceivedChat(new FakeNewPacket("clean chat")));
    }

    static final class FakeBlock {
        private final String name;
        FakeBlock(String name) { this.name = name; }
        public String IlIIllIlllIIllIllIIIIlIll() { return name; }
    }

    static final class FakeState {
        private final FakeBlock block;
        FakeState(String name) { block = new FakeBlock(name); }
        public FakeBlock IlIIIllllIIlIlIllIllllIII() { return block; }
    }

    @Test
    @SuppressWarnings("unchecked")
    void xrayDecisionInstallsAndUsesMappedBlockNames() throws Exception {
        Map<String, Object> saved = new HashMap<String, Object>();
        String[] keys = {"aac.packetSend", "aac.packetReceive", "aac.packetCancel",
                "aac.chatReceive", "aac.blockCancel"};
        for (String key : keys) {
            saved.put(key, System.getProperties().remove(key));
        }
        try {
            FakeMc mc = new FakeMc();
            mc.player = new Object();
            mc.world = new Object();
            CbBridge bridge = new CbBridge();
            set(bridge, "minecraft", mc);
            set(bridge, "fPlayer", FakeMc.class.getDeclaredField("player"));
            set(bridge, "fWorld", FakeMc.class.getDeclaredField("world"));
            set(bridge, "n", CbNames.V_2026_12_3);
            Method install = CbBridge.class.getDeclaredMethod("installRuntimeHooks");
            install.setAccessible(true);
            install.invoke(bridge);
            assertTrue(System.getProperties().get("aac.packetSend") instanceof BiConsumer);
            assertTrue(System.getProperties().get("aac.packetReceive") instanceof BiConsumer);
            assertTrue(System.getProperties().get("aac.packetCancel") instanceof Function);
            assertTrue(System.getProperties().get("aac.chatReceive") instanceof Function);
            Function<Object, Boolean> cancel = (Function<Object, Boolean>)
                    System.getProperties().get("aac.blockCancel");
            assertFalse(cancel.apply(new FakeState("tile.dirt")));
            XrayModule xray = new XrayModule();
            RootState.get().modules().register(xray);
            xray.setEnabled(true);
            RootState.get().setGameApi(bridge);
            assertTrue(cancel.apply(new FakeState("tile.dirt")));
            assertFalse(cancel.apply(new FakeState("tile.oreDiamond")));
            assertEquals("minecraft:diamond_ore", CbBridge.legacyBlockId("tile.oreDiamond"));
            assertEquals("minecraft:stone", CbBridge.legacyBlockId("tile.stone"));
            assertEquals(null, CbBridge.legacyBlockId(null));
            assertFalse(cancel.apply(null));
            assertFalse(cancel.apply(new Object()));
        } finally {
            for (String key : keys) {
                Object previous = saved.get(key);
                if (previous == null) System.getProperties().remove(key);
                else System.getProperties().put(key, previous);
            }
            RootState.get().modules().unregister("xray");
        }
    }

    static final class FakeMc {
        Object player;
        Object world;
        Object manager;
        Object handler;

        public Object getNetHandler() { return handler; }
    }

    static final class FakePacket {
    }

    static final class FakeManager {
        final List<FakePacket> sent = new ArrayList<FakePacket>();
        boolean open = true;

        boolean open() { return open; }

        FakePacket failOn;
        int attempts;

        void send(FakePacket packet) {
            attempts++;
            if (packet == failOn) throw new IllegalStateException("simulated send failure");
            sent.add(packet);
        }
    }

    private CbBridge network(FakeMc mc, FakeManager manager, long[] now) throws Exception {
        CbBridge bridge = new CbBridge(() -> now[0]);
        mc.player = new Object();
        mc.world = new Object();
        mc.manager = manager;
        set(bridge, "minecraft", mc);
        set(bridge, "fPlayer", FakeMc.class.getDeclaredField("player"));
        set(bridge, "fWorld", FakeMc.class.getDeclaredField("world"));
        set(bridge, "fNetManager", FakeMc.class.getDeclaredField("manager"));
        set(bridge, "packetType", FakePacket.class);
        set(bridge, "mNetSendPacket", FakeManager.class.getDeclaredMethod("send", FakePacket.class));
        set(bridge, "mNetIsOpen", FakeManager.class.getDeclaredMethod("open"));
        Field thread = CbBridge.class.getDeclaredField("clientThread");
        thread.setAccessible(true);
        thread.set(bridge, Thread.currentThread());
        return bridge;
    }

    @Test
    void blinkAndFakeLagDelayAndReplayThroughCbNetworkManager() throws Exception {
        long[] now = {0L};
        FakeManager manager = new FakeManager();
        CbBridge bridge = network(new FakeMc(), manager, now);
        FakeLagModule lag = new FakeLagModule();
        RootState.get().modules().register(lag);
        lag.setting("mode").setMode("STATIC");
        lag.setting("delay").setNumber(50);
        FakePacket first = new FakePacket();
        assertFalse(bridge.cancelPacketSend(first));
        lag.setEnabled(true);
        assertTrue(bridge.cancelPacketSend(first));
        assertTrue(manager.sent.isEmpty());
        Method flush = CbBridge.class.getDeclaredMethod("flushPackets");
        flush.setAccessible(true);
        flush.invoke(bridge);
        assertTrue(manager.sent.isEmpty());
        now[0] = 100_000_000L;
        flush.invoke(bridge);
        assertEquals(1, manager.sent.size());
        assertEquals(first, manager.sent.get(0));
        now[0] = 200_000_000L;
        flush.invoke(bridge);
        assertEquals(1, manager.sent.size());
    }

    @Test
    void cbDropsStaleQueuesOnWorldChangeDisconnectAndManagerReplacement() throws Exception {
        long[] now = {0L};
        FakeMc mc = new FakeMc();
        FakeManager first = new FakeManager();
        CbBridge bridge = network(mc, first, now);
        BlinkModule blink = new BlinkModule();
        FakeLagModule lag = new FakeLagModule();
        RootState.get().modules().register(blink);
        RootState.get().modules().register(lag);
        blink.setEnabled(true);
        lag.setEnabled(true);
        Method flush = CbBridge.class.getDeclaredMethod("flushPackets");
        flush.setAccessible(true);
        assertTrue(bridge.cancelPacketSend(new FakePacket()));
        mc.world = new Object();
        flush.invoke(bridge);
        assertEquals(0, blink.pending());
        assertTrue(bridge.cancelPacketSend(new FakePacket()));
        first.open = false;
        flush.invoke(bridge);
        assertFalse(bridge.cancelPacketSend(new FakePacket()));
        assertEquals(0, blink.pending());
        first.open = true;
        assertTrue(bridge.cancelPacketSend(new FakePacket()));
        FakeManager second = new FakeManager();
        mc.manager = second;
        FakePacket fresh = new FakePacket();
        assertTrue(bridge.cancelPacketSend(fresh));
        assertEquals(1, blink.pending());
        now[0] += 6_000_000_000L;
        flush.invoke(bridge);
        assertEquals(0, first.attempts);
        assertEquals(Collections.singletonList(fresh), second.sent);
        assertEquals(0, blink.pending());
    }

    @Test
    void cbFullQueueAndFailedReplayReleaseCapacityWithoutRetry() throws Exception {
        long[] now = {0L};
        FakeManager manager = new FakeManager();
        CbBridge bridge = network(new FakeMc(), manager, now);
        FakeLagModule lag = new FakeLagModule();
        RootState.get().modules().register(lag);
        lag.setEnabled(true);
        Method flush = CbBridge.class.getDeclaredMethod("flushPackets");
        flush.setAccessible(true);
        List<FakePacket> expected = new ArrayList<>();
        manager.failOn = new FakePacket();
        assertTrue(bridge.cancelPacketSend(manager.failOn));
        for (int i = 1; i < 512; i++) {
            FakePacket packet = new FakePacket();
            expected.add(packet);
            assertTrue(bridge.cancelPacketSend(packet));
        }
        assertFalse(bridge.cancelPacketSend(new FakePacket()));
        now[0] += 2_000_000_000L;
        flush.invoke(bridge);
        flush.invoke(bridge);
        assertEquals(512, manager.attempts);
        assertEquals(expected, manager.sent);
        assertTrue(bridge.cancelPacketSend(new FakePacket()));
        bridge.onPanic();
        now[0] += 2_000_000_000L;
        flush.invoke(bridge);
        assertEquals(512, manager.attempts);
    }

    static final class FakePosition {
        public int IlIIIIIIIlIIIlIlIIIlIIllI() { return 1; }
        public int IlIlllIIIIIIlllIllIlIIIll() { return 2; }
        public int IlIllllIllIIIIIIIlllIlIlI() { return 3; }
    }

    @Test
    void worldRenderBlockRecordsUseMappedPositionGetters() throws Exception {
        CbBridge bridge = new CbBridge();
        set(bridge, "n", CbNames.V_2026_12_3);
        bridge.onRenderBlock(new Object() {
            @Override public String toString() { return "minecraft:diamond_ore"; }
        });
        bridge.onRenderBlockPos(new FakePosition());
        List<VanillaBridge.BlockRecord> records = bridge.blockRecords();
        assertEquals(1, records.size());
        VanillaBridge.BlockRecord record = records.get(0);
        assertEquals(1, record.x);
        assertEquals(2, record.y);
        assertEquals(3, record.z);
        assertEquals("minecraft:diamond_ore", record.state);
        bridge.onRenderBlockPos(null);
        assertEquals(1, records.size());
    }

    static final class FakeEntity {
        double x, y, z;
        boolean onGround = true;
        int ticks = 100;
        String name;
        UUID uuid;

        public String c_() { return name; }
        public UUID getUniqueID() { return uuid; }
    }

    static final class FakeWorld {
        List<FakeEntity> entities = new ArrayList<FakeEntity>();
    }

    static final class FakeInfo {
        final int ping;
        FakeInfo(int ping) { this.ping = ping; }
        public int responseTime() { return ping; }
    }

    static final class FakeHandler {
        final Map<UUID, FakeInfo> map = new HashMap<UUID, FakeInfo>();
    }

    @Test
    void antiBotReadsEntityTicksAndPlayerInfoPingAndKeepsDefaults() throws Exception {
        AntiBotModule module = new AntiBotModule();
        RootState.get().modules().register(module);
        module.setEnabled(true);
        CbBridge bridge = new CbBridge();
        FakeMc mc = new FakeMc();
        FakeHandler handler = new FakeHandler();
        mc.handler = handler;
        FakeWorld world = new FakeWorld();
        FakeEntity self = new FakeEntity();
        FakeEntity valid = new FakeEntity();
        valid.name = "Valid_1";
        valid.uuid = new UUID(0, 1);
        valid.ticks = 50;
        valid.x = 2;
        FakeEntity young = new FakeEntity();
        young.name = "Young_1";
        young.uuid = new UUID(0, 2);
        young.ticks = 5;
        young.x = 3;
        FakeEntity noPing = new FakeEntity();
        noPing.name = "NoPing_1";
        noPing.uuid = new UUID(0, 3);
        noPing.ticks = 50;
        noPing.x = 4;
        handler.map.put(valid.uuid, new FakeInfo(12));
        handler.map.put(young.uuid, new FakeInfo(12));
        world.entities.addAll(Arrays.asList(self, valid, young, noPing));
        mc.player = self;
        mc.world = world;
        set(bridge, "minecraft", mc);
        set(bridge, "loader", getClass().getClassLoader());
        set(bridge, "n", CbNames.V_2026_12_3);
        set(bridge, "fPlayer", FakeMc.class.getDeclaredField("player"));
        set(bridge, "fWorld", FakeMc.class.getDeclaredField("world"));
        set(bridge, "fWorldEntities", FakeWorld.class.getDeclaredField("entities"));
        set(bridge, "fPosX", FakeEntity.class.getDeclaredField("x"));
        set(bridge, "fPosY", FakeEntity.class.getDeclaredField("y"));
        set(bridge, "fPosZ", FakeEntity.class.getDeclaredField("z"));
        set(bridge, "fOnGround", FakeEntity.class.getDeclaredField("onGround"));
        set(bridge, "fTicksExisted", FakeEntity.class.getDeclaredField("ticks"));
        set(bridge, "entityPlayerType", FakeEntity.class);
        Method nameMethod = FakeEntity.class.getDeclaredMethod("c_");
        nameMethod.setAccessible(true);
        set(bridge, "mGetEntityName", nameMethod);
        Method handlerMethod = FakeMc.class.getDeclaredMethod("getNetHandler");
        handlerMethod.setAccessible(true);
        set(bridge, "mGetNetHandler", handlerMethod);
        set(bridge, "fPlayerInfoMap", FakeHandler.class.getDeclaredField("map"));
        Method responseMethod = FakeInfo.class.getDeclaredMethod("responseTime");
        responseMethod.setAccessible(true);
        set(bridge, "mGetResponseTime", responseMethod);
        mc.handler = handler;
        List<EspTarget> targets = bridge.espTargets();
        List<String> names = new ArrayList<String>();
        for (EspTarget target : targets) names.add(target.name);
        assertEquals(Collections.singletonList("Valid_1"), names);
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = CbBridge.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
