package dev.aac.game;

import dev.aac.api.Environment;
import dev.aac.api.Namespace;
import dev.aac.core.AacLog;
import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * CheatBreaker 1.8.9 game bridge. CB ships a fully obfuscated fork whose names change between
 * builds; the names below were identified for build 2026.11.0 (see docs/CB_FINDINGS.md) and
 * every lookup is defensive (a missing member degrades to a default instead of failing).
 *
 * <p>Key bindings are located structurally: the GameSettings class holds KeyBinding objects,
 * each with an int key code and a boolean pressed flag; the binding for a key code is found
 * by scanning the int fields of every KeyBinding instance.</p>
 */
public final class CbBridge implements CoreBridge.Adapter, GameApi {
    private static final String CB_MC = "IlIIIlIlIllIllIllIIllIlIl";
    private static final String CB_ENTITY = "IllIllIIllllIllIIlIllllIl";
    private static final String CB_SETTINGS = "IllIlIlIlIllIlllIIIlIlIll";
    private static final String CB_KEYBIND = "IlIlIIlllIlIIllIlIllIIlII";

    private Object minecraft;
    private Class<?> mcClass;
    private ClassLoader loader;

    private Field fPlayer, fWorld, fScreen, fSettings;
    private Method mClickMouse, mRightClickMouse;
    // Entity fields (declared on the base entity class, inherited by the player).
    private Field fPosX, fPosY, fPosZ, fYaw, fPitch;
    // KeyBinding pressed flag.
    private Field fPressed;
    // Sprint state on the CB entity (setSprinting writes this boolean).
    private Field fSprinting;
    private Method mSetSprinting;
    // GameSettings key binding fields.
    private Field fAttackKey, fUseKey, fForwardKey, fJumpKey;

    private OverlayRenderer overlay;

    @Override
    public void install(Object minecraft) {
        try {
            this.minecraft = minecraft;
            this.mcClass = minecraft.getClass();
            this.loader = mcClass.getClassLoader() != null ? mcClass.getClassLoader() : CbBridge.class.getClassLoader();
            bind();
            overlay = new OverlayRenderer(minecraft, mcClass, loader, new NameResolver(NameResolver.Mode.CB, null), null);
            RootState.get().setEnvironment(Environment.CHEATBREAKER);
            RootState.get().setGameApi(this);
            RootState.get().start();
            wireAimAssist();
            AacLog.info("cb bridge installed: player=" + (fPlayer != null) + " world=" + (fWorld != null)
                    + " screen=" + (fScreen != null) + " click=" + (mClickMouse != null)
                    + " pos=" + (fPosX != null) + " yaw=" + (fYaw != null)
                    + " keys=" + (fAttackKey != null) + "/" + (fForwardKey != null));
        } catch (Throwable t) {
            AacLog.error("cb bridge install failed", t);
        }
    }

    private void bind() {
        fPlayer = field(mcClass, "IlllllIIlIIIlllIIIllIIIII");
        fWorld = field(mcClass, "IllIIlIIllIIlIlIIllIlIIll");
        fScreen = field(mcClass, "IllIllIllIIllllIIlIIIIIlI");
        fSettings = field(mcClass, "IlIIIllIIIlllIllIlIIIIlIl");
        mClickMouse = method(mcClass, "IlllllIIlIIIlllIIIllIIIII");
        mRightClickMouse = method(mcClass, "IlllIlIIIlIIllIIllIllIllI");
        Class<?> entity = classFor(CB_ENTITY);
        if (entity != null) {
            fPosX = field(entity, "IlIIIlIlIIlllIllIlIIIIllI");
            fPosY = field(entity, "IlllllIIllIIllIIIIIllIIIl");
            fPosZ = field(entity, "IllllIlIlIIlIIlIlllIIIIIl");
            fYaw = field(entity, "IlIlIIIIlIIIIIllllIlIIIII");
            fPitch = field(entity, "IlIIIlllIIlllIllllIIllIlI");
            fSprinting = field(entity, "IlIIlIllIllllIlIIIIlIllIl");
            mSetSprinting = methodWith(entity, "IlIIIllIlIlIlllIlIlIIllII", boolean.class);
        }
        Class<?> kb = classFor(CB_KEYBIND);
        if (kb != null) {
            fPressed = field(kb, "IllllIIlIIIlllllIIIlIlIlI");
        }
        bindKeys();
    }

    private void bindKeys() {
        if (fSettings == null) return;
        try {
            Object gs = fSettings.get(minecraft);
            if (gs == null) return;
            // Direct fields used by runTick for attack/use.
            fAttackKey = field(gs.getClass(), "IlIIIlIlIIlllIllIlIIIIllI");
            fUseKey = field(gs.getClass(), "IlllIIllIlIllIlIllIIllIIl");
            bindMovementKeys(gs);
        } catch (Throwable t) {
            AacLog.warn("cb key bindings unavailable: " + t);
        }
    }

    /** Finds forward (W=17) and jump (SPACE=57) bindings by key code among GameSettings fields. */
    private void bindMovementKeys(Object gs) {
        Class<?> kb = classFor(CB_KEYBIND);
        if (kb == null) return;
        for (Field f : allFields(gs.getClass())) {
            if (!kb.isAssignableFrom(f.getType())) continue;
            try {
                f.setAccessible(true);
                Object binding = f.get(gs);
                if (binding == null) continue;
                int code = keyCodeOf(binding);
                if (code == 17 && fForwardKey == null) fForwardKey = f;
                if (code == 57 && fJumpKey == null) fJumpKey = f;
            } catch (Throwable ignored) {
            }
        }
    }

