package dev.aac.game;

import dev.aac.agent.BytecodePatcher;
import dev.aac.agent.HookSpec;
import dev.aac.agent.Hooks;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class HookPipelineTest extends BridgeTestFixture {

    @Test
    void runtimeCountsHooks() throws Exception {
        GameRuntime rt = attachFreshRuntime();
        int ticksBefore = rt.ticks();
        int rendersBefore = rt.renders();
        int inputsBefore = rt.guiInputs();
        rt.onHook("guiInput", new Object());
        rt.onHook("clientRender", new Object());
        assertEquals(ticksBefore, rt.ticks(), "render/input hooks must not count as ticks");
        assertEquals(rendersBefore + 1, rt.renders());
        assertEquals(inputsBefore + 1, rt.guiInputs());
    }

    @Test
    void runtimeSummaryReportsNullClientAndHookCounters() throws Exception {
        GameRuntime runtime = attachFreshRuntime();
        assertEquals("started=false ticks=0 renders=0 overlays=0 guiInputs=0 avgTickMs=0.00 mc=null",
                runtime.summary());

        runtime.onHook("clientRender", new Object());
        runtime.onHook("guiRender", new Object());
        runtime.onHook("guiInput", new Object());

        assertTrue(runtime.summary().contains("started=false ticks=0 renders=1 overlays=1 guiInputs=1"));
        assertTrue(runtime.summary().endsWith("mc=null"));
    }

    @Test
    void firstTickInstallsOnceAndOnlyRenderHooksForwardToOverlay() throws Exception {
        GameRuntime runtime = attachFreshRuntime();
        List<Object> installs = new ArrayList<>(), ticks = new ArrayList<>(), overlays = new ArrayList<>();
        CoreBridge.setAdapter(new CoreBridge.Adapter() {
            @Override public void install(Object mc) { installs.add(mc); }
            @Override public void tick(Object mc) { ticks.add(mc); }
            @Override public void renderOverlay(Object source) { overlays.add(source); }
        });
        Object first = new Object(), second = new Object(), gui = new Object();
        Hooks.clientTick(first);
        assertTrue(runtime.started());
        assertTrue(CoreBridge.installed());
        assertEquals(Collections.singletonList(first), installs);
        assertEquals(Collections.singletonList(first), ticks);
        Hooks.clientTick(second);
        Hooks.clientRender(second);
        Hooks.guiInput(new Object());
        Hooks.guiRender(gui);
        runtime.accept(null, gui);
        runtime.accept("guiRenderer", gui);
        assertEquals(Collections.singletonList(first), installs);
        assertEquals(Arrays.asList(first, second), ticks);
        assertSame(second, runtime.minecraft());
        assertEquals(Arrays.asList(second, gui), overlays);
        assertEquals(2, runtime.ticks());
        assertEquals(1, runtime.renders());
        assertEquals(1, runtime.guiInputs());
        assertEquals(1, runtime.overlays());
    }

    @Test
    @SuppressWarnings("unchecked")
    void hooksForwardToRuntime() throws Exception {
        List<String> forwarded = new ArrayList<>();
        Hooks.attach((BiConsumer<String, Object>) (name, value) -> forwarded.add(name));
        List<String> log = (List<String>) field(Hooks.class, "LOG").get(null);
        List<String> previous = Hooks.logSnapshot();
        boolean logging = field(Hooks.class, "logging").getBoolean(null);
        try {
            log.clear();
            Hooks.setLogging(true);
            Hooks.clientTick("minecraft");
            Hooks.guiInput("screen");
            Hooks.setLogging(false);
            Hooks.guiInput("unlogged");
            assertEquals(Arrays.asList("clientTick:java.lang.String", "guiInput:java.lang.String"),
                    Hooks.logSnapshot());
            Hooks.setLogging(true);
            Hooks.clientTick("minecraft");
            assertEquals(3, Hooks.logSnapshot().size());
            assertEquals(Arrays.asList("clientTick", "guiInput", "guiInput", "clientTick"), forwarded);
        } finally {
            Hooks.setLogging(logging);
            log.clear();
            log.addAll(previous);
        }
    }

    @Test
    void vanillaInstallWithNoAdapterBindsAllDecisionsAndPreservesRuntime() throws Exception {
        GameRuntime runtime = attachFreshRuntime();
        CoreBridge.install(new Object());
        assertTrue(CoreBridge.adapter() instanceof VanillaBridge);
        assertSame(runtime, System.getProperties().get(Hooks.RUNTIME_KEY));
        for (String key : new String[]{Hooks.CHAT_KEY, Hooks.PACKET_CANCEL_KEY, Hooks.BLOCK_CANCEL_KEY}) {
            assertTrue(System.getProperties().get(key) instanceof Function, key);
        }
        assertFalse(Hooks.chatSend(null));
        assertFalse(Hooks.packetCancel(null));
        assertFalse(Hooks.blockCancel(null));
    }

    @Test
    void bridgeAdapterIsGuarded() {
        CoreBridge.tick("mc");
        class FailingAdapter implements CoreBridge.Adapter {
            int installs, ticks;

            @Override
            public void install(Object minecraft) {
                installs++;
                throw new RuntimeException("install boom");
            }

            @Override
            public void tick(Object minecraft) {
                ticks++;
            }
        }
        FailingAdapter adapter = new FailingAdapter();
        CoreBridge.setAdapter(adapter);
        CoreBridge.install("mc");
        CoreBridge.install("mc");
        CoreBridge.tick("mc");
        CoreBridge.tick("mc");
        assertEquals(1, adapter.installs);
        assertEquals(2, adapter.ticks);
    }

    @Test
    void patchAndHookInteroperate() {
        // Both modules expose the same class name through their own class loaders in tests;
        // just make sure the agent's patcher accepts a hook spec for a non-existent class gracefully.
        byte[] bytes = new byte[0];
        assertNull(BytecodePatcher.patch(bytes, Collections.singletonList(
                new HookSpec("test/Nope", "tick", "()V", HookSpec.Point.ENTRY, "clientTick", "(Ljava/lang/Object;)V", new int[]{0}, false))));
    }
}
