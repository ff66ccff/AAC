package dev.aac.game;

import java.lang.reflect.Method;

/**
 * Bridge between the game runtime and the version independent core. The 1.8.9 game bridge
 * ({@link VanillaBridge}) is installed lazily on the first client tick, looked up through
 * the class loader of the Minecraft object so it always resolves to the same copy of the
 * adapter interface.
 */
public final class CoreBridge {
    public interface Adapter {
        void install(Object minecraft);
        void tick(Object minecraft);
        /** Called from the GuiIngame overlay hook with the GuiIngame instance. */
        default void renderOverlay(Object guiIngame) {}
        default void onRenderBlock(Object blockState) {}
        default void onRenderBlockPos(Object blockPos) {}
        default void onRenderEntity(Object entity) {}
    }

    private static volatile Object adapter;
    private static volatile Method installMethod;
    private static volatile Method tickMethod;
    private static volatile Method overlayMethod;
    private static volatile boolean installed;

    private CoreBridge() {}

    /** Direct registration (used by tests and by game-side code that shares the loader). */
    public static void setAdapter(Adapter a) {
        adapter = a;
        installMethod = null;
        tickMethod = null;
        overlayMethod = null;
        if (a != null) {
            try {
                installMethod = a.getClass().getMethod("install", Object.class);
                tickMethod = a.getClass().getMethod("tick", Object.class);
                overlayMethod = a.getClass().getMethod("renderOverlay", Object.class);
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Lazy reflective registration of {@code dev.aac.game.VanillaBridge} for the given MC object.
     * The bridge is loaded through CoreBridge's own loader (bootstrap / system, where the agent
     * jar lives) rather than the Minecraft class's loader: host loaders such as Lunar's Genesis
     * loader may hide foreign classes, cache stale copies of them or bake them into a cache.
     */
    public static void install(Object minecraft) {
        if (installed) return;
        installed = true;
        // Local chat commands: the agent hook calls this Function<String, Boolean>; true cancels
        // the outgoing chat packet. Installed before the adapter so early chat is still handled.
        try {
            if (System.getProperties().get("aac.chat") == null) {
                System.getProperties().put("aac.chat", new java.util.function.Function<String, Boolean>() {
                    @Override public Boolean apply(String message) {
                        try {
                            return Boolean.valueOf(dev.aac.core.RootState.get().handleChatMessage(message));
                        } catch (Throwable t) {
                            return Boolean.FALSE;
                        }
                    }
                });
            }
        } catch (Throwable ignored) {
        }
        if (adapter == null && minecraft != null) {
            try {
                String bridgeName = "IlIIIlIlIllIllIllIIllIlIl".equals(minecraft.getClass().getName())
                        ? "dev.aac.game.CbBridge" : "dev.aac.game.VanillaBridge";
                Class<?> bridge = Class.forName(bridgeName, true, CoreBridge.class.getClassLoader());
                Object instance = bridge.getDeclaredConstructor().newInstance();
                adapter = instance;
                installMethod = bridge.getMethod("install", Object.class);
                tickMethod = bridge.getMethod("tick", Object.class);
                overlayMethod = bridge.getMethod("renderOverlay", Object.class);
            } catch (Throwable ignored) {
                adapter = null;
            }
        }
        if (adapter != null && installMethod != null) {
            try {
                installMethod.invoke(adapter, minecraft);
            } catch (Throwable ignored) {
            }
        }
    }

    public static void tick(Object minecraft) {
        Object a = adapter;
        Method m = tickMethod;
        if (a == null || m == null) return;
        try {
            m.invoke(a, minecraft);
        } catch (Throwable ignored) {
        }
    }

    /** Forwards the HUD overlay hook to the adapter (no-op when no bridge is installed). */
    public static void overlay(Object guiIngame) {
        Object a = adapter;
        Method m = overlayMethod;
        if (a == null || m == null) return;
        try {
            m.invoke(a, guiIngame);
        } catch (Throwable ignored) {
        }
    }

    // Both registration paths share this loader's Adapter. Avoid reflective calls per block/entity.
    public static void renderBlock(Object blockState) {
        Object a = adapter;
        if (blockState == null || !(a instanceof Adapter)) return;
        try {
            ((Adapter) a).onRenderBlock(blockState);
        } catch (Throwable ignored) {
        }
    }

    public static void renderBlockPos(Object blockPos) {
        Object a = adapter;
        if (blockPos == null || !(a instanceof Adapter)) return;
        try {
            ((Adapter) a).onRenderBlockPos(blockPos);
        } catch (Throwable ignored) {
        }
    }

    public static void renderEntity(Object entity) {
        Object a = adapter;
        if (entity == null || !(a instanceof Adapter)) return;
        try {
            ((Adapter) a).onRenderEntity(entity);
        } catch (Throwable ignored) {
        }
    }

    public static boolean installed() {
        return installed;
    }

    public static Object adapter() {
        return adapter;
    }
}
