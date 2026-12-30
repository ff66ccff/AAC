package dev.aac.game;

import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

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
        default void onRenderEntityReturn(Object entity) {}
        /** Called from EntityRenderer#renderWorldPass inside the 3D world pass. */
        default void onWorldRender(Object renderer) {}
        /** Called before EntityRenderer#getMouseOver(float) returns, allowing reach extension. */
        default void onMouseOver(Object renderer) {}
        /** Called after MovementInputFromOptions updates raw movement input. */
        default void onMoveInput(Object movementInput) {}
        default void onPacketSend(Object packet) {}
        default boolean cancelPacketSend(Object packet) { return false; }
        default void onPacketReceive(Object packet) {}
        default boolean filterReceivedChat(Object packet) { return false; }
    }

    private static volatile Object adapter;
    private static volatile Method installMethod;
    private static volatile Method tickMethod;
    private static volatile Method overlayMethod;
    private static volatile boolean installed;
    private static final String BLOCK_CANCEL_KEY = keyFromCodes(new int[]{97, 97, 99, 46, 98, 108, 111, 99, 107, 67, 97, 110, 99, 101, 108});
    private static final String PACKET_CANCEL_KEY = keyFromCodes(new int[]{97, 97, 99, 46, 112, 97, 99, 107, 101, 116, 67, 97, 110, 99, 101, 108});
    private static final String CHAT_KEY = keyFromCodes(new int[]{97, 97, 99, 46, 99, 104, 97, 116});
    private static final String CHAT_RECEIVE_KEY = keyFromCodes(new int[]{97, 97, 99, 46, 99, 104, 97, 116, 82, 101, 99, 101, 105, 118, 101});
    private static final String FOCUS_KEY = keyFromCodes(new int[]{97, 97, 99, 46, 102, 111, 99, 117, 115});
    private static final String PROPERTY_PREFIX = keyFromCodes(new int[]{97, 97, 99, 46});

    private static String keyFromCodes(int[] codes) {
        char[] chars = new char[codes.length];
        for (int i = 0; i < codes.length; i++) chars[i] = (char) codes[i];
        return new String(chars);
    }
    private static final ConcurrentHashMap<Class<?>, Method> BLOCK_METHODS = new ConcurrentHashMap<Class<?>, Method>();
    private static final ConcurrentHashMap<Class<?>, Method> REGISTRY_METHODS = new ConcurrentHashMap<Class<?>, Method>();
    private static final ConcurrentHashMap<Class<?>, Method> UNLOCALIZED_METHODS = new ConcurrentHashMap<Class<?>, Method>();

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
        boolean cbClient = minecraft != null
                && CbNames.isCheatBreakerClass(minecraft.getClass().getName());
        if (!cbClient) {
            installPacketListener("packetSend", CoreBridge::packetSend);
            installPacketListener("packetReceive", CoreBridge::packetReceive);
            try {
                System.getProperties().putIfAbsent(PACKET_CANCEL_KEY,
                        (java.util.function.Function<Object, Boolean>) CoreBridge::cancelPacketSend);
            } catch (Throwable ignored) {
            }
            try {
                System.getProperties().putIfAbsent(CHAT_RECEIVE_KEY,
                        (java.util.function.Function<Object, Boolean>) CoreBridge::filterReceivedChat);
            } catch (Throwable ignored) {
            }
        }
        try {
            if (!cbClient && System.getProperties().get(BLOCK_CANCEL_KEY) == null) {
                System.getProperties().put(BLOCK_CANCEL_KEY,
                        (java.util.function.Function<Object, Boolean>) CoreBridge::shouldCancelBlockRender);
            }
        } catch (Throwable ignored) {
        }
        try {
            if (System.getProperties().get(FOCUS_KEY) == null) {
                System.getProperties().put(FOCUS_KEY,
                        (java.util.function.Function<Object, Boolean>) arg -> OverlayRenderer.menuOpen);
            }
        } catch (Throwable ignored) {
        }
        // Local chat commands: the agent hook calls this Function<String, Boolean>; true cancels
        // the outgoing chat packet. Installed before the adapter so early chat is still handled.
        try {
            if (System.getProperties().get(CHAT_KEY) == null) {
                System.getProperties().put(CHAT_KEY, new java.util.function.Function<String, Boolean>() {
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
                String bridgeName = CbNames.isCheatBreakerClass(minecraft.getClass().getName())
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

    // Network notifications have independent property slots and no cancellation result.
    private static void installPacketListener(String hook, java.util.function.Consumer<Object> handler) {
        try {
            BiConsumer<Object, Object> listener = (name, packet) -> {
                if (hook.equals(name)) handler.accept(packet);
            };
            System.getProperties().putIfAbsent(PROPERTY_PREFIX + hook, listener);
        } catch (Throwable ignored) {
        }
    }

    /** Returns true when an enabled in-world Xray module excludes this block state. */
    public static boolean shouldCancelBlockRender(Object state) {
        if (state == null) return false;
        try {
            dev.aac.core.RootState root = dev.aac.core.RootState.get();
            Object raw = root.modules().get("xray");
            if (!(raw instanceof dev.aac.core.modules.XrayModule)) return false;
            dev.aac.core.modules.XrayModule xray = (dev.aac.core.modules.XrayModule) raw;
            dev.aac.core.game.GameApi game = root.game();
            if (!xray.isEnabled() || game == null || !game.inWorld()) return false;

            Object block = invokeCached(state, BLOCK_METHODS, "getBlock");
            if (block == null) return false;
            String id = registryId(block);
            if (id == null || id.isEmpty()) {
                Object legacy = invokeCached(block, UNLOCALIZED_METHODS, "getUnlocalizedName");
                id = legacyId(legacy == null ? null : String.valueOf(legacy));
            }
            if (id == null) return false;
            return !xray.shouldShow(id, true);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String registryId(Object block) {
        Object value = invokeCached(block, REGISTRY_METHODS, "getRegistryName");
        if (value == null) return null;
        String id = String.valueOf(value);
        return id.indexOf(':') >= 0 ? dev.aac.core.modules.render.XrayModel.normalizeId(id) : null;
    }

    private static String legacyId(String name) {
        if (name == null) return null;
        String n = name;
        if (n.startsWith("tile.")) n = n.substring(5);
        if (n.startsWith("minecraft:")) return dev.aac.core.modules.render.XrayModel.normalizeId(n);
        String[] ores = {"diamond", "iron", "gold", "coal", "emerald", "redstone", "lapis"};
        for (String ore : ores) {
            if (("ore" + Character.toUpperCase(ore.charAt(0)) + ore.substring(1)).equals(n)) {
                return "minecraft:" + ore + "_ore";
            }
        }
        if (n.indexOf(':') >= 0) return dev.aac.core.modules.render.XrayModel.normalizeId(n);
        return n.isEmpty() ? null : dev.aac.core.modules.render.XrayModel.normalizeId("minecraft:" + n);
    }

    private static Object invokeCached(Object target, ConcurrentHashMap<Class<?>, Method> cache, String name) {
        if (target == null) return null;
        Class<?> type = target.getClass();
        Method method = cache.get(type);
        if (method == null) {
            method = findNoArg(type, name);
            if (method != null) cache.putIfAbsent(type, method);
        }
        if (method == null) return null;
        try { return method.invoke(target); } catch (Throwable ignored) { return null; }
    }

    private static Method findNoArg(Class<?> type, String name) {
        String owner = "getBlock".equals(name) ? "net/minecraft/block/state/IBlockState" : "net/minecraft/block/Block";
        String descriptor = "getBlock".equals(name)
                ? "()Lnet/minecraft/block/Block;" : "getRegistryName".equals(name)
                ? "()Lnet/minecraft/util/ResourceLocation;" : "()Ljava/lang/String;";
        java.util.LinkedHashSet<String> candidates = new java.util.LinkedHashSet<String>();
        candidates.add(name);
        try {
            String srg = dev.aac.mapping.Mappings.forSrg("1.8.9").methodName(owner, name, descriptor);
            String obf = dev.aac.mapping.Mappings.forObf("1.8.9").methodName(owner, name, descriptor);
            if (srg != null) candidates.add(srg);
            if (obf != null) candidates.add(obf);
        } catch (Throwable ignored) { }
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (String candidate : candidates) {
                try {
                    Method m = c.getDeclaredMethod(candidate);
                    m.setAccessible(true);
                    return m;
                } catch (Throwable ignored) { }
            }
        }
        return null;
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

    /** Forwards the world render pass hook to the adapter. */
    public static void worldRender(Object renderer) {
        notifyAdapter(renderer, Adapter::onWorldRender);
    }

    /** Forwards the getMouseOver return hook to the adapter. */
    public static void mouseOver(Object renderer) {
        notifyAdapter(renderer, Adapter::onMouseOver);
    }

    /** Forwards the movement input return hook to the adapter. */
    public static void moveInput(Object movementInput) {
        notifyAdapter(movementInput, Adapter::onMoveInput);
    }

    public static void renderEntity(Object entity) {
        notifyAdapter(entity, Adapter::onRenderEntity);
    }

    public static void renderEntityReturn(Object entity) {
        notifyAdapter(entity, Adapter::onRenderEntityReturn);
    }

    public static void packetSend(Object packet) {
        notifyAdapter(packet, Adapter::onPacketSend);
    }

    public static boolean cancelPacketSend(Object packet) {
        Object a = adapter;
        if (packet == null || !(a instanceof Adapter)) return false;
        try {
            return ((Adapter) a).cancelPacketSend(packet);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void packetReceive(Object packet) {
        notifyAdapter(packet, Adapter::onPacketReceive);
    }

    public static boolean filterReceivedChat(Object packet) {
        Object a = adapter;
        if (packet == null || !(a instanceof Adapter)) return false;
        try {
            return ((Adapter) a).filterReceivedChat(packet);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void notifyAdapter(Object argument, BiConsumer<Adapter, Object> callback) {
        Object a = adapter;
        if (argument == null || !(a instanceof Adapter)) return;
        try {
            callback.accept((Adapter) a, argument);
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
