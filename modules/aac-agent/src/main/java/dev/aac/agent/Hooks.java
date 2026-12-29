package dev.aac.agent;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Hook entry points for direct invocation from tests and from callers that share the AAC
 * class loader.
 *
 * <p>Patched game classes do not call this class at all: {@link BytecodePatcher} injects a
 * self-contained private static dispatcher into each patched class that reads the runtime
 * object from {@link System#getProperties()} key {@code aac.runtime} and calls it as a
 * {@link BiConsumer} of {@code (hookName, arg)}. The shared runtime instance is therefore
 * kept in a JVM-global slot rather than in a static field, and the hook site needs no AAC
 * class to resolve in the host's class loader (Lunar's Genesis loader bakes classes and may
 * keep stale copies of foreign classes).</p>
 */
public final class Hooks {
    public static final String CLIENT_TICK = "clientTick";
    public static final String CLIENT_RENDER = "clientRender";
    public static final String GUI_INPUT = "guiInput";
    public static final String GUI_RENDER = "guiRender";
    public static final String RENDER_BLOCK = "renderBlock";
    public static final String RENDER_BLOCK_POS = "renderBlockPos";
    public static final String RENDER_ENTITY = "renderEntity";
    public static final String RUNTIME_KEY = "aac.runtime";
    public static final String CHAT_KEY = "aac.chat";

    private static final List<String> LOG = Collections.synchronizedList(new ArrayList<String>());
    private static volatile boolean logging;

    private Hooks() {}

    /**
     * Registers the runtime object that patched classes dispatch to. Objects that are not a
     * {@link BiConsumer} are wrapped by calling their {@code onHook(String, Object)} method.
     */
    public static void attach(Object runtimeObject) {
        if (runtimeObject == null) {
            System.getProperties().remove(RUNTIME_KEY);
            return;
        }
        System.getProperties().put(RUNTIME_KEY, wrap(runtimeObject));
    }

    public static void detach() {
        System.getProperties().remove(RUNTIME_KEY);
    }

    public static boolean attached() {
        return System.getProperties().get(RUNTIME_KEY) != null;
    }

    public static void setLogging(boolean on) {
        logging = on;
    }

    public static List<String> logSnapshot() {
        synchronized (LOG) {
            return new ArrayList<String>(LOG);
        }
    }

    public static void clientTick(Object minecraft) {
        dispatch(CLIENT_TICK, minecraft);
    }

    public static void clientRender(Object source) {
        dispatch(CLIENT_RENDER, source);
    }

    public static void guiInput(Object screen) {
        dispatch(GUI_INPUT, screen);
    }

    /** Called at the head of {@code GuiIngame#renderGameOverlay(float)} with the GuiIngame instance. */
    public static void guiRender(Object guiIngame) {
        dispatch(GUI_RENDER, guiIngame);
    }

    /** Applies the isolated chat decision function; failures always allow normal chat. */
    @SuppressWarnings("unchecked")
    public static boolean chatSend(String message) {
        Object runtime = System.getProperties().get(CHAT_KEY);
        if (!(runtime instanceof Function)) return false;
        try {
            return Boolean.TRUE.equals(((Function<String, ?>) runtime).apply(message));
        } catch (Throwable t) {
            AgentLog.error("hook chatSend failed", t);
            return false;
        }
    }

    /** Entry dispatch from BlockRendererDispatcher#renderBlock with its IBlockState argument. */
    public static void renderBlock(Object blockState) {
        dispatch(RENDER_BLOCK, blockState);
    }

    /** Entry dispatch from BlockRendererDispatcher#renderBlock with its BlockPos argument. */
    public static void renderBlockPos(Object pos) {
        dispatch(RENDER_BLOCK_POS, pos);
    }

    /** Entry dispatch from RenderManager#doRenderEntity with its Entity argument. */
    public static void renderEntity(Object entity) {
        dispatch(RENDER_ENTITY, entity);
    }

    @SuppressWarnings("unchecked")
    private static BiConsumer<Object, Object> wrap(final Object runtimeObject) {
        if (runtimeObject instanceof BiConsumer) return (BiConsumer<Object, Object>) runtimeObject;
        return new BiConsumer<Object, Object>() {
            @Override
            public void accept(Object name, Object arg) {
                try {
                    Method m = runtimeObject.getClass().getMethod("onHook", String.class, Object.class);
                    m.invoke(runtimeObject, name, arg);
                } catch (Throwable t) {
                    AgentLog.error("hook " + name + " failed", t);
                }
            }
        };
    }

    @SuppressWarnings("unchecked")
    private static void dispatch(String name, Object arg) {
        if (logging) {
            LOG.add(name + ":" + (arg == null ? "null" : arg.getClass().getName()));
            if (LOG.size() > 4096) LOG.remove(0);
        }
        Object rt = System.getProperties().get(RUNTIME_KEY);
        if (!(rt instanceof BiConsumer)) return;
        try {
            ((BiConsumer<Object, Object>) rt).accept(name, arg);
        } catch (Throwable t) {
            AgentLog.error("hook " + name + " failed", t);
        }
    }
}
