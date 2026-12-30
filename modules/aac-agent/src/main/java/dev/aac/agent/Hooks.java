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
 * self-contained dispatcher at each hook site that reads a {@link BiConsumer} for
 * notifications or an independent {@link Function} for cancellation decisions from
 * {@link System#getProperties()}. The shared runtime instance is therefore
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
    public static final String RENDER_BLOCK_CANCEL = "renderBlockCancel";
    public static final String RENDER_ENTITY = "renderEntity";
    public static final String RENDER_ENTITY_RETURN = "renderEntityReturn";
    public static final String WORLD_RENDER = "worldRender";
    public static final String MOUSE_OVER_RETURN = "mouseOverReturn";
    public static final String MOVE_INPUT_RETURN = "moveInputReturn";
    public static final String PACKET_SEND = "packetSend";
    public static final String PACKET_CANCEL = "packetCancel";
    public static final String PACKET_RECEIVE = "packetReceive";
    public static final String CHAT_RECEIVE = "chatReceive";
    public static final String RUNTIME_KEY = reconstruct(new int[]{97, 97, 99, 46, 114, 117, 110, 116, 105, 109, 101});
    public static final String PACKET_SEND_KEY = reconstruct(new int[]{97, 97, 99, 46, 112, 97, 99, 107, 101, 116, 83, 101, 110, 100});
    public static final String PACKET_CANCEL_KEY = reconstruct(new int[]{97, 97, 99, 46, 112, 97, 99, 107, 101, 116, 67, 97, 110, 99, 101, 108});
    public static final String PACKET_RECEIVE_KEY = reconstruct(new int[]{97, 97, 99, 46, 112, 97, 99, 107, 101, 116, 82, 101, 99, 101, 105, 118, 101});
    public static final String CHAT_RECEIVE_KEY = reconstruct(new int[]{97, 97, 99, 46, 99, 104, 97, 116, 82, 101, 99, 101, 105, 118, 101});
    public static final String CHAT_KEY = reconstruct(new int[]{97, 97, 99, 46, 99, 104, 97, 116});
    public static final String BLOCK_CANCEL_KEY = reconstruct(new int[]{97, 97, 99, 46, 98, 108, 111, 99, 107, 67, 97, 110, 99, 101, 108});
    public static final String FOCUS_KEY = reconstruct(new int[]{97, 97, 99, 46, 102, 111, 99, 117, 115});
    public static final String FOCUS_CANCEL = "focusCancel";

    private static final List<String> LOG = Collections.synchronizedList(new ArrayList<String>());
    private static volatile boolean logging;

    private Hooks() {}

    public static String reconstruct(int[] codes) {
        char[] chars = new char[codes.length];
        for (int i = 0; i < codes.length; i++) chars[i] = (char) codes[i];
        return new String(chars);
    }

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

    public static void packetSend(Object packet) {
        dispatch(PACKET_SEND, packet);
    }

    /** Called before EntityRenderer#getMouseOver(float) returns with the renderer instance. */
    public static void mouseOverReturn(Object renderer) {
        dispatch(MOUSE_OVER_RETURN, renderer);
    }

    /** Called at the return of MovementInputFromOptions#updatePlayerMoveState()V. */
    public static void moveInputReturn(Object movementInput) {
        dispatch(MOVE_INPUT_RETURN, movementInput);
    }

    /** True skips the body of the single-argument sendPacket method. */
    public static boolean packetCancel(Object packet) {
        return shouldCancel(PACKET_CANCEL_KEY, PACKET_CANCEL, packet);
    }

    /** Receives the S02PacketChat object on each handleChat entry. */
    public static void packetReceive(Object packet) {
        dispatch(PACKET_RECEIVE, packet);
    }

    /** True skips the body of the inbound handleChat method. */
    public static boolean chatReceive(Object packet) {
        return shouldCancel(CHAT_RECEIVE_KEY, CHAT_RECEIVE, packet);
    }

    static String notificationKey(String name) {
        if (PACKET_SEND.equals(name)) return PACKET_SEND_KEY;
        if (PACKET_RECEIVE.equals(name)) return PACKET_RECEIVE_KEY;
        return RUNTIME_KEY;
    }

    /** Applies the isolated chat decision function; failures always allow normal chat. */
    public static boolean chatSend(String message) {
        return shouldCancel(CHAT_KEY, "chatSend", message);
    }

    /** True skips the original renderBlock body and makes it return false. */
    public static boolean blockCancel(Object state) {
        return shouldCancel(BLOCK_CANCEL_KEY, RENDER_BLOCK_CANCEL, state);
    }

    @SuppressWarnings("unchecked")
    private static boolean shouldCancel(String key, String hook, Object arg) {
        try {
            Object runtime = System.getProperties().get(key);
            return runtime instanceof Function && Boolean.TRUE.equals(((Function<Object, ?>) runtime).apply(arg));
        } catch (Throwable t) {
            AgentLog.error("hook " + hook + " failed", t);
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

    /** Dispatches the Entity argument before each normal return from RenderManager#doRenderEntity. */
    public static void renderEntityReturn(Object entity) {
        dispatch(RENDER_ENTITY_RETURN, entity);
    }

    /** Entry dispatch from EntityRenderer#renderWorldPass(IFJ)V with the renderer instance. */
    public static void worldRender(Object renderer) {
        dispatch(WORLD_RENDER, renderer);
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
        try {
            Object rt = System.getProperties().get(notificationKey(name));
            if (!(rt instanceof BiConsumer)) return;
            ((BiConsumer<Object, Object>) rt).accept(name, arg);
        } catch (Throwable t) {
            AgentLog.error("hook " + name + " failed", t);
        }
    }
}
