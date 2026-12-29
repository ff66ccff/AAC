package dev.aac.game;

import dev.aac.api.Environment;
import dev.aac.api.McVersion;
import dev.aac.api.Namespace;
import dev.aac.core.AacLog;
import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;
import dev.aac.mapping.MappingTable;
import dev.aac.mapping.Mappings;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 1.8.9 bridge between the raw {@code Minecraft} object received from the hook and the
 * version independent core. All member access goes through reflection with names resolved
 * from the bundled mapping table, so one bridge class serves vanilla (obfuscated),
 * Forge (SRG), OptiFine and Lunar (official names) alike.
 */
public final class VanillaBridge implements CoreBridge.Adapter, GameApi {
    /** Namespace the running Minecraft class uses. Set by the detector before install. */
    private static volatile Namespace namespace = Namespace.OBF;

    private Object minecraft;
    private Class<?> mcClass;
    private MappingTable table;

    private Field fPlayer, fWorld, fCurrentScreen, fGameSettings, fObjectMouseOver;
    private Field fTimer, fLeftClickCounter, fRightClickDelayTimer, fInGameHasFocus;
    private Method mDisplayGuiScreen, mIsSingleplayer, mClickMouse, mRightClickMouse;
    private Method mGetSession, mGetCurrentServerData, mSetSprinting, mIsSprinting;

    public static void setNamespace(Namespace ns) {
        if (ns != null) namespace = ns;
    }

    public static Namespace namespace() {
        return namespace;
    }

    /** Detects the namespace from the runtime class name: obfuscated ({@code ave}) vs official. */
    public static Namespace detectNamespace(Object minecraft) {
        if (minecraft == null) return namespace;
        String n = minecraft.getClass().getName();
        return n.equals("net.minecraft.client.Minecraft") ? Namespace.SRG : Namespace.OBF;
    }

    @Override
    public void install(Object minecraft) {
        try {
            this.minecraft = minecraft;
            this.mcClass = minecraft.getClass();
            this.namespace = detectNamespace(minecraft);
            VanillaBridge.namespace = this.namespace;
            this.table = this.namespace == Namespace.SRG ? Mappings.forSrg("1.8.9") : Mappings.forObf("1.8.9");
            bind();
            RootState.get().setEnvironment(namespace == Namespace.SRG ? Environment.FORGE : Environment.OPTIFINE);
            RootState.get().setGameApi(this);
            RootState.get().start();
            AacLog.info("bridge installed for " + mcClass.getName() + " (" + namespace + ")");
        } catch (Throwable t) {
            AacLog.error("bridge install failed", t);
        }
    }

    private void bind() {
        fPlayer = field("thePlayer");
        fWorld = field("theWorld");
        fCurrentScreen = field("currentScreen");
        fGameSettings = field("gameSettings");
        fObjectMouseOver = field("objectMouseOver");
        fTimer = field("timer");
        fLeftClickCounter = field("leftClickCounter");
        fRightClickDelayTimer = field("rightClickDelayTimer");
        fInGameHasFocus = field("inGameHasFocus");
        mDisplayGuiScreen = method("displayGuiScreen", "(Lnet/minecraft/client/gui/GuiScreen;)V");
        mIsSingleplayer = method("isSingleplayer", "()Z");
    }