    private int keyCodeOf(Object binding) {
        for (Field f : allFields(binding.getClass())) {
            if (f.getType() != int.class) continue;
            try {
                f.setAccessible(true);
                int v = f.getInt(binding);
                if (v == 17 || v == 57 || v == 30 || v == 31 || v == 32) return v;
            } catch (Throwable ignored) {
            }
        }
        return -1;
    }

    private boolean pressed(Field bindingField) {
        if (bindingField == null || fSettings == null || fPressed == null) return false;
        try {
            Object gs = fSettings.get(minecraft);
            Object kb = gs == null ? null : bindingField.get(gs);
            return kb != null && fPressed.getBoolean(kb);
        } catch (Throwable t) {
            return false;
        }
    }

    private Object mcField(Field f) {
        try {
            return f == null ? null : f.get(minecraft);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public void tick(Object minecraft) {
        RootState.get().tick();
    }

    @Override
    public void renderOverlay(Object receiver) {
        OverlayRenderer o = overlay;
        if (o != null) o.render(receiver);
    }

    private void wireAimAssist() {
        try {
            dev.aac.core.state.AacModule aim = RootState.get().modules().get("aim_assist");
            if (aim instanceof dev.aac.core.modules.AimAssistModule) {
                ((dev.aac.core.modules.AimAssistModule) aim).setTargetProvider(
                        new dev.aac.core.modules.AimAssistModule.TargetProvider() {
                            @Override
                            public double[] target(GameApi game) {
                                return null;
                            }
                        });
            }
        } catch (Throwable ignored) {
        }
    }

    private Object player() { return mcField(fPlayer); }

    // ---- GameApi -----------------------------------------------------------

    @Override public boolean inGame() { return minecraft != null; }

    @Override public boolean inWorld() { return mcField(fWorld) != null && player() != null; }

    @Override public double playerX() { return readDouble(fPosX, player()); }
    @Override public double playerY() { return readDouble(fPosY, player()); }
    @Override public double playerZ() { return readDouble(fPosZ, player()); }
    @Override public float yaw() { return readFloat(fYaw, player()); }
    @Override public float pitch() { return readFloat(fPitch, player()); }

    @Override
    public void setYaw(float yaw) {
        writeFloat(fYaw, player(), yaw);
    }

    @Override
    public void setPitch(float pitch) {
        writeFloat(fPitch, player(), pitch);
    }

    @Override public float playerHealth() { return 20f; }
    @Override public int playerHurtTime() { return 0; }

    @Override
    public boolean isSprinting() {
        Object p = player();
        try {
            return p != null && fSprinting != null && fSprinting.getBoolean(p);
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void setSprinting(boolean sprinting) {
        Object p = player();
        if (p == null) return;
        try {
            if (mSetSprinting != null) {
                mSetSprinting.invoke(p, Boolean.valueOf(sprinting));
            } else if (fSprinting != null) {
                fSprinting.setBoolean(p, sprinting);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override public boolean attackKeyDown() { return pressed(fAttackKey); }
    @Override public boolean useKeyDown() { return pressed(fUseKey); }
    @Override public boolean forwardKeyDown() { return pressed(fForwardKey); }
    @Override public boolean jumpKeyDown() { return pressed(fJumpKey); }

    @Override
    public void leftClick() {
        try {
            if (mClickMouse != null) {
                mClickMouse.invoke(minecraft);
                RootState.get().modules().dispatchAttack(this);
            }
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

    @Override public int fps() { return 0; }
    @Override public long tickCount() { return RootState.get().ticks(); }
    @Override public void chat(String text) { }
    @Override public void notify(String text) { chat(text); }

    // HudSource (CB member names for armor/potions/entities are not resolved yet)
    public java.util.List<EspTarget> espTargets() { return new java.util.ArrayList<EspTarget>(); }
    public double eyeX() { return playerX(); }
    public double eyeY() { return playerY() + 1.62; }
    public double eyeZ() { return playerZ(); }
    public float cameraYaw() { return yaw(); }
    public float cameraPitch() { return pitch(); }
    public float fovDegrees() { return 70f; }

    // ---- reflection helpers ------------------------------------------------

    private Class<?> classFor(String name) {
        try {
            return Class.forName(name, false, loader);
        } catch (Throwable t) {
            return null;
        }
    }

    private static java.util.List<Field> allFields(Class<?> start) {
        java.util.List<Field> out = new java.util.ArrayList<Field>();
        for (Class<?> c = start; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                java.util.Collections.addAll(out, c.getDeclaredFields());
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    private static Field field(Class<?> start, String name) {
        for (Class<?> c = start; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static Method methodWith(Class<?> start, String name, Class<?> param) {
        for (Class<?> c = start; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, param);
                m.setAccessible(true);
                return m;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static Method method(Class<?> start, String name) {
        for (Class<?> c = start; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name);
                m.setAccessible(true);
                return m;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static double readDouble(Field f, Object on) {
        try {
            return f == null || on == null ? 0.0 : f.getDouble(on);
        } catch (Throwable t) {
            return 0.0;
        }
    }

    private static float readFloat(Field f, Object on) {
        try {
            return f == null || on == null ? 0f : f.getFloat(on);
        } catch (Throwable t) {
            return 0f;
        }
    }

    private static void writeFloat(Field f, Object on, float v) {
        try {
            if (f != null && on != null) f.setFloat(on, v);
        } catch (Throwable ignored) {
        }
    }
}
