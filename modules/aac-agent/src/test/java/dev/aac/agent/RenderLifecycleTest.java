package dev.aac.agent;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.*;

class RenderLifecycleTest {
    public static class Renderer {
        public String stage;
        public void world(int pass, float partial, long nanos) {
            stage = "terrain";
            stage = "hand";
        }
        public boolean side(Object world, Object neighbor, Object face) {
            return face != null;
        }
        public boolean entity(Object entity) {
            try {
                if (entity instanceof Runnable) ((Runnable) entity).run();
                return true;
            } catch (IllegalArgumentException handled) {
                return false;
            }
        }
    }

    @Test
    void sidePlansUseMappedOwnersAndArguments() {
        for (dev.aac.api.Namespace namespace : Arrays.asList(dev.aac.api.Namespace.NAMED,
                dev.aac.api.Namespace.SRG, dev.aac.api.Namespace.OBF)) {
            HookPlan.Target target = HookPlan.xraySides1889(namespace).get(0);
            assertTrue(AacAgent.buildSpecs().get(target.owner).stream().anyMatch(h ->
                    h.hookName.equals(HookSpec.EXPOSE_SIDE) && h.methodName.equals(target.method)
                    && h.descriptor.equals(target.descriptor) && Arrays.equals(h.objectArgs, new int[]{1, 2})));
        }
    }

    @Test
    void executesWorldStageAndBalancesImplicitThrowsWithoutStealingHostHandlers() throws Exception {
        String name = Renderer.class.getName();
        byte[] original;
        try (java.io.InputStream bytes = Renderer.class.getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[1024];
            int n;
            while ((n = bytes.read(buffer)) >= 0) out.write(buffer, 0, n);
            original = out.toByteArray();
        }
        String owner = new ClassReader(original).getClassName();
        String signature = "(Ljava/lang/Object;)Z";
        byte[] patched = BytecodePatcher.patch(original, Arrays.asList(
                HookSpec.exposeSide(owner, "side", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Z"),
                HookSpec.env(owner, "world", "(IFJ)V", Hooks.WORLD_RENDER, 0),
                HookSpec.env(owner, "entity", signature, Hooks.RENDER_ENTITY, 1),
                HookSpec.ret(owner, "entity", signature, Hooks.RENDER_ENTITY_RETURN, 1)));
        Class<?> type = new ClassLoader(null) {
            Class<?> define() { return defineClass(name, patched, 0, patched.length); }
        }.define();
        Object renderer = type.getDeclaredConstructor().newInstance();
        List<String> calls = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        Object oldBlock = System.getProperties().remove(Hooks.BLOCK_CANCEL_KEY);
        Object previous = System.getProperties().get(Hooks.RUNTIME_KEY);
        try {
            Hooks.attach((BiConsumer<String, Object>) (hook, arg) -> {
                calls.add(hook);
                args.add(arg);
                if ("worldGeometry".equals(hook)) {
                    try {
                        assertEquals("terrain", type.getField("stage").get(renderer));
                    } catch (ReflectiveOperationException failure) {
                        throw new AssertionError(failure);
                    }
                }
            });
            java.lang.reflect.Method side = type.getMethod("side", Object.class, Object.class, Object.class);
            assertEquals(false, side.invoke(renderer, renderer, 1, null));
            System.getProperties().put(Hooks.BLOCK_CANCEL_KEY,
                    (java.util.function.BiPredicate<Object, Object>) (w, pos) -> w == renderer && pos.equals(1));
            assertEquals(true, side.invoke(renderer, renderer, 1, null));
            assertEquals(false, side.invoke(renderer, renderer, 2, null));
            assertEquals(true, side.invoke(renderer, renderer, 2, 3));
            assertEquals(false, side.invoke(renderer, renderer, null, null));
            System.getProperties().put(Hooks.BLOCK_CANCEL_KEY, new Object());
            assertEquals(false, side.invoke(renderer, renderer, 1, null));
            type.getMethod("world", int.class, float.class, long.class).invoke(renderer, 0, 0.25f, 0L);
            assertEquals("hand", type.getField("stage").get(renderer));
            assertEquals(Arrays.asList("worldRender", "worldGeometry"), calls);
            assertEquals(Arrays.asList(renderer, 0.25f), args);

            java.lang.reflect.Method draw = type.getMethod("entity", Object.class);
            RuntimeException failure = new IllegalStateException();
            Runnable broken = () -> { throw failure; };
            assertSame(failure, assertThrows(InvocationTargetException.class,
                    () -> draw.invoke(renderer, broken)).getCause());
            assertSame(broken, args.get(2));
            assertSame(broken, args.get(3));
            assertEquals(false, draw.invoke(renderer, (Runnable) () -> { throw new IllegalArgumentException(); }));
            assertEquals(true, draw.invoke(renderer, new Object()));
            assertEquals(Arrays.asList("renderEntity", "renderEntityReturn", "renderEntity", "renderEntityReturn",
                    "renderEntity", "renderEntityReturn"), calls.subList(2, calls.size()));
        } finally {
            if (oldBlock == null) System.getProperties().remove(Hooks.BLOCK_CANCEL_KEY);
            else System.getProperties().put(Hooks.BLOCK_CANCEL_KEY, oldBlock);
            if (previous == null) Hooks.detach();
            else System.getProperties().put(Hooks.RUNTIME_KEY, previous);
        }
    }
}
