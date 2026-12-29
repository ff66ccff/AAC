package dev.aac.game;

import dev.aac.api.Environment;
import dev.aac.api.Namespace;
import dev.aac.core.AacLog;
import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * CheatBreaker 1.8.9 game bridge. CB ships a fully obfuscated fork whose names change between
 * builds; the names below were identified for build 2026.11.0 (see docs/CB_FINDINGS.md,
 * docs/CB_FIELDS_MORE.md) and every lookup is defensive (a missing member degrades to a default
 * instead of failing).
 *
 * <p>Key bindings are located structurally: the GameSettings class holds KeyBinding objects,
 * each with an int key code and a boolean pressed flag; the binding for a key code is found
 * by scanning the int fields of every KeyBinding instance.</p>
 */
public final class CbBridge implements CoreBridge.Adapter, GameApi, HudSource {
    private static final String CB_MC = "IlIIIlIlIllIllIllIIllIlIl";
    private static final String CB_ENTITY = "IllIllIIllllIllIIlIllllIl";
    private static final String CB_PLAYER = "IllIIllIlIllllllllIlIlIlI";
    private static final String CB_SETTINGS = "IllIlIlIlIllIlllIIIlIlIll";
    private static final String CB_KEYBIND = "IlIlIIlllIlIIllIlIllIIlII";

    private Object minecraft;
    private Class<?> mcClass;
    private ClassLoader loader;

    private Field fPlayer, fWorld, fScreen, fSettings, fFpsCounter;
    private Method mClickMouse, mRightClickMouse, mGetEntityName;
    // Entity / player fields.
    private Field fPosX, fPosY, fPosZ, fYaw, fPitch;
    private Field fSprinting, fHurtTime, fHealthData;
    private Method mSetSprinting, mHealthGetter;
    // KeyBinding pressed flag and key code getter.
    private Field fPressed;
    private Method mKeyCode;
    // GameSettings key binding fields.
    private Field fAttackKey, fUseKey, fForwardKey, fJumpKey;
    // World near-entity list (best-effort; found by type List on the WorldClient class).
    private Field fWorldEntities;
    private boolean worldBound;

    private OverlayRenderer overlay;

    @Override
    public void install(Object minecraft) {
        try {
            this.minecraft = minecraft;
            this.mcClass = minecraft.getClass();
            this.loader = mcClass.getClassLoader() != null ? mcClass.getClassLoader() : CbBridge.class.getClassLoader();
            bind();
            overlay = new OverlayRenderer(minecraft, mcClass, loader, new NameResolver(NameResolver.Mode.CB, null), this);
            RootState.get().setEnvironment(Environment.CHEATBREAKER);
            RootState.get().setGameApi(this);
            RootState.get().start();
            AacLog.info("cb bridge installed: player=" + (fPlayer != null) + " world=" + (fWorld != null)
                    + " screen=" + (fScreen != null) + " click=" + (mClickMouse != null)
                    + " pos=" + (fPosX != null) + " yaw=" + (fYaw != null)
                    + " keys=" + (fAttackKey != null) + "/" + (fForwardKey != null)
                    + " health=" + (mHealthGetter != null) + " hurt=" + (fHurtTime != null)
                    + " fps=" + (fFpsCounter != null));
        } catch (Throwable t) {
            AacLog.error("cb bridge install failed", t);
        }
    }

