package dev.aac.game;

import dev.aac.api.Environment;
import dev.aac.api.Namespace;
import dev.aac.core.AacLog;
import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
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
    private static final String CB_HIT_RESULT = "IlIIllIIlllIlllIllllllIlI";
    private static final String CB_ENTITY_HIT = "IllIIlIlIlllIllIlIlllIlll";
    private static final String CB_PLAYER = "IllIIllIlIllllllllIlIlIlI";
    private static final String CB_SETTINGS = "IllIlIlIlIllIlllIIIlIlIll";
    private static final String CB_KEYBIND = "IlIlIIlllIlIIllIlIllIIlII";

    private Object minecraft;
    private Class<?> mcClass;
    private ClassLoader loader;

    private Field fPlayer, fWorld, fScreen, fSettings, fFpsCounter;
    private Method mClickMouse, mRightClickMouse, mGetEntityName;
    // Entity / player fields.
    private Class<?> entityType;
    private TargetBinding targetBinding;
    private long nextTargetScan;
    private Field fPosX, fPosY, fPosZ, fYaw, fPitch;
    private Field fSprinting, fHurtTime, fHealthData;
    private Method mSetSprinting, mHealthGetter;
    // KeyBinding pressed flag and key code getter.
    private Field fPressed;
    private Method mKeyCode;
    // GameSettings key binding fields.
    private Field fAttackKey, fUseKey, fForwardKey, fJumpKey;
    // World tracked-entity list, declared on World.
    private Field fWorldEntities;

    private OverlayRenderer overlay;

    @Override
    public void install(Object minecraft) {
        try {
            this.minecraft = minecraft;
            this.mcClass = minecraft.getClass();
            this.loader = mcClass.getClassLoader() != null ? mcClass.getClassLoader() : CbBridge.class.getClassLoader();
            bind();
            if (Boolean.getBoolean("aac.cbprobe")) probeFields("install");
            overlay = new OverlayRenderer(minecraft, mcClass, loader, new NameResolver(NameResolver.Mode.CB, null), this);
            RootState.get().setEnvironment(Environment.CHEATBREAKER);
            RootState.get().setGameApi(this);
            RootState.get().start();
            if (Boolean.getBoolean("aac.cbprobe")) probeFields("post");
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
        targetBinding = null;
        nextTargetScan = 0;
        Class<?> entity = classFor(CB_ENTITY);
        entityType = entity;
        if (entity != null) {
            fPosX = field(entity, "IlIIIlIlIIlllIllIlIIIIllI");
            fPosY = field(entity, "IlllllIIllIIllIIIIIllIIIl");
            fPosZ = field(entity, "IllllIlIlIIlIIlIlllIIIIIl");
            fYaw = field(entity, "IlIlIIIIlIIIIIllllIlIIIII");
            fPitch = field(entity, "IlIIIlllIIlllIllllIIllIlI");
            fSprinting = field(entity, "IlIIlIllIllllIlIIIIlIllIl");
            mSetSprinting = methodWith(entity, "IlIIIllIlIlIlllIlIlIIllII", boolean.class);
            // docs/CB_WORLD_ENTITIES.md: Entity.f_() returns the display name; the older
            // IllIllllIIIIIlIIlIllllllI() is only a helper call.
            mGetEntityName = methodWith(entity, "f_", null);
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
        if (Boolean.getBoolean("aac.cbprobe") && !probedInTick && player() != null) {
            probedInTick = true;
            probeFields("tick");
        }
        RootState.get().tick();
    }

    private boolean probedInTick;

    private void probeFields(String when) {
        try {
            AacLog.info("cbprobe " + when + " mc=" + mcClass.getName());
            for (Field f : mcClass.getDeclaredFields()) {
                AacLog.info("cbprobe mc " + f.getName() + " " + f.getType().getName());
                try {
                    Class<?> ft = f.getType();
                    if (ft.isPrimitive() || ft == String.class) continue;
                    f.setAccessible(true);
                    Object fv = f.get(minecraft);
                    if (fv == null) continue;
                    AacLog.info("cbprobe mcv " + f.getName() + " " + ft.getName() + " -> " + fv.getClass().getName());
                    for (Field cf : allFields(fv.getClass())) {
                        if (cf.getType().getName().equals(CB_ENTITY)) {
                            AacLog.info("cbprobe mcv-entityfield " + f.getName() + " -> " + fv.getClass().getName()
                                    + "." + cf.getName());
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
            Object p = player();
            if (p == null) { AacLog.info("cbprobe no player yet"); return; }
            AacLog.info("cbprobe player class=" + p.getClass().getName());
            for (Field f : allFields(p.getClass())) {
                try {
                    f.setAccessible(true);
                    Object v = f.get(p);
                    String desc = v == null ? "null" : v.getClass().getName();
                    if (v instanceof java.util.Collection) desc += " size=" + ((java.util.Collection<?>) v).size();
                    if (v instanceof java.util.Map) desc += " size=" + ((java.util.Map<?, ?>) v).size();
                    if (v instanceof Object[]) desc += " len=" + ((Object[]) v).length;
                    if (v instanceof int[]) desc += " len=" + ((int[]) v).length;
                    AacLog.info("cbprobe pf " + f.getName() + " " + f.getType().getName() + " -> " + desc);
                    if (v != null && !(v instanceof Number) && !(v instanceof Boolean)
                            && !(v instanceof String) && !(v instanceof java.util.Collection)
                            && !(v instanceof java.util.Map) && !f.getType().isPrimitive()) {
                        probeChild(f.getName(), v);
                    }
                } catch (Throwable t) {
                    AacLog.info("cbprobe pf " + f.getName() + " ERR " + t);
                }
            }
            Object p2 = player();
            if (p2 != null) {
                try {
                    Field hm = field(p2.getClass(), "IlIIIllIIIIIIIIllIIllIllI");
                    if (hm != null) {
                        Object mv = hm.get(p2);
                        AacLog.info("cbprobe map field holder=" + hm.getDeclaringClass().getName()
                                + " type=" + hm.getType().getName() + " value=" + (mv == null ? "null" : mv.getClass().getName()));
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable t) {
            AacLog.warn("cbprobe failed: " + t);
        }
    }

    private void probeChild(String ownerName, Object child) {
        try {
            Class<?> cc = child.getClass();
            AacLog.info("cbprobe child " + ownerName + " class=" + cc.getName() + " super=" + cc.getSuperclass());
            for (Field f : allFields(cc)) {
                try {
                    Class<?> t = f.getType();
                    if (!(t.isArray() || java.util.Collection.class.isAssignableFrom(t)
                            || java.util.Map.class.isAssignableFrom(t))) continue;
                    f.setAccessible(true);
                    Object v = f.get(child);
                    String desc = v == null ? "null" : v.getClass().getName();
                    if (v instanceof java.util.Collection) desc += " size=" + ((java.util.Collection<?>) v).size();
                    if (v instanceof java.util.Map) desc += " size=" + ((java.util.Map<?, ?>) v).size();
                    if (v instanceof Object[]) desc += " len=" + ((Object[]) v).length;
                    if (v instanceof int[]) desc += " len=" + ((int[]) v).length;
                    AacLog.info("cbprobe childf " + ownerName + "." + f.getName() + " " + t.getName() + " -> " + desc);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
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
        return p == null ? 0f : readHealth(p, 20f);
    }

    private float readHealth(Object entity, float fallback) {
        try {
            if (mHealthGetter != null && mHealthGetter.getDeclaringClass().isInstance(entity)) {
                Object v = mHealthGetter.invoke(entity);
                if (v instanceof Number) return ((Number) v).floatValue();
            }
        } catch (Throwable ignored) {
        }
        return fallback;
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
        if (model == null) return;
        model.clearAll();
        Object p = player();
        if (p == null) return;
        try {
            // Runtime probe (docs/CB_ARMOR_POTIONS.md + live field dump): the local player class
            // holds InventoryPlayer (IllIIIlIIlIlllllIlIllIIlI) in field IlIIllIlllIlIlIIIIIIllIIl;
            // armorInventory (len 4) is IlIIIIlIIlIlIlIllllIlIllI, mainInventory (len 36) is
            // IlIIllIIIIlIlIllIlIIlIlll.
            Field invF = field(p.getClass(), "IlIIllIlllIlIlIIIIIIllIIl");
            if (invF == null) return;
            Object inv = invF.get(p);
            if (inv == null) return;
            Field armorF = field(inv.getClass(), "IlIIIIlIIlIlIlIllllIlIllI");
            if (armorF == null) return;
            Object raw = armorF.get(inv);
            if (!(raw instanceof Object[])) return;
            Object[] stacks = (Object[]) raw;
            dev.aac.core.modules.hud.ArmorStatusModel.Slot[] slots = {
                    dev.aac.core.modules.hud.ArmorStatusModel.Slot.BOOTS,
                    dev.aac.core.modules.hud.ArmorStatusModel.Slot.LEGGINGS,
                    dev.aac.core.modules.hud.ArmorStatusModel.Slot.CHESTPLATE,
                    dev.aac.core.modules.hud.ArmorStatusModel.Slot.HELMET};
            for (int i = 0; i < stacks.length && i < slots.length; i++) {
                Object stack = stacks[i];
                if (stack == null) continue;
                Class<?> sc = stack.getClass();
                String name = invokeString(stack, "IlIlIllllIIIllIlIIlIllI");
                int max = invokeInt(stack, "IlIIllIIIIlIlIllIlIIlIlll");
                int dmg = invokeInt(stack, "IlIlIlIIlIIllIIIlllIIlIII");
                int maxDur = max > 0 ? max : 1;
                int dur = max > 0 ? Math.max(0, max - dmg) : 1;
                model.set(new dev.aac.core.modules.hud.ArmorStatusModel.Piece(
                        slots[i], name == null ? "" : name, dur, maxDur));
            }
        } catch (Throwable ignored) {
        }
    }

    public void fillPotions(dev.aac.core.modules.hud.PotionStatusModel model) {
        if (model == null) return;
        model.clear();
        Object p = player();
        if (p == null) return;
        try {
            // activePotionsMap: Map<Integer, PotionEffect(IlllIllIIlIlIllIIIlIIllIl)> on
            // IllIIllIlIllllllllIlIlIlI; effect ints: potion id (#24), duration (#21), amp (#20).
            Field mapF = field(p.getClass(), "IlIIIllIIIIIIIIllIIllIllI");
            if (mapF == null) return;
            Object rawMap = mapF.get(p);
            if (!(rawMap instanceof java.util.Map)) return;
            for (Object v : ((java.util.Map<?, ?>) rawMap).values()) {
                if (v == null) continue;
                int id = invokeInt(v, "IlIIllIIIIlIlIllIlIIlIlll");
                int duration = invokeInt(v, "IlIIllllIIIIIlIIIIllIIIll");
                int amp = invokeInt(v, "IlIlIllllIIIllIlIlIIlIllI");
                if (duration <= 0) continue;
                model.set(new dev.aac.core.modules.hud.PotionStatusModel.Effect(
                        potionName(id), Math.max(0, amp), duration, false));
            }
        } catch (Throwable ignored) {
        }
    }

    private static String invokeString(Object target, String method) {
        try {
            Method m = methodWith(target.getClass(), method, null);
            Object v = m == null ? null : m.invoke(target);
            return v instanceof String ? (String) v : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static int invokeInt(Object target, String method) {
        try {
            Method m = methodWith(target.getClass(), method, null);
            Object v = m == null ? null : m.invoke(target);
            return v instanceof Number ? ((Number) v).intValue() : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static String potionName(int id) {
        switch (id) {
            case 1: return "Speed";
            case 2: return "Slowness";
            case 3: return "Haste";
            case 4: return "Mining Fatigue";
            case 5: return "Strength";
            case 6: return "Instant Health";
            case 7: return "Instant Damage";
            case 8: return "Jump Boost";
            case 9: return "Nausea";
            case 10: return "Regeneration";
            case 11: return "Resistance";
            case 12: return "Fire Resistance";
            case 13: return "Water Breathing";
            case 14: return "Invisibility";
            case 15: return "Blindness";
            case 16: return "Night Vision";
            case 17: return "Hunger";
            case 18: return "Weakness";
            case 19: return "Poison";
            case 20: return "Wither";
            case 21: return "Health Boost";
            case 22: return "Absorption";
            case 23: return "Saturation";
            case 24: return "Glowing";
            case 25: return "Levitation";
            case 26: return "Luck";
            case 27: return "Unluck";
            default: return "Potion " + id;
        }
    }

    // Cache only field handles. The client can replace the result on every frame.
    static final class TargetBinding {
        final Field result;
        final Field entityHit;

        TargetBinding(Field result, Field entityHit) {
            this.result = result;
            this.entityHit = entityHit;
        }
    }

    private void ensureTargetBinding() {
        if (targetBinding != null || entityType == null) return;
        long now = System.nanoTime();
        if (nextTargetScan != 0 && now - nextTargetScan < 0) return;
        targetBinding = findTargetBinding(minecraft, entityType);
        // An Object-typed result may still be null on the first in-world frame.
        nextTargetScan = now + 1_000_000_000L;
    }

    static TargetBinding findTargetBinding(Object mc, Class<?> entityType) {
        if (mc == null || entityType == null) return null;
        // CB 2026.11.0: both mouse button handlers read this pair, even if other
        // objects (e.g. the renderer) also hold references to entities.
        Field exact = field(mc.getClass(), CB_HIT_RESULT);
        if (exact != null && !Modifier.isStatic(exact.getModifiers())) {
            Field hit = field(exact.getType(), CB_ENTITY_HIT);
            if (hit != null && !Modifier.isStatic(hit.getModifiers())
                    && entityType.isAssignableFrom(hit.getType())) {
                return new TargetBinding(exact, hit);
            }
        }

        List<TargetBinding> candidates = new ArrayList<TargetBinding>();
        List<TargetBinding> withEnum = new ArrayList<TargetBinding>();
        for (Field outer : allFields(mc.getClass())) {
            Class<?> type = outer.getType();
            if (Modifier.isStatic(outer.getModifiers()) || type.isPrimitive() || type == String.class) continue;
            try {
                outer.setAccessible(true);
                Object value = outer.get(mc);
                if (value != null) type = value.getClass();
                // The player's own mount/passenger references are not crosshair hits.
                if (entityType.isAssignableFrom(type)) continue;
                List<Field> fields = allFields(type);
                boolean hasEnum = false;
                for (Field f : fields) {
                    if (!Modifier.isStatic(f.getModifiers()) && f.getType().isEnum()) hasEnum = true;
                }
                for (Field inner : fields) {
                    if (Modifier.isStatic(inner.getModifiers()) || !entityType.isAssignableFrom(inner.getType())) continue;
                    inner.setAccessible(true);
                    TargetBinding binding = new TargetBinding(outer, inner);
                    candidates.add(binding);
                    if (hasEnum) withEnum.add(binding);
                }
            } catch (Throwable ignored) {
                // An inaccessible client field must not prevent scanning other fields.
            }
        }
        // Prefer a possible hit-kind enum. Never break ties by field order.
        List<TargetBinding> best = withEnum.isEmpty() ? candidates : withEnum;
        return best.size() == 1 ? best.get(0) : null;
    }

    private Object currentTarget() {
        Object self = player();
        if (self == null || mcField(fWorld) == null) return null;
        ensureTargetBinding();
        if (targetBinding == null) return null;
        Object result = mcField(targetBinding.result);
        if (result == null) return null;
        if (!targetBinding.entityHit.getDeclaringClass().isInstance(result)) {
            // An Object-typed field changed runtime class. Recheck it on the next scan.
            targetBinding = null;
            return null;
        }
        try {
            Object hit = targetBinding.entityHit.get(result);
            return hit != self && entityType.isInstance(hit) ? hit : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private String entityName(Object entity) {
        try {
            if (entity != null && mGetEntityName != null) {
                Object v = mGetEntityName.invoke(entity);
                if (v instanceof String) return (String) v;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    @Override
    public String targetName() {
        String name = entityName(currentTarget());
        return name == null ? "" : name;
    }

    @Override
    public double targetHealth() {
        return readHealth(currentTarget(), -1f);
    }

    public double targetDistance() {
        Object target = currentTarget();
        Object self = player();
        if (target == null || self == null || fPosX == null || fPosY == null || fPosZ == null) return 0.0;
        try {
            double dx = fPosX.getDouble(target) - fPosX.getDouble(self);
            double dy = fPosY.getDouble(target) - fPosY.getDouble(self);
            double dz = fPosZ.getDouble(target) - fPosZ.getDouble(self);
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        } catch (Throwable ignored) {
            return 0.0;
        }
    }

    @Override
    public boolean hasTarget() {
        return currentTarget() != null;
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
                double x = readDouble(fPosX, e);
                double y = readDouble(fPosY, e);
                double z = readDouble(fPosZ, e);
                double dist = Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz));
                String name = entityName(e);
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
        if (fWorldEntities != null) return;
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
