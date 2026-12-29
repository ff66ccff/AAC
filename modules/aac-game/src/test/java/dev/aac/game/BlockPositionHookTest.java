package dev.aac.game;

import dev.aac.game.VanillaBridge.BlockRecord;
import dev.aac.game.VanillaBridge.BlockRecords;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockPositionHookTest extends BridgeTestFixture {
    private static class Pos {
        private int x;
        private final int y = 64;
        private final int z = -23;

        Pos(int x) {
            this.x = x;
        }
    }

    private static class FieldPos {
        public int x;
        public int y;
        public int z;

        FieldPos(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    @Test
    void runtimeForwardsPositionByIdentityAndContainsAdapterErrors() {
        class Adapter implements CoreBridge.Adapter {
            Object received;
            int calls;

            @Override public void install(Object minecraft) {}
            @Override public void tick(Object minecraft) {}
            @Override public void onRenderBlockPos(Object pos) {
                received = pos;
                calls++;
                throw new IllegalStateException("test");
            }
        }
        Adapter adapter = new Adapter();
        CoreBridge.setAdapter(adapter);
        GameRuntime runtime = GameRuntime.get();
        Pos pos = new Pos(1);
        runtime.accept("renderBlockPos", null);
        assertEquals(0, adapter.calls);
        assertDoesNotThrow(() -> runtime.accept("renderBlockPos", pos));
        assertSame(pos, adapter.received);
        assertEquals(1, adapter.calls);

        CoreBridge.setAdapter(null);
        assertDoesNotThrow(() -> runtime.accept("renderBlockPos", pos));
        assertEquals(1, adapter.calls);
    }

    @Test
    void latestStateIsConsumedOnceAndMutableCoordinatesAreCopied() {
        VanillaBridge bridge = new VanillaBridge();
        Pos pos = new Pos(-12);
        bridge.onRenderBlockPos(pos);
        bridge.onRenderBlock(new Object());
        bridge.onRenderBlock("state");
        bridge.onRenderBlockPos(pos);
        pos.x = 9;
        bridge.onRenderBlockPos(pos);

        assertEquals(2, bridge.blockRenderCalls());
        List<BlockRecord> records = bridge.blockRecords();
        assertEquals(1, records.size());
        assertRecord(records.get(0), -12, 64, -23, String.class);
    }

    @Test
    void recordsCaptureStateTextAtEntryAndFallBackWhenDescriptionsFail() {
        VanillaBridge bridge = new VanillaBridge();
        StringBuilder state = new StringBuilder("minecraft:diamond_ore[lit=false]");
        bridge.onRenderBlock(state);
        state.setLength(0);
        bridge.onRenderBlockPos(new Pos(1));
        Object broken = new Object() {
            @Override public String toString() { throw new NoSuchMethodError("missing mapping"); }
        };
        for (Object value : new Object[]{"MobSpawner", broken}) {
            bridge.onRenderBlock(value);
            bridge.onRenderBlockPos(new Pos(2));
        }
        bridge.onRenderBlock("minecraft:stone");
        bridge.onRenderBlock(null);
        bridge.onRenderBlockPos(new Pos(3));

        List<BlockRecord> records = bridge.blockRecords();
        assertEquals(4, bridge.blockRenderCalls());
        assertEquals(3, records.size());
        assertEquals("minecraft:diamond_ore[lit=false]", records.get(0).state);
        assertEquals("MobSpawner", records.get(1).state);
        assertEquals(broken.getClass().getName(), records.get(2).state);
    }

    @Test
    void tickChangingDuringCoordinateReadDiscardsOnlyTheStalePair() {
        BlockRecords blocks = new BlockRecords();
        class RolloverPos {
            int getX() { blocks.nextTick(); return 1; }
            int getY() { return 2; }
            int getZ() { return 3; }
        }
        blocks.begin("minecraft:stone");
        blocks.finish(new RolloverPos());
        blocks.finish(new Pos(4));
        blocks.begin("minecraft:gold_ore");
        blocks.finish(new Pos(5));
        List<BlockRecord> records = blocks.snapshot();
        assertEquals(1, records.size());
        assertEquals(5, records.get(0).x);
        assertEquals("minecraft:gold_ore", records.get(0).state);
    }

    @Test
    void readsInheritedAndOverriddenGettersInAllThreeNamespaces() {
        class MutablePos extends Pos {
            MutablePos() { super(0); }
            int getX() { return 10; }
            int getY() { return 11; }
            int getZ() { return 12; }
        }
        class SrgVec {
            int func_177958_n() { return 13; }
            int func_177956_o() { return 14; }
            int func_177952_p() { return 15; }
        }
        class SrgPos extends SrgVec {
            @Override int func_177956_o() { return 99; }
        }
        class ObfPos {
            int n() { return -1; }
            int o() { return 0; }
            int p() { return 1; }
        }
        VanillaBridge bridge = new VanillaBridge();
        for (Object pos : new Object[]{new MutablePos(), new SrgPos(), new ObfPos()}) {
            bridge.onRenderBlock(new Object());
            bridge.onRenderBlockPos(pos);
        }
        List<BlockRecord> records = bridge.blockRecords();
        assertEquals(3, records.size());
        assertRecord(records.get(0), 10, 11, 12, Object.class);
        assertRecord(records.get(1), 13, 99, 15, Object.class);
        assertRecord(records.get(2), -1, 0, 1, Object.class);
    }

    @Test
    void srgFieldFallbackPrefersMutableCoordinatesOverInheritedValues() {
        class Vec {
            private final int field_177962_a = 1;
            private final int field_177960_b = 2;
            private final int field_177961_c = 3;
        }
        class Mutable extends Vec {
            private final int field_177997_b = 4;
            private final int field_177998_c = 5;
            private final int field_177996_d = 6;
        }
        BlockRecords blocks = new BlockRecords();
        blocks.begin(1);
        blocks.finish(new Vec());
        blocks.begin(2);
        blocks.finish(new Mutable());
        List<BlockRecord> records = blocks.snapshot();
        assertEquals(2, records.size());
        assertRecord(records.get(0), 1, 2, 3, Integer.class);
        assertRecord(records.get(1), 4, 5, 6, Integer.class);
    }

    @Test
    void invalidPositionsConsumeThePairWithoutInventingCoordinates() {
        class BadGetter {
            int getX() { throw new IllegalStateException(); }
            int getY() { return 1; }
            int getZ() { return 2; }
        }
        class WrongType {
            int x, y;
            double z;
        }
        class Constants {
            static final int x = 1, y = 2, z = 3;
        }
        BlockRecords blocks = new BlockRecords();
        for (Object pos : new Object[]{null, new Object(), new BadGetter(), new WrongType(), new Constants()}) {
            blocks.begin("state");
            blocks.finish(pos);
            blocks.finish(new Pos(1));
        }
        blocks.begin(null);
        blocks.finish(new Pos(2));
        assertTrue(blocks.snapshot().isEmpty());
    }

    @Test
    void interleavedWorkersPairOnlyTheirOwnState() throws Exception {
        BlockRecords blocks = new BlockRecords();
        blocks.begin("first");
        FutureTask<Void> worker = new FutureTask<>(() -> {
            blocks.begin(42);
            blocks.finish(new Pos(2));
            return null;
        });
        new Thread(worker).start();
        worker.get(5, TimeUnit.SECONDS);
        blocks.finish(new Pos(1));

        List<BlockRecord> records = blocks.snapshot();
        assertEquals(2, records.size());
        assertRecord(records.get(0), 2, 64, -23, Integer.class);
        assertRecord(records.get(1), 1, 64, -23, String.class);
    }

    @Test
    void tickExpiresPendingStateAndKeepsOnlyCurrentAndPreviousRecords() {
        VanillaBridge bridge = new VanillaBridge();
        bridge.onRenderBlock("first");
        bridge.onRenderBlockPos(new Pos(1));
        bridge.onRenderBlock("incomplete");
        bridge.tick(null);
        bridge.onRenderBlockPos(new Pos(0));
        bridge.onRenderBlock("second");
        bridge.onRenderBlockPos(new Pos(2));
        List<BlockRecord> snapshot = bridge.blockRecords();
        assertEquals(2, snapshot.size());
        assertEquals(1, snapshot.get(0).x);
        assertEquals(2, snapshot.get(1).x);

        bridge.tick(null);
        assertEquals(1, bridge.blockRecords().size());
        assertEquals(2, bridge.blockRecords().get(0).x);
        bridge.tick(null);
        assertTrue(bridge.blockRecords().isEmpty());
        assertEquals(2, snapshot.size());
    }

    @Test
    void evictionAcrossTicksPreservesTheNewest4096AndTheTickBoundary() {
        BlockRecords blocks = new BlockRecords();
        for (int i = 0; i < 4100; i++) {
            if (i == 4097) blocks.nextTick();
            blocks.begin("state");
            blocks.finish(new Pos(i));
        }
        List<BlockRecord> snapshot = blocks.snapshot();
        assertEquals(4096, snapshot.size());
        assertEquals(4, snapshot.get(0).x);
        assertEquals(4099, snapshot.get(4095).x);
        blocks.nextTick();
        assertEquals(3, blocks.snapshot().size());
        assertEquals(4097, blocks.snapshot().get(0).x);
    }

    @Test
    void blockRecordExposesImmutableCoordinatesAndCanBeConstructed() throws Exception {
        Constructor<BlockRecord> constructor = BlockRecord.class.getDeclaredConstructor(
                int.class, int.class, int.class, String.class);
        constructor.setAccessible(true);
        BlockRecord record = constructor.newInstance(7, -8, 9, "test.State");

        for (String name : new String[]{"x", "y", "z", "state"}) {
            Field field = BlockRecord.class.getField(name);
            assertTrue(Modifier.isPublic(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
        }
        assertEquals(7, record.x);
        assertEquals(-8, record.y);
        assertEquals(9, record.z);
        assertEquals("test.State", record.state);
    }

    @Test
    void runtimePairsOnlyReadablePositionsAndHandlesNullOrMissingAdapter() {
        VanillaBridge bridge = new VanillaBridge();
        CoreBridge.setAdapter(bridge);
        GameRuntime runtime = GameRuntime.get();
        Object state = new Object();

        assertDoesNotThrow(() -> runtime.accept("renderBlock", state));
        assertDoesNotThrow(() -> runtime.accept("renderBlockPos", new Object()));
        assertTrue(bridge.blockRecords().isEmpty());

        runtime.accept("renderBlock", state);
        runtime.accept("renderBlockPos", new FieldPos(21, 64, -4));
        List<BlockRecord> records = bridge.blockRecords();
        assertEquals(1, records.size());
        assertRecord(records.get(0), 21, 64, -4, Object.class);

        assertDoesNotThrow(() -> runtime.accept("renderBlock", null));
        assertDoesNotThrow(() -> runtime.accept("renderBlockPos", null));
        CoreBridge.setAdapter(null);
        assertDoesNotThrow(() -> runtime.accept("renderBlock", state));
        assertDoesNotThrow(() -> runtime.accept("renderBlockPos", new FieldPos(1, 2, 3)));
        assertEquals(1, bridge.blockRecords().size());
    }

    private static void assertRecord(BlockRecord record, int x, int y, int z, Class<?> state) {
        assertEquals(x, record.x);
        assertEquals(y, record.y);
        assertEquals(z, record.z);
        assertEquals(state.getName(), record.state);
    }
}