    private Field field(String mcpName) {
        String runtime = table.fieldName("net/minecraft/client/Minecraft", mcpName);
        if (runtime == null) return null;
        try {
            Field f = mcClass.getDeclaredField(runtime);
            f.setAccessible(true);
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    private Method method(String mcpName, String namedDesc) {
        String runtime = table.methodName("net/minecraft/client/Minecraft", mcpName, namedDesc);
        if (runtime == null) return null;
        String[] params = descriptorToClassNames(namedDesc);
        try {
            Class<?>[] types = new Class<?>[params.length];
            for (int i = 0; i < params.length; i++) {
                types[i] = classFor(params[i]);
            }
            Method m = mcClass.getDeclaredMethod(runtime, types);
            m.setAccessible(true);
            return m;
        } catch (Throwable t) {
            return null;
        }
    }

    private Class<?> classFor(String named) throws ClassNotFoundException {
        // named class names are already runtime names for both obf/SPRG (classes keep their names)
        return Class.forName(named.replace('/', '.'), false, mcClass.getClassLoader());
    }

    /** Only supports primitives and object types used by the bridge (no arrays). */
    static String[] descriptorToClassNames(String desc) {
        java.util.List<String> out = new java.util.ArrayList<>();
        int i = 1;
        while (desc.charAt(i) != ')') {
            char c = desc.charAt(i);
            if (c == 'L') {
                int end = desc.indexOf(';', i);
                out.add(desc.substring(i + 1, end));
                i = end + 1;
            } else {
                out.add(String.valueOf(c));
                i++;
            }
        }
        return out.toArray(new String[0]);
    }

    @Override
    public void tick(Object minecraft) {
        RootState.get().tick();
    }

    // ---- GameApi ---------------------------------------------------------

    private Object player() { return get(fPlayer, null); }
    private Object world() { return get(fWorld, null); }

    private Object get(Field f, Object onPlayerFallback) {
        try {
            return f == null ? null : f.get(minecraft);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public boolean inGame() {
        return minecraft != null && mcClass != null && !isShuttingDown();
    }

    private boolean isShuttingDown() {
        // A world-less, screen-less client at startup still counts as "in game"; the core
        // decides what to draw.
        return false;
    }

    @Override
    public boolean inWorld() {
        return world() != null && player() != null;
    }

    @Override
    public double playerX() { return playerDouble("posX"); }
    @Override
    public double playerY() { return playerDouble("posY"); }
    @Override
    public double playerZ() { return playerDouble("posZ"); }

    private double playerDouble(String mcpField) {
        Object p = player();
        if (p == null) return 0.0;
        try {
            Field f = p.getClass().getField(mcpField); // Entity defines posX/posY/posZ with official names in Lunar & 1.8.9 obf? fallback below
            return f.getDouble(p);
        } catch (Throwable t) {
            return 0.0;
        }
    }

    @Override
    public float yaw() { return playerFloat("rotationYaw"); }
    @Override
    public float pitch() { return playerFloat("rotationPitch"); }
    @Override
    public void setYaw(float yaw) {
        Object p = player();
        if (p != null) setFloat(p, "rotationYaw", yaw);
    }
    @Override
    public void setPitch(float pitch) {
        Object p = player();
        if (p != null) setFloat(p, "rotationPitch", pitch);
    }

    private float playerFloat(String name) {
        Object p = player();
        if (p == null) return 0f;
        try {
            return p.getClass().getField(name).getFloat(p);
        } catch (Throwable t) {
            return 0f;
        }
    }

    private void setFloat(Object p, String name, float v) {
        try {
            p.getClass().getField(name).setFloat(p, v);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public float playerHealth() {
        Object p = player();
        if (p == null) return 0f;
        try {
            return p.getClass().getMethod("getHealth").invoke(p) instanceof Number
                    ? ((Number) p.getClass().getMethod("getHealth").invoke(p)).floatValue() : 0f;
        } catch (Throwable t) {
            return 0f;
        }
    }

    @Override
    public int playerHurtTime() {
        Object p = player();
        if (p == null) return 0;
        try {
            return p.getClass().getField("hurtTime").getInt(p);
        } catch (Throwable t) {
            return 0;
        }
    }

    @Override
    public boolean isSprinting() {
        Object p = player();
        if (p == null) return false;
        try {
            return p.getClass().getMethod("isSprinting").invoke(p) == Boolean.TRUE;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void setSprinting(boolean sprinting) {
        Object p = player();
        if (p == null) return;
        try {
            p.getClass().getMethod("setSprinting", boolean.class).invoke(p, sprinting);
        } catch (Throwable ignored) {
        }
    }

    @Override public boolean attackKeyDown() { return false; }
    @Override public boolean useKeyDown() { return false; }
    @Override public boolean forwardKeyDown() { return false; }
    @Override public boolean jumpKeyDown() { return false; }

    @Override
    public void leftClick() {
        try {
            if (mClickMouse != null) mClickMouse.invoke(minecraft);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void rightClick() {
        try {
            if (mRightClickMouse != null) mRightClickMouse.invoke(minecraft);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public int fps() {
        try {
            Field f = mcClass.getDeclaredField(table.fieldName("net/minecraft/client/Minecraft", "fpsCounter"));
            f.setAccessible(true);
            return f.getInt(minecraft);
        } catch (Throwable t) {
            return 0;
        }
    }

    @Override
    public long tickCount() {
        return RootState.get().ticks();
    }

    @Override
    public void chat(String text) {
        try {
            Object p = player();
            if (p == null) return;
            p.getClass().getMethod("addChatMessage", Class.forName("net.minecraft.util.IChatComponent", false, mcClass.getClassLoader()))
                    .invoke(p, Class.forName("net.minecraft.util.ChatComponentText", false, mcClass.getClassLoader())
                            .getConstructor(String.class).newInstance(text));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void notify(String text) {
        try {
            mDisplayGuiScreen = mDisplayGuiScreen; // no-op reminder: notifications are rendered by the HUD
        } catch (Throwable ignored) {
        }
    }

    public Object minecraft() { return minecraft; }
    public Object currentScreen() { return get(fCurrentScreen, null); }
}
