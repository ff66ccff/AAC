package dev.aac.game;

import dev.aac.agent.Hooks;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertSame;

class RenderHookWiringTest {

    @BeforeEach
    void resetCoreBridgeBeforeTest() throws Exception {
        resetCoreBridge();
    }

    @AfterEach
    void resetCoreBridgeAfterTest() throws Exception {
        resetCoreBridge();
    }

    @Test
    void renderHooksForwardTheOriginalObjectsToAdapter() {
        RecordingAdapter adapter = new RecordingAdapter();
        Object entity = new Object();
        Object blockState = new Object();
        CoreBridge.setAdapter(adapter);

        GameRuntime.get().accept("renderEntity", entity);
        GameRuntime.get().accept("renderBlock", blockState);

        assertSame(entity, adapter.renderedEntity);
        assertSame(blockState, adapter.renderedBlock);
    }

    @Test
    void nullArgumentsAndMissingAdapterAreIgnored() {
        CoreBridge.setAdapter(new RecordingAdapter());

        assertDoesNotThrow(() -> GameRuntime.get().accept("renderEntity", null));
        assertDoesNotThrow(() -> GameRuntime.get().accept("renderBlock", null));

        CoreBridge.setAdapter(null);
        assertDoesNotThrow(() -> GameRuntime.get().accept("renderEntity", new Object()));
        assertDoesNotThrow(() -> GameRuntime.get().accept("renderBlock", new Object()));
    }

    @Test
    void coreBridgeHooksAreSafeAfterAdapterRemoval() {
        CoreBridge.setAdapter(null);

        assertDoesNotThrow(() -> CoreBridge.tick(new Object()));
        assertDoesNotThrow(() -> CoreBridge.overlay(new Object()));
        assertDoesNotThrow(() -> CoreBridge.renderBlock(new Object()));
    }

    @Test
    void runtimeAcceptIgnoresNullHookNamesAndNullValues() {
        GameRuntime runtime = GameRuntime.get();

        assertDoesNotThrow(() -> runtime.accept(null, null));
        assertDoesNotThrow(() -> runtime.accept("renderBlock", null));
        assertDoesNotThrow(() -> runtime.accept("renderEntity", null));
        assertDoesNotThrow(() -> runtime.accept("clientRender", null));
        assertDoesNotThrow(() -> runtime.accept("guiRender", null));
    }

    @Test
    void unknownHookIsIgnoredAndHooksContainBiConsumerFailure() {
        assertDoesNotThrow(() -> GameRuntime.get().accept("unknownHook", new Object()));

        Object previousRuntime = System.getProperties().get(Hooks.RUNTIME_KEY);
        try {
            Hooks.attach(new BiConsumer<Object, Object>() {
                @Override
                public void accept(Object name, Object arg) {
                    throw new IllegalStateException("expected test failure");
                }
            });
            assertDoesNotThrow(() -> Hooks.renderEntity(new Object()));
        } finally {
            if (previousRuntime == null) {
                Hooks.detach();
            } else {
                System.getProperties().put(Hooks.RUNTIME_KEY, previousRuntime);
            }
        }
    }

    private static void resetCoreBridge() throws Exception {
        CoreBridge.setAdapter(null);
        Field installed = CoreBridge.class.getDeclaredField("installed");
        installed.setAccessible(true);
        installed.setBoolean(null, false);
    }

    public static final class RecordingAdapter implements CoreBridge.Adapter {
        private Object renderedBlock;
        private Object renderedEntity;

        @Override
        public void install(Object minecraft) {}

        @Override
        public void tick(Object minecraft) {}

        @Override
        public void renderOverlay(Object guiIngame) {}

        @Override
        public void onRenderBlock(Object blockState) {
            renderedBlock = blockState;
        }

        @Override
        public void onRenderEntity(Object entity) {
            renderedEntity = entity;
        }
    }
}