    private void bind() {
        fPlayer = field(mcClass, "IlllllIIlIIIlllIIIllIIIII");
        // WorldClient (IlIIIIllIIllIlIllllIlllll) and the current GuiScreen (IlIIIllIlIIIlIIIlIIIlllIl).
        fWorld = field(mcClass, "IllIIIIIIllllIlIIIIIllIIl");
        fScreen = field(mcClass, "IllIIlIIllIIlIlIIllIlIIll");
        fFpsCounter = field(mcClass, "IlIllIIlllllIlIlIlIllIlll");
        // GameSettings (IllIlIlIlIllIlllIIIlIlIll): public MC field verified in docs/CB_KEYBINDING.md.
        fSettings = field(mcClass, "IlIIIllIIIlllIllIlIIIIlIl");
        mClickMouse = method(mcClass, "IlllllIIlIIIlllIIIllIIIII");
        mRightClickMouse = method(mcClass, "IlllIlIIIlIIllIIllIllIllI");
        Class<?> entity = classFor(CB_ENTITY);
        if (entity != null) {
            fPosX = field(entity, "IlIIIlIlIIlllIllIlIIIIllI");
            fPosY = field(entity, "IlllllIIllIIllIIIIIllIIIl");
            fPosZ = field(entity, "IllllIlIlIIlIlIlllIIIIIl");
            fYaw = field(entity, "IlIlIIIIlIIIIIllllIlIIIII");
            fPitch = field(entity, "IlIIIlllIIlllIllllIIllIlI");
            fSprinting = field(entity, "IlIIlIllIllllIlIIIIlIllIl");
            mSetSprinting = methodWith(entity, "IlIIIllIlIlIlllIlIlIIllII", boolean.class);
            // docs/CB_WORLD_ENTITIES.md: Entity.f_() returns the display name; the older
            // IllIllllIIIIIlIIlIllllllI() is only a helper call.
            mGetEntityName = methodWith(entity, "f_", null);
            if (mGetEntityName == null) mGetEntityName = methodWith(entity, "IllIllllIIIIIlIIlIllllllI", null);
        }
        Class<?> kb = classFor(CB_KEYBIND);
        if (kb != null) {
            fPressed = field(kb, "IllllIIlIIIlllllIIIlIlIlI");
            mKeyCode = methodWith(kb, "IlIIIlIllIlIlIlIlIIIIIIll", null);
        }
        Class<?> player = classFor(CB_PLAYER);
        if (player != null) {
            fHurtTime = field(player, "IllllIIIlIIIlIllIIIIIllIl");
            fHealthData = field(player, "IllIlllIIIIIlIIlIIIIlIlIl");
            mHealthGetter = methodWith(player, "IlIlIlIllIlIlllIllIIIlIlI", null);
        }
        bindKeys();
    }

