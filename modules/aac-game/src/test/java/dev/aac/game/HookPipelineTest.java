package dev.aac.game;

import dev.aac.agent.BytecodePatcher;
import dev.aac.agent.HookSpec;
import dev.aac.agent.Hooks;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HookPipelineTest {

    @Test
    void runtimeCountsHooks() {
        GameRuntime rt = GameRuntime.get();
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
    void hooksForwardToRuntime() {
        Hooks.setLogging(true);
        Hooks.clientTick("minecraft");
        Hooks.guiInput("screen");
        Hooks.setLogging(false);
        List<String> log = Hooks.logSnapshot();
        assertTrue(log.contains("clientTick:java.lang.String"));
        assertTrue(log.contains("guiInput:java.lang.String"));
        Hooks.setLogging(true);
        int n = Hooks.logSnapshot().size();
        Hooks.clientTick("minecraft");
        assertEquals(n + 1, Hooks.logSnapshot().size());
        Hooks.setLogging(false);
    }

    @Test
    void bridgeAdapterIsGuarded() {
        CoreBridge.setAdapter(null);
        CoreBridge.install("mc");
        CoreBridge.tick("mc");
        CoreBridge.setAdapter(new CoreBridge.Adapter() {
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
        });
        CoreBridge.install("mc");
        CoreBridge.install("mc");
        CoreBridge.tick("mc");
        CoreBridge.tick("mc");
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
