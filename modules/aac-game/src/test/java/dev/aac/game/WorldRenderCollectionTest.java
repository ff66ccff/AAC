package dev.aac.game;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldRenderCollectionTest {
    @Test
    void runtimeSkipsNullValuesAndContainsAdapterFailures() {
        CoreBridge.Adapter previous = (CoreBridge.Adapter) CoreBridge.adapter();
        Object previousRuntime = System.getProperties().get(GameRuntime.RUNTIME_KEY);
        class FailingAdapter implements CoreBridge.Adapter {
            int blocks;
            int entities;

            @Override public void install(Object minecraft) {}
            @Override public void tick(Object minecraft) {}

            @Override public void onRenderBlock(Object blockState) {
                blocks++;
                throw new IllegalStateException("block");
            }

            @Override public void onRenderEntity(Object entity) {
                entities++;
                throw new IllegalStateException("entity");
            }
        }
        FailingAdapter adapter = new FailingAdapter();
        try {
            CoreBridge.setAdapter(adapter);
            GameRuntime runtime = GameRuntime.get();
            runtime.accept("renderBlock", null);
            runtime.accept("renderEntity", null);
            assertEquals(0, adapter.blocks);
            assertEquals(0, adapter.entities);

            assertDoesNotThrow(() -> runtime.accept("renderBlock", new Object()));
            assertDoesNotThrow(() -> runtime.accept("renderEntity", new Object()));
            assertEquals(1, adapter.blocks);
            assertEquals(1, adapter.entities);
        } finally {
            CoreBridge.setAdapter(previous);
            if (previousRuntime == null) System.getProperties().remove(GameRuntime.RUNTIME_KEY);
            else System.getProperties().put(GameRuntime.RUNTIME_KEY, previousRuntime);
        }
    }

    @Test
    void entitiesAreDeduplicatedByIdentityInRenderOrder() {
        VanillaBridge bridge = new VanillaBridge();
        Object first = new String("entity");
        Object second = new String("entity");
        bridge.onRenderEntity(null);
        bridge.onRenderEntity(first);
        bridge.onRenderEntity(first);
        bridge.onRenderEntity(second);

        List<Object> snapshot = bridge.renderedEntitiesSnapshot();
        assertEquals(2, snapshot.size());
        assertSame(first, snapshot.get(0));
        assertSame(second, snapshot.get(1));
    }

    @Test
    void tickReleasesAll128SlotsWithoutChangingEarlierSnapshots() {
        VanillaBridge bridge = new VanillaBridge();
        Object first = new Object();
        bridge.onRenderEntity(first);
        for (int i = 0; i < 128; i++) bridge.onRenderEntity(new Object());
        List<Object> snapshot = bridge.renderedEntitiesSnapshot();
        assertEquals(128, snapshot.size());
        assertSame(first, snapshot.get(0));

        bridge.tick(null);
        assertTrue(bridge.renderedEntitiesSnapshot().isEmpty());
        assertEquals(128, snapshot.size());
        bridge.onRenderEntity(first);
        assertSame(first, bridge.renderedEntitiesSnapshot().get(0));
    }

    @Test
    void blockCounterCountsRepeatedStatesAcrossWorkersAndCanBeReset() {
        VanillaBridge bridge = new VanillaBridge();
        Object state = new Object();
        bridge.onRenderBlock(null);
        assertEquals(0, bridge.blockRenderCalls());
        IntStream.range(0, 4096).parallel().forEach(i -> bridge.onRenderBlock(state));
        assertEquals(4096, bridge.blockRenderCalls());
        bridge.resetBlockRenderCalls();
        assertEquals(0, bridge.blockRenderCalls());
    }
}