    private void bindKeys() {
        if (fSettings == null) return;
        try {
            Object gs = fSettings.get(minecraft);
            if (gs == null) return;
            Class<?> gsClass = gs.getClass();
            fAttackKey = field(gsClass, "IlIIIlIlIIlllIllIlIIIIllI");
            fUseKey = field(gsClass, "IlIIIllIIIllIlllIlIIIIIlI");
            fForwardKey = field(gsClass, "IlIllIIIllIIlIIllIllIIIIl");
            fJumpKey = field(gsClass, "IlIIlllIIIllIlIIIllIIIlII");
            if (fJumpKey == null) bindMovementKeys(gs);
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
        try {
            if (mKeyCode != null) {
                Object v = mKeyCode.invoke(binding);
                if (v instanceof Number) return ((Number) v).intValue();
            }
        } catch (Throwable ignored) {
        }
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

    @Override
    public float playerHealth() {
        Object p = player();
        if (p == null) return 0f;
        try {
            if (mHealthGetter != null) {
                Object v = mHealthGetter.invoke(p);
                if (v instanceof Number) return ((Number) v).floatValue();
            }
        } catch (Throwable ignored) {
        }
        return 20f;
    }

    @Override
    public int playerHurtTime() {
        Object p = player();
        try {
            return p == null || fHurtTime == null ? 0 : fHurtTime.getInt(p);
        } catch (Throwable t) {
            return 0;
        }
    }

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

    @Override
    public int fps() {
        try {
            return fFpsCounter == null ? 0 : fFpsCounter.getInt(minecraft);
        } catch (Throwable t) {
            return 0;
        }
    }

    @Override public long tickCount() { return RootState.get().ticks(); }
    @Override public void chat(String text) { }
    @Override public void notify(String text) { chat(text); }

    // ---- HudSource ---------------------------------------------------------

    public void fillArmor(dev.aac.core.modules.hud.ArmorStatusModel model) {
        if (model != null) model.clearAll();
    }

    public void fillPotions(dev.aac.core.modules.hud.PotionStatusModel model) {
        if (model != null) model.clear();
    }

    public String targetName() {
        return null;
    }

    public double targetHealth() {
        return -1.0;
    }

    public boolean hasTarget() {
        return false;
    }

    public List<EspTarget> espTargets() {
        List<EspTarget> out = new ArrayList<EspTarget>();
        Object self = player();
        if (self == null) return out;
        ensureWorld();
        if (fWorldEntities == null) return out;
        try {
            Object raw = fWorldEntities.get(mcField(fWorld));
            if (!(raw instanceof Iterable)) return out;
            double px = playerX(), py = playerY(), pz = playerZ();
            for (Object e : (Iterable<?>) raw) {
                if (e == null || e == self) continue;
                Class<?> ec = e.getClass();
                double x = readDouble(field(ec, "IlIIIlIlIIlllIllIlIIIIllI"), e);
                double y = readDouble(field(ec, "IlllllIIllIIllIIIIIllIIIl"), e);
                double z = readDouble(field(ec, "IllllIlIlIIlIlIlllIIIIIl"), e);
                double dist = Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz));
                String name = null;
                try {
                    if (mGetEntityName != null) {
                        Object v = mGetEntityName.invoke(e);
                        if (v instanceof String) name = (String) v;
                    }
                } catch (Throwable ignored) {
                }
                boolean isPlayer = false;
                Class<?> playerType = classFor(CB_PLAYER);
                if (playerType != null) {
                    for (Class<?> c = ec; c != null; c = c.getSuperclass()) {
                        if (CB_PLAYER.equals(c.getName())) { isPlayer = true; break; }
                    }
                }
                out.add(new EspTarget(x, y, z, 0.6, 1.8, name, 20.0, isPlayer, dist));
            }
        } catch (Throwable t) {
            return out;
        }
        return out;
    }

    public double eyeX() { return playerX(); }
    public double eyeY() { return playerY() + 1.62; }
    public double eyeZ() { return playerZ(); }
    public float cameraYaw() { return yaw(); }
    public float cameraPitch() { return pitch(); }
    public float fovDegrees() { return 70f; }

    private void ensureWorld() {
        if (worldBound) return;
        worldBound = true;
        try {
            Object w = mcField(fWorld);
            if (w == null) return;
            // Exact field from docs/CB_WORLD_ENTITIES.md: World (superclass of WorldClient)
            // IlIIIIIlIIlIllIIIIllIIIll = List<Entity>, the authoritative tracked entity list.
            Field exact = field(w.getClass(), "IlIIIIIlIIlIllIIIIllIIIll");
            if (exact != null && java.util.List.class.isAssignableFrom(exact.getType())) {
                fWorldEntities = exact;
                return;
            }
            // Fallback: pick the first List-typed field of the world object whose elements
            // carry the entity position field (posX).
            for (Field f : allFields(w.getClass())) {
                if (java.util.List.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    Object list = f.get(w);
                    if (list instanceof List && ((List<?>) list).size() > 0) {
                        Object first = ((List<?>) list).get(0);
                        if (first != null && field(first.getClass(), "IlIIIlIlIIlllIllIlIIIIllI") != null) {
                            fWorldEntities = f;
                            break;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    // ---- reflection helpers ------------------------------------------------

    private Class<?> classFor(String name) {
        try {
            return Class.forName(name, false, loader);
        } catch (Throwable t) {
            return null;
        }
    }

    private static List<Field> allFields(Class<?> start) {
        List<Field> out = new ArrayList<Field>();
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

    /** Zero-arg method lookup; when param is null the method must take no arguments. */
    private static Method methodWith(Class<?> start, String name, Class<?> param) {
        Class<?>[] params = param == null ? new Class<?>[0] : new Class<?>[]{param};
        for (Class<?> c = start; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, params);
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
