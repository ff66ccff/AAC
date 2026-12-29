package dev.aac.game;

import dev.aac.api.Environment;
import dev.aac.api.Namespace;
import dev.aac.core.AacLog;
import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 1.8.9 bridge between the raw {@code Minecraft} object received from the hook and the
 * version independent core. Member names are resolved through {@link NameResolver}, so one
 * bridge serves vanilla (obfuscated), Forge (SRG), OptiFine (obfuscated + optifine loader)
 * and Lunar (official names) alike. All lookups happen once (Minecraft members on install,
 * player members on first sight of the player object); per-tick work is plain field and
 * method invocation through cached handles.
 */
public final class VanillaBridge implements CoreBridge.Adapter, GameApi, HudSource {
    private static final String MC = "net/minecraft/client/Minecraft";
    private static final String ENTITY = "net/minecraft/entity/Entity";
    private static final String LIVING = "net/minecraft/entity/EntityLivingBase";
    private static final String GAME_SETTINGS = "net/minecraft/client/settings/GameSettings";
    private static final String KEY_BINDING = "net/minecraft/client/settings/KeyBinding";

    private static volatile Namespace namespace = Namespace.OBF;

    private Object minecraft;
    private Class<?> mcClass;
    private ClassLoader loader;
    private NameResolver names;

    private Field fPlayer, fWorld, fCurrentScreen, fGameSettings, fFpsCounter;
    private Field fLeftClickCounter, fRightClickDelayTimer, fObjectMouseOver;
    private Method mClickMouse, mRightClickMouse;

    // Crosshair target (objectMouseOver -> MovingObjectPosition.entityHit).
    private Field fEntityHit;
    // World.playerEntities list, bound on first search for an aim assist fallback target.
    private Field fPlayerEntities;
    private boolean playerEntitiesBound;

    // Key bindings, bound on first use (gameSettings may be created after the bridge installs).
    private boolean keysBound;
    private Field fKeyPressed;
    private Object kbAttack, kbUse, kbForward, kbJump, kbBack, kbSneak;

    // Player members, bound when the player object is first seen.
    private Class<?> playerClass;
    private Field fPosX, fPosY, fPosZ, fYaw, fPitch, fHurtTime, fHealth, fOnGround, fFallDistance;
    private Field fMotionX, fMotionY, fMotionZ;
    private Method mIsSprinting, mSetSprinting, mGetHealth;

    // Chat helpers, bound on first use.
    private boolean chatBound;
    private Constructor<?> ctChatText;
    private Method mAddChatMessage;

    // Optional GameApi capabilities, bound lazily.
    private boolean extrasBound;
    private Method mIsSneaking, mSetSneaking, mSwingItem, mSendChatMessage, mJump;
    private Field fInventoryPlayer, fCurrentItem;
    private Method mGetWorldTime, mSetWorldTime;
    // World/timer tweaks (time_changer, weather_changer, timer).
    private boolean tweaksBound;
    private Field fTimer, fTimerSpeed;
    private Method mSetRainStrength, mSetThunderStrength;

    private OverlayRenderer overlay;
    private static final int MAX_RENDERED_ENTITIES = 128;
    private final List<Object> renderedEntities = new ArrayList<>(MAX_RENDERED_ENTITIES);
    private final AtomicInteger blockRenderCalls = new AtomicInteger();

    public static Namespace namespace() {
        return namespace;
    }

    /** Namespace of the given Minecraft object, derived from its runtime class name. */
    public static Namespace detectNamespace(Object minecraft) {
        if (minecraft == null) return namespace;
        return NameResolver.forClass(minecraft.getClass()).namespace();
    }

    @Override
    public void install(Object minecraft) {
        try {
            this.minecraft = minecraft;
            this.mcClass = minecraft.getClass();
            this.loader = mcClass.getClassLoader() != null ? mcClass.getClassLoader() : VanillaBridge.class.getClassLoader();
            this.names = NameResolver.forClass(mcClass);
            this.namespace = names.namespace();
            bindMinecraft();
            overlay = new OverlayRenderer(minecraft, mcClass, loader, names, this);
            Environment env = detectEnvironment();
            RootState.get().setEnvironment(env);
            RootState.get().setGameApi(this);
            RootState.get().start();
            wireModules();
            AacLog.info("bridge installed for " + mcClass.getName() + " mode=" + names.mode() + " env=" + env
                    + " player=" + (fPlayer != null) + " world=" + (fWorld != null)
                    + " settings=" + (fGameSettings != null) + " click=" + (mClickMouse != null)
                    + " target=" + (fObjectMouseOver != null && fEntityHit != null));
        } catch (Throwable t) {
            AacLog.error("bridge install failed", t);
        }
    }

    /** Attaches the game-side parts of modules that need a target provider (aim assist). */
    private void wireModules() {
        try {
            dev.aac.core.state.AacModule aim = RootState.get().modules().get("aim_assist");
            if (aim instanceof dev.aac.core.modules.AimAssistModule) {
                ((dev.aac.core.modules.AimAssistModule) aim).setTargetProvider(
                        new dev.aac.core.modules.AimAssistModule.TargetProvider() {
                            @Override
                            public double[] target(GameApi game) {
                                return crosshairTarget(game);
                            }
                        });
            }
        } catch (Throwable t) {
            AacLog.warn("module wiring skipped: " + t);
        }
    }

    private void ensureExtras() {
        if (extrasBound) return;
        extrasBound = true;
        try {
            mIsSneaking = playerMethod(ENTITY, "isSneaking", "()Z");
            mSetSneaking = playerMethod(ENTITY, "setSneaking", "(Z)V");
            mSwingItem = playerMethod(LIVING, "swingItem", "()V");
            mJump = playerMethod(LIVING, "jump", "()V");
            mSendChatMessage = playerMethod("net/minecraft/client/entity/EntityPlayerSP", "sendChatMessage", "(Ljava/lang/String;)V");
            String invField = names.fieldName("net/minecraft/entity/player/EntityPlayer", "inventory");
            fInventoryPlayer = invField == null ? null : findField(playerClass, invField);
            String curField = names.fieldName("net/minecraft/entity/player/InventoryPlayer", "currentItem");
            fCurrentItem = (invField == null || curField == null) ? null : findField(runtimeClass("net/minecraft/entity/player/InventoryPlayer"), curField);
            if (runtimeClass("net/minecraft/world/World") != null) {
                mGetWorldTime = findMethod(runtimeClass("net/minecraft/world/World"), names.methodName("net/minecraft/world/World", "getWorldTime", "()J"), new Class<?>[0]);
                mSetWorldTime = findMethod(runtimeClass("net/minecraft/world/World"), names.methodName("net/minecraft/world/World", "setWorldTime", "(J)V"), new Class<?>[]{long.class});
            }
        } catch (Throwable ignored) {
        }
    }

    private Method playerMethod(String mcpOwner, String mcpName, String mcpDesc) {
        String runtime = names.methodName(mcpOwner, mcpName, mcpDesc);
        return runtime == null ? null : findMethod(playerClass, runtime, paramTypes(mcpDesc));
    }

    @Override
    public boolean isSneaking() {
        Object p = player();
        if (p == null) return false;
        ensurePlayer(p);
        ensureExtras();
        try {
            return mIsSneaking != null && mIsSneaking.invoke(p) == Boolean.TRUE;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void setSneaking(boolean sneaking) {
        Object p = player();
        if (p == null) return;
        ensurePlayer(p);
        ensureExtras();
        try {
            if (mSetSneaking != null) mSetSneaking.invoke(p, Boolean.valueOf(sneaking));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public int selectedSlot() {
        Object p = player();
        if (p == null) return 0;
        ensurePlayer(p);
        ensureExtras();
        try {
            if (fInventoryPlayer == null || fCurrentItem == null) return 0;
            Object inv = fInventoryPlayer.get(p);
            return inv == null ? 0 : fCurrentItem.getInt(inv);
        } catch (Throwable t) {
            return 0;
        }
    }

    @Override
    public void setSelectedSlot(int slot) {
        Object p = player();
        if (p == null) return;
        ensurePlayer(p);
        ensureExtras();
        try {
            if (fInventoryPlayer == null || fCurrentItem == null) return;
            Object inv = fInventoryPlayer.get(p);
            if (inv != null) fCurrentItem.setInt(inv, Math.max(0, Math.min(8, slot)));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void swing() {
        Object p = player();
        if (p == null) return;
        ensurePlayer(p);
        ensureExtras();
        try {
            if (mSwingItem != null) mSwingItem.invoke(p);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void sendChat(String text) {
        Object p = player();
        if (p == null || text == null) return;
        ensurePlayer(p);
        ensureExtras();
        try {
            if (mSendChatMessage != null) mSendChatMessage.invoke(p, text);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public long worldTime() {
        Object w = world();
        if (w == null) return -1L;
        long boundMarker = boundExtrasWorld(w);
        if (mGetWorldTime == null) return -1L;
        try {
            Object v = mGetWorldTime.invoke(w);
            return v instanceof Number ? ((Number) v).longValue() : -1L;
        } catch (Throwable t) {
            return -1L;
        }
    }

    private long boundExtrasWorld(Object w) {
        if (!extrasBound && player() != null) ensureExtras();
        return 0L;
    }

    @Override
    public void setWorldTime(long time) {
        Object w = world();
        if (w == null) return;
        boundExtrasWorld(w);
        try {
            if (mSetWorldTime != null) mSetWorldTime.invoke(w, Long.valueOf(time));
        } catch (Throwable ignored) {
        }
    }

    /** Distance from the player's eyes to the entity's bounding-box centre. */
    private double targetDistance(Object entity) {
        try {
            Class<?> ec = entity.getClass();
            double x = getDouble(findField(ec, names.fieldName(ENTITY, "posX")), entity);
            double y = getDouble(findField(ec, names.fieldName(ENTITY, "posY")), entity)
                    + getDouble(findField(ec, names.fieldName(ENTITY, "height")), entity) * 0.5;
            double z = getDouble(findField(ec, names.fieldName(ENTITY, "posZ")), entity);
            double dx = x - eyeX();
            double dy = y - eyeY();
            double dz = z - eyeZ();
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        } catch (Throwable t) {
            return 0.0;
        }
    }

    /** Consults the Hit Select module; true when an attack is allowed right now. */
    private boolean attackAllowed() {
        try {
            dev.aac.core.state.AacModule hitSelect = RootState.get().modules().get("hit_select");
            if (hitSelect instanceof dev.aac.core.modules.HitSelectModule) {
                return ((dev.aac.core.modules.HitSelectModule) hitSelect).shouldAttack(this);
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    private Environment detectEnvironment() {
        switch (names.mode()) {
            case SRG: return Environment.FORGE;
            case CB: return Environment.CHEATBREAKER;
            case NAMED:
                return loader != null && loader.getClass().getName().startsWith("com.moonsworth")
                        ? Environment.LUNAR : Environment.VANILLA;
            default:
                return classExists("optifine.OptiFineClassTransformer") ? Environment.OPTIFINE : Environment.VANILLA;
        }
    }

    private void bindMinecraft() {
        fPlayer = mcField("thePlayer");
        fWorld = mcField("theWorld");
        fCurrentScreen = mcField("currentScreen");
        fGameSettings = mcField("gameSettings");
        fFpsCounter = mcField("fpsCounter");
        fLeftClickCounter = mcField("leftClickCounter");
        fRightClickDelayTimer = mcField("rightClickDelayTimer");
        fObjectMouseOver = mcField("objectMouseOver");
        mClickMouse = mcMethod("clickMouse", "()V");
        mRightClickMouse = mcMethod("rightClickMouse", "()V");
        bindEntityHit();
    }

    private void bindEntityHit() {
        try {
            String mop = names.className("net/minecraft/util/MovingObjectPosition");
            String hitField = names.fieldName("net/minecraft/util/MovingObjectPosition", "entityHit");
            if (mop == null || hitField == null) return;
            Class<?> c = Class.forName(mop.replace('/', '.'), false, loader);
            fEntityHit = findField(c, hitField);
        } catch (Throwable ignored) {
        }
    }

    /** The entity under the crosshair, or null (block hit / miss). */
    private Object crosshairEntity() {
        if (fObjectMouseOver == null || fEntityHit == null) return null;
        try {
            Object mop = fObjectMouseOver.get(minecraft);
            return mop == null ? null : fEntityHit.get(mop);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Target rotation for the aim assist: the entity under the crosshair when there is one,
     * otherwise the nearby player with the smallest angular distance to the current view.
     * Returned in degrees {yaw, pitch} using the Minecraft convention.
     */
    double[] crosshairTarget(GameApi game) {
        Object player = player();
        if (player == null) return null;
        try {
            double px = playerX();
            double py = playerY() + eyeHeight(player);
            double pz = playerZ();
            double[] best = anglesTo(crosshairEntity(), player, px, py, pz, 0.0);
            double bestError = best == null ? Double.MAX_VALUE : angularError(game, best[0], best[1]);
            if (best == null || bestError > 2.0) {
                Object candidate = nearestPlayer(player, px, py, pz, game, bestError, best);
                if (candidate != null) {
                    double[] angles = anglesTo(candidate, player, px, py, pz, 0.0);
                    if (angles != null) best = angles;
                }
            }
            return best;
        } catch (Throwable t) {
            return null;
        }
    }

    private double angularError(GameApi game, double yaw, double pitch) {
        double dy = yaw - game.yaw();
        while (dy <= -180.0) dy += 360.0;
        while (dy > 180.0) dy -= 360.0;
        double dp = pitch - game.pitch();
        return Math.sqrt(dy * dy + dp * dp);
    }

    /** Nearest visible player (by angular distance) within 8 blocks; null when none. */
    private Object nearestPlayer(Object self, double px, double py, double pz, GameApi game,
                                 double currentBestError, double[] currentBest) {
        Object w = world();
        if (w == null) return null;
        if (!playerEntitiesBound) {
            playerEntitiesBound = true;
            String runtime = names.fieldName("net/minecraft/world/World", "playerEntities");
            if (runtime != null) fPlayerEntities = findField(w.getClass(), runtime);
        }
        if (fPlayerEntities == null) return null;
        Object raw;
        try {
            raw = fPlayerEntities.get(w);
        } catch (Throwable t) {
            return null;
        }
        if (!(raw instanceof Iterable)) return null;
        Object bestEntity = null;
        double bestError = currentBestError;
        double maxError = 180.0;
        if (currentBest != null) maxError = bestError;
        for (Object e : (Iterable<?>) raw) {
            if (e == null || e == self) continue;
            double[] angles = anglesTo(e, self, px, py, pz, 8.0);
            if (angles == null) continue;
            double error = angularError(game, angles[0], angles[1]);
            if (error <= maxError) {
                maxError = error;
                bestEntity = e;
            }
        }
        return bestEntity;
    }

    /** Rotation {yaw, pitch} from the eye position to an entity's eyes; null when invalid/farther than maxBlocks. */
    private double[] anglesTo(Object entity, Object self, double px, double py, double pz, double maxBlocks) {
        if (entity == null || entity == self) return null;
        try {
            Class<?> ec = entity.getClass();
            double ex = getDouble(findField(ec, names.fieldName(ENTITY, "posX")), entity);
            double ey = getDouble(findField(ec, names.fieldName(ENTITY, "posY")), entity);
            double ez = getDouble(findField(ec, names.fieldName(ENTITY, "posZ")), entity);
            double dx = ex - px;
            double dy = ey + eyeHeight(entity) - py;
            double dz = ez - pz;
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            if (maxBlocks > 0.0 && Math.sqrt(horizontal * horizontal + dy * dy) > maxBlocks) return null;
            if (horizontal < 1.0e-4 && Math.abs(dy) < 1.0e-4) return null;
            double yaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
            while (yaw <= -180.0) yaw += 360.0;
            while (yaw > 180.0) yaw -= 360.0;
            double pitch = -Math.toDegrees(Math.atan2(dy, horizontal));
            return new double[]{yaw, pitch};
        } catch (Throwable t) {
            return null;
        }
    }

    private float eyeHeight(Object entity) {
        try {
            String m = names.methodName(ENTITY, "getEyeHeight", "()F");
            if (m != null) {
                Method em = findMethod(entity.getClass(), m, new Class<?>[0]);
                if (em != null) {
                    Object v = em.invoke(entity);
                    if (v instanceof Number) return ((Number) v).floatValue();
                }
            }
        } catch (Throwable ignored) {
        }
        return 1.62f;
    }

    private Field mcField(String mcpName) {
        String runtime = names.fieldName(MC, mcpName);
        return runtime == null ? null : findField(mcClass, runtime);
    }

    private Method mcMethod(String mcpName, String mcpDesc) {
        String runtime = names.methodName(MC, mcpName, mcpDesc);
        return runtime == null ? null : findMethod(mcClass, runtime, paramTypes(mcpDesc));
    }

    private boolean classExists(String name) {
        try {
            Class.forName(name, false, loader);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private Class<?> runtimeClass(String mcpInternalName) {
        switch (mcpInternalName) {
            case "Z": return boolean.class;
            case "B": return byte.class;
            case "S": return short.class;
            case "C": return char.class;
            case "I": return int.class;
            case "J": return long.class;
            case "F": return float.class;
            case "D": return double.class;
            default: break;
        }
        String runtime = names.className(mcpInternalName);
        if (runtime == null) return null;
        try {
            return Class.forName(runtime.replace('/', '.'), false, loader);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Resolves the parameter types of a descriptor whose object types are MCP class names. */
    private Class<?>[] paramTypes(String desc) {
        String[] names = descriptorToClassNames(desc);
        Class<?>[] out = new Class<?>[names.length];
        for (int i = 0; i < names.length; i++) {
            out[i] = runtimeClass(names[i]);
            if (out[i] == null) return null;
        }
        return out;
    }

    /** Only supports primitives and object types (no arrays), which covers the bridge surface. */
    static String[] descriptorToClassNames(String desc) {
        java.util.List<String> out = new java.util.ArrayList<String>();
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

    static Field findField(Class<?> start, String name) {
        if (start == null || name == null) return null;
        for (Class<?> c = start; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    static Method findMethod(Class<?> start, String name, Class<?>[] params) {
        if (start == null || name == null || params == null) return null;
        for (Class<?> c = start; c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private Field fGamma;
    private boolean gammaBound;
    private float originalGamma = Float.NaN;
    private int lastHurtForVelocity;
    private boolean velocitySeen;

    @Override
    public void tick(Object minecraft) {
        synchronized (renderedEntities) {
            renderedEntities.clear();
        }
        applyFullbright();
        RootState.get().tick();
        applyTriggerBot();
        applyVelocity();
        applyWorldTweaks();
        applyBridgeAssist();
        applyAntiAfk();
        applyNoJumpDelay();
        applyJumpReset();
        applyBacktrack();
        applyPitchLock();
        applyNoSlow();
        applyNoFall();
        applyAntiVoid();
        applyAutoWeapon();
        applyAutoBlock();
        applyConsumables();
        applyChatSpammer();
    }

    /** PitchLock: clamp/lock the local player's pitch each tick. */
    private void applyPitchLock() {
        try {
            dev.aac.core.state.AacModule plm = RootState.get().modules().get("pitch_lock");
            if (!(plm instanceof dev.aac.core.modules.PitchLockModule) || !plm.isEnabled()) return;
            dev.aac.core.modules.PitchLockModule pl = (dev.aac.core.modules.PitchLockModule) plm;
            float current = pitch();
            float locked = pl.applyPitch(current);
            if (locked != current) setPitch(locked);
        } catch (Throwable ignored) {
        }
    }

    /** NoSlow: keep sprinting while using an item and holding forward. */
    private void applyNoSlow() {
        try {
            dev.aac.core.state.AacModule nsm = RootState.get().modules().get("no_slow");
            if (!(nsm instanceof dev.aac.core.modules.NoSlowModule) || !nsm.isEnabled()) return;
            dev.aac.core.modules.NoSlowModule ns = (dev.aac.core.modules.NoSlowModule) nsm;
            if (ns.shouldKeepSprinting(useKeyDown(), forwardKeyDown(), this) && !isSprinting()) {
                setSprinting(true);
            }
        } catch (Throwable ignored) {
        }
    }

    /** NoFall: clear accumulated fall distance when falling far enough. */
    private void applyNoFall() {
        try {
            dev.aac.core.state.AacModule nfm = RootState.get().modules().get("no_fall");
            if (!(nfm instanceof dev.aac.core.modules.NoFallModule) || !nfm.isEnabled()) return;
            dev.aac.core.modules.NoFallModule nf = (dev.aac.core.modules.NoFallModule) nfm;
            Object p = player();
            if (p == null) return;
            ensurePlayer(p);
            if (fFallDistance == null) return;
            double fall = getDouble(fFallDistance, p);
            if (nf.shouldReset(getBool(fOnGround, p), fall, this)) {
                fFallDistance.setDouble(p, 0.0);
            }
        } catch (Throwable ignored) {
        }
    }

    /** AntiVoid: jump when falling toward the void below the configured height. */
    private void applyAntiVoid() {
        try {
            dev.aac.core.state.AacModule avm = RootState.get().modules().get("anti_void");
            if (!(avm instanceof dev.aac.core.modules.AntiVoidModule) || !avm.isEnabled()) return;
            dev.aac.core.modules.AntiVoidModule av = (dev.aac.core.modules.AntiVoidModule) avm;
            Object p = player();
            if (p == null) return;
            ensurePlayer(p);
            if (fMotionY == null) return;
            double vy = getDouble(fMotionY, p);
            if (av.shouldSave(getBool(fOnGround, p), playerY(), vy, this)) {
                jump();
            }
        } catch (Throwable ignored) {
        }
    }

    /** AutoWeapon: switch to the best sword/axe in the hotbar. */
    private void applyAutoWeapon() {
        try {
            dev.aac.core.state.AacModule awm = RootState.get().modules().get("auto_weapon");
            if (!(awm instanceof dev.aac.core.modules.AutoWeaponModule) || !awm.isEnabled()) return;
            dev.aac.core.modules.AutoWeaponModule aw = (dev.aac.core.modules.AutoWeaponModule) awm;
            Object[] inv = mainInventory();
            if (inv == null) return;
            int[] kind = new int[9];
            double[] dmg = new double[9];
            for (int i = 0; i < 9 && i < inv.length; i++) {
                if (inv[i] == null) continue;
                String name = stackName(inv[i]);
                int k = weaponKind(name);
                kind[i] = k;
                dmg[i] = k == 0 ? 0.0 : weaponDamage(name);
            }
            int current = selectedSlot();
            int best = aw.bestSlot(kind, dmg, current);
            if (best != current && aw.shouldSwitch(best, current, this)) setSelectedSlot(best);
        } catch (Throwable ignored) {
        }
    }

    private static int weaponKind(String name) {
        if (name == null) return 0;
        if (name.endsWith("Sword")) return 1;
        if (name.endsWith("Axe")) return 2;
        return 0;
    }

    private static double weaponDamage(String name) {
        if (name == null) return 0.0;
        if (name.startsWith("diamond_")) return 7.0;
        if (name.startsWith("iron_")) return 6.0;
        if (name.startsWith("stone_")) return 5.0;
        if (name.startsWith("gold_") || name.startsWith("golden_")) return 4.0;
        if (name.startsWith("wood_") || name.startsWith("wooden_")) return 3.0;
        return 2.0;
    }

    /** Jump Reset: jump briefly when damaged while moving forward on the ground. */
    private void applyJumpReset() {
        try {
            dev.aac.core.state.AacModule jrm = RootState.get().modules().get("jump_reset");
            if (!(jrm instanceof dev.aac.core.modules.JumpResetModule) || !jrm.isEnabled()) return;
            dev.aac.core.modules.JumpResetModule jr = (dev.aac.core.modules.JumpResetModule) jrm;
            Object p = player();
            if (p == null) return;
            ensurePlayer(p);
            int hurt = fHurtTime == null ? 0 : fHurtTime.getInt(p);
            if (hurt > 0 && hurt >= 9 && jr.shouldJump(forwardKeyDown(), getBool(fOnGround, p), this)) {
                jump();
            }
        } catch (Throwable ignored) {
        }
    }

    /** Backtrack: record the crosshair target's position for delayed-combat sampling. */
    private void applyBacktrack() {
        try {
            dev.aac.core.state.AacModule btm = RootState.get().modules().get("backtrack");
            if (!(btm instanceof dev.aac.core.modules.BacktrackModule) || !btm.isEnabled()) return;
            dev.aac.core.modules.BacktrackModule bt = (dev.aac.core.modules.BacktrackModule) btm;
            Object e = crosshairEntity();
            if (e == null) return;
            Class<?> ec = e.getClass();
            double x = getDouble(findField(ec, names.fieldName(ENTITY, "posX")), e);
            double y = getDouble(findField(ec, names.fieldName(ENTITY, "posY")), e);
            double z = getDouble(findField(ec, names.fieldName(ENTITY, "posZ")), e);
            bt.record(System.nanoTime(), x, y, z);
        } catch (Throwable ignored) {
        }
    }

    private boolean invBound;
    private Field fMainInventory;
    private Method mGetUnlocalizedName, mGetFoodStats, mGetItemFromStack;
    private Field fFoodLevel, fStackItem;

    private void ensureInventory() {
        if (invBound) return;
        invBound = true;
        try {
            if (fInventoryPlayer != null) {
                fMainInventory = findField(runtimeClass("net/minecraft/entity/player/InventoryPlayer"),
                        names.fieldName("net/minecraft/entity/player/InventoryPlayer", "mainInventory"));
            }
            Class<?> es = runtimeClass("net/minecraft/item/ItemStack");
            if (es != null) {
                fStackItem = findField(es, names.fieldName("net/minecraft/item/ItemStack", "item"));
            }
            Class<?> item = runtimeClass("net/minecraft/item/Item");
            if (item != null) {
                mGetUnlocalizedName = findMethod(item, names.methodName("net/minecraft/item/Item", "getUnlocalizedName", "()Ljava/lang/String;"), new Class<?>[0]);
            }
            Class<?> player = runtimeClass("net/minecraft/entity/player/EntityPlayer");
            if (player != null) {
                mGetFoodStats = findMethod(player, names.methodName("net/minecraft/entity/player/EntityPlayer", "getFoodStats", "()Lnet/minecraft/util/FoodStats;"), new Class<?>[0]);
                fFoodLevel = findField(runtimeClass("net/minecraft/util/FoodStats"),
                        names.fieldName("net/minecraft/util/FoodStats", "foodLevel"));
            }
        } catch (Throwable ignored) {
        }
    }

    private Object[] mainInventory() {
        Object p = player();
        if (p == null) return null;
        ensurePlayer(p);
        ensureExtras();
        ensureInventory();
        try {
            if (fInventoryPlayer == null || fMainInventory == null) return null;
            Object inv = fInventoryPlayer.get(p);
            Object arr = inv == null ? null : fMainInventory.get(inv);
            return arr instanceof Object[] ? (Object[]) arr : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private String stackName(Object stack) {
        if (stack == null || fStackItem == null || mGetUnlocalizedName == null) return null;
        try {
            Object item = fStackItem.get(stack);
            if (item == null) return null;
            Object v = mGetUnlocalizedName.invoke(item);
            return v instanceof String ? (String) v : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Classifies hotbar stacks: 0 potion, 1 gapple, 2 pearl, 3 food, -1 other. */
    private static int itemKind(String name) {
        if (name == null) return -1;
        if (name.contains("potion")) return 0;
        if (name.contains("appleGold")) return 1;
        if (name.contains("enderPearl")) return 2;
        if (name.contains("apple") || name.contains("bread") || name.contains("beef") || name.contains("porkchop")
                || name.contains("chicken") || name.contains("fish") || name.contains("carrot") || name.contains("potato")
                || name.contains("melon") || name.contains("cookie") || name.contains("mushroomStew")
                || name.contains("rottenFlesh") || name.contains("spiderEye") || name.contains("pumpkinPie")) {
            return 3;
        }
        return -1;
    }

    private int countKind(int kind) {
        Object[] inv = mainInventory();
        if (inv == null) return 0;
        int n = 0;
        for (int i = 0; i < 9 && i < inv.length; i++) {
            if (inv[i] != null && itemKind(stackName(inv[i])) == kind) n++;
        }
        return n;
    }

    private int findKind(int kind) {
        Object[] inv = mainInventory();
        if (inv == null) return -1;
        for (int i = 0; i < 9 && i < inv.length; i++) {
            if (inv[i] != null && itemKind(stackName(inv[i])) == kind) return i;
        }
        return -1;
    }

    private int foodLevel() {
        Object p = player();
        if (p == null) return 20;
        ensurePlayer(p);
        ensureExtras();
        ensureInventory();
        try {
            if (mGetFoodStats == null || fFoodLevel == null) return 20;
            Object fs = mGetFoodStats.invoke(p);
            return fs == null ? 20 : fFoodLevel.getInt(fs);
        } catch (Throwable t) {
            return 20;
        }
    }

    /** Auto Heal / Throw Pot / Auto Eat / Auto Pearl. */
    /** Sprint Reset: clear sprint right after an attack according to the module. */
    private void applySprintReset() {
        try {
            dev.aac.core.state.AacModule srm = RootState.get().modules().get("sprint_reset");
            if (!(srm instanceof dev.aac.core.modules.SprintResetModule) || !srm.isEnabled()) return;
            dev.aac.core.modules.SprintResetModule sr = (dev.aac.core.modules.SprintResetModule) srm;
            if (sr.shouldReset(isSprinting(), forwardKeyDown(), true, this)) {
                setSprinting(false);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Auto Block: hold right-click with a sword while a target is in range. */
    private void applyAutoBlock() {
        try {
            dev.aac.core.state.AacModule abm = RootState.get().modules().get("auto_block");
            if (!(abm instanceof dev.aac.core.modules.AutoBlockModule) || !abm.isEnabled()) return;
            dev.aac.core.modules.AutoBlockModule ab = (dev.aac.core.modules.AutoBlockModule) abm;
            Object target = crosshairEntity();
            double dist = target == null ? 0.0 : targetDistance(target);
            String held = null;
            Object[] inv = mainInventory();
            if (inv != null) {
                int slot = selectedSlot();
                if (slot >= 0 && slot < inv.length && inv[slot] != null) held = stackName(inv[slot]);
            }
            boolean holdingSword = held != null && held.endsWith("Sword");
            if (ab.shouldBlock(holdingSword, dist, useKeyDown(), this)) rightClick();
        } catch (Throwable ignored) {
        }
    }

    private void applyConsumables() {
        try {
            ensureInventory();
            dev.aac.core.state.AacModule agm = RootState.get().modules().get("auto_gap");
            if (agm instanceof dev.aac.core.modules.AutoGapModule && agm.isEnabled()) {
                dev.aac.core.modules.AutoGapModule m = (dev.aac.core.modules.AutoGapModule) agm;
                int gapples = countKind(1);
                if (m.shouldEat(playerHealth(), gapples, this)) {
                    int slot = findKind(1);
                    if (slot >= 0) {
                        setSelectedSlot(slot);
                        rightClick();
                    }
                }
            }
            dev.aac.core.state.AacModule ahm = RootState.get().modules().get("auto_heal");
            if (ahm instanceof dev.aac.core.modules.AutoHealModule && ahm.isEnabled()) {
                dev.aac.core.modules.AutoHealModule m = (dev.aac.core.modules.AutoHealModule) ahm;
                int pots = countKind(0);
                int gapples = countKind(1);
                if (m.shouldHeal(playerHealth(), pots, gapples, this)) {
                    boolean potionMode = "POTION".equals(m.setting("mode").asModeName());
                    int slot = findKind(potionMode ? 0 : 1);
                    if (slot >= 0) {
                        setSelectedSlot(slot);
                        rightClick();
                    }
                }
            }
            dev.aac.core.state.AacModule tpm = RootState.get().modules().get("throw_pot");
            if (tpm instanceof dev.aac.core.modules.ThrowPotModule && tpm.isEnabled()) {
                dev.aac.core.modules.ThrowPotModule m = (dev.aac.core.modules.ThrowPotModule) tpm;
                int pots = countKind(0);
                if (m.shouldThrow(playerHealth(), pots, this)) {
                    int slot = findKind(0);
                    if (slot >= 0) {
                        setSelectedSlot(slot);
                        rightClick();
                    }
                }
            }
            dev.aac.core.state.AacModule aem = RootState.get().modules().get("auto_eat");
            if (aem instanceof dev.aac.core.modules.AutoEatModule && aem.isEnabled()) {
                dev.aac.core.modules.AutoEatModule m = (dev.aac.core.modules.AutoEatModule) aem;
                int foods = countKind(3);
                if (m.shouldEat(foodLevel(), foods, false, this)) {
                    int slot = findKind(3);
                    if (slot >= 0) {
                        setSelectedSlot(slot);
                        rightClick();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void ensureTweaks() {
        if (tweaksBound) return;
        tweaksBound = true;
        try {
            String tf = names.fieldName(MC, "timer");
            fTimer = tf == null ? null : findField(mcClass, tf);
            if (fTimer != null) {
                String ts = names.fieldName("net/minecraft/util/Timer", "timerSpeed");
                fTimerSpeed = ts == null ? null : findField(fTimer.getType(), ts);
            }
            Class<?> wc = runtimeClass("net/minecraft/world/World");
            if (wc != null) {
                String rain = names.methodName("net/minecraft/world/World", "setRainStrength", "(F)V");
                mSetRainStrength = rain == null ? null : findMethod(wc, rain, new Class<?>[]{float.class});
                String thunder = names.methodName("net/minecraft/world/World", "setThunderStrength", "(F)V");
                mSetThunderStrength = thunder == null ? null : findMethod(wc, thunder, new Class<?>[]{float.class});
            }
        } catch (Throwable ignored) {
        }
    }

    /** time_changer / weather_changer / timer. */
    private void applyWorldTweaks() {
        try {
            ensureTweaks();
            // Timer.
            dev.aac.core.state.AacModule tm = RootState.get().modules().get("timer");
            if (tm instanceof dev.aac.core.modules.TimerModule && fTimer != null && fTimerSpeed != null) {
                dev.aac.core.modules.TimerModule timer = (dev.aac.core.modules.TimerModule) tm;
                Object t = fTimer.get(minecraft);
                if (t != null) {
                    float mult = timer.isEnabled() ? timer.speedMultiplier(this) : 1.0f;
                    if (mult <= 0f) mult = 1.0f;
                    fTimerSpeed.setFloat(t, mult);
                }
            }
            Object w = world();
            if (w == null) return;
            dev.aac.core.state.AacModule tc = RootState.get().modules().get("time_changer");
            if (tc instanceof dev.aac.core.modules.TimeChangerModule) {
                dev.aac.core.modules.TimeChangerModule changer = (dev.aac.core.modules.TimeChangerModule) tc;
                if (changer.isEnabled() && changer.overridesTime()) {
                    int time = changer.worldTime();
                    if (time >= 0 && mSetWorldTime != null) mSetWorldTime.invoke(w, Long.valueOf(time));
                }
            }
            dev.aac.core.state.AacModule wcMod = RootState.get().modules().get("weather_changer");
            if (wcMod instanceof dev.aac.core.modules.WeatherChangerModule) {
                dev.aac.core.modules.WeatherChangerModule wc = (dev.aac.core.modules.WeatherChangerModule) wcMod;
                if (wc.isEnabled() && wc.overridesWeather()) {
                    int strength = wc.rainStrength();
                    float rain = strength <= 0 ? 0f : (strength >= 20 ? 1f : 0.6f);
                    if (mSetRainStrength != null) mSetRainStrength.invoke(w, Float.valueOf(rain));
                    if (mSetThunderStrength != null) mSetThunderStrength.invoke(w, Float.valueOf(strength >= 20 ? 1f : 0f));
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** Bridge Assist: hold sneak while bridging near the edge. */
    private void applyBridgeAssist() {
        try {
            dev.aac.core.state.AacModule bam = RootState.get().modules().get("bridge_assist");
            if (!(bam instanceof dev.aac.core.modules.BridgeAssistModule) || !bam.isEnabled()) return;
            dev.aac.core.modules.BridgeAssistModule ba = (dev.aac.core.modules.BridgeAssistModule) bam;
            Object p = player();
            if (p == null) return;
            ensurePlayer(p);
            boolean onGround = getBool(fOnGround, p);
            boolean sneak = ba.shouldSneak(onGround, backKeyDown(), forwardKeyDown(), this);
            if (sneak) setSneaking(true);
        } catch (Throwable ignored) {
        }
    }

    /** Anti AFK: periodic rotation + optional jump/swing. */
    private void applyAntiAfk() {
        try {
            dev.aac.core.state.AacModule aam = RootState.get().modules().get("anti_afk");
            if (!(aam instanceof dev.aac.core.modules.AntiAfkModule) || !aam.isEnabled()) return;
            dev.aac.core.modules.AntiAfkModule aa = (dev.aac.core.modules.AntiAfkModule) aam;
            if (aa.shouldAct(System.nanoTime(), this)) {
                setYaw(aa.nextYaw(yaw()));
                if (aa.setting("swing").asBool()) swing();
                if (aa.setting("jump").asBool()) jump();
            }
        } catch (Throwable ignored) {
        }
    }

    /** No Jump Delay: trigger jump as soon as the module allows it. */
    private void applyNoJumpDelay() {
        try {
            dev.aac.core.state.AacModule njm = RootState.get().modules().get("no_jump_delay");
            if (!(njm instanceof dev.aac.core.modules.NoJumpDelayModule) || !njm.isEnabled()) return;
            dev.aac.core.modules.NoJumpDelayModule nj = (dev.aac.core.modules.NoJumpDelayModule) njm;
            if (jumpKeyDown() && nj.canJump(this)) {
                jump();
            }
        } catch (Throwable ignored) {
        }
    }

    /** Sends the Chat Spammer module's next line when it is due. */
    private void applyChatSpammer() {
        try {
            dev.aac.core.state.AacModule cs = RootState.get().modules().get("chat_spammer");
            if (!(cs instanceof dev.aac.core.modules.ChatSpammerModule)) return;
            dev.aac.core.modules.ChatSpammerModule spammer = (dev.aac.core.modules.ChatSpammerModule) cs;
            if (!spammer.isEnabled()) return;
            String line = spammer.nextMessage(System.nanoTime());
            if (line != null && !line.isEmpty()) sendChat(line);
        } catch (Throwable ignored) {
        }
    }

    /** Feeds the TriggerBot module the current crosshair target and attacks when it says so. */
    private void applyTriggerBot() {
        try {
            dev.aac.core.state.AacModule tbm = RootState.get().modules().get("triggerbot");
            if (!(tbm instanceof dev.aac.core.modules.TriggerBotModule)) return;
            dev.aac.core.modules.TriggerBotModule tb = (dev.aac.core.modules.TriggerBotModule) tbm;
            Object target = crosshairEntity();
            double dist = target == null ? 0.0 : targetDistance(target);
            tb.onTarget(target != null, dist, RootState.get().ticks());
            if (tb.isEnabled() && tb.shouldAttack(this)) leftClick();
        } catch (Throwable ignored) {
        }
    }

    /** Writes the Fullbright module's gamma into GameSettings.gammaSetting (restores on disable). */
    private void applyFullbright() {
        try {
            if (!gammaBound) {
                gammaBound = true;
                Object gs = fGameSettings == null ? null : fGameSettings.get(minecraft);
                if (gs != null) {
                    String gf = names.fieldName("net/minecraft/client/settings/GameSettings", "gammaSetting");
                    fGamma = gf == null ? null : findField(gs.getClass(), gf);
                }
            }
            if (fGamma == null || fGameSettings == null) return;
            Object gs = fGameSettings.get(minecraft);
            if (gs == null) return;
            dev.aac.core.state.AacModule fb = RootState.get().modules().get("fullbright");
            if (!(fb instanceof dev.aac.core.modules.FullbrightModule)) return;
            dev.aac.core.modules.FullbrightModule full = (dev.aac.core.modules.FullbrightModule) fb;
            float cur = fGamma.getFloat(gs);
            if (Float.isNaN(originalGamma)) originalGamma = cur;
            if (full.isEnabled()) {
                fGamma.setFloat(gs, full.gammaToApply(originalGamma));
            } else if (cur != originalGamma) {
                fGamma.setFloat(gs, originalGamma);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Applies the Velocity module's motion scaling when the player starts taking damage. */
    private void applyVelocity() {
        try {
            dev.aac.core.state.AacModule vm = RootState.get().modules().get("velocity");
            if (!(vm instanceof dev.aac.core.modules.VelocityModule)) return;
            dev.aac.core.modules.VelocityModule velocity = (dev.aac.core.modules.VelocityModule) vm;
            Object p = player();
            if (p == null) { lastHurtForVelocity = 0; return; }
            ensurePlayer(p);
            if (fHurtTime == null) return;
            int hurt = fHurtTime.getInt(p);
            boolean increased = hurt > lastHurtForVelocity && hurt > 0;
            lastHurtForVelocity = hurt;
            if (!increased || !velocity.isEnabled() || !velocity.shouldModify(this)) return;
            double mx = getDouble(fMotionX, p);
            double mz = getDouble(fMotionZ, p);
            double my = getDouble(fMotionY, p);
            double[] out = velocity.modify(mx, mz, my);
            if (fMotionX != null) fMotionX.setDouble(p, out[0]);
            if (fMotionZ != null) fMotionZ.setDouble(p, out[1]);
            if (fMotionY != null) fMotionY.setDouble(p, out[2]);
        } catch (Throwable ignored) {
        }
    }

    /** Chunk workers supply only the block state, without a position. */
    @Override
    public void onRenderBlock(Object blockState) {
        if (blockState != null) blockRenderCalls.incrementAndGet();
    }

    public int blockRenderCalls() {
        return blockRenderCalls.get();
    }

    void resetBlockRenderCalls() {
        blockRenderCalls.set(0);
    }

    @Override
    public void onRenderEntity(Object entity) {
        if (entity == null) return;
        synchronized (renderedEntities) {
            int size = renderedEntities.size();
            if (size >= MAX_RENDERED_ENTITIES) return;
            for (int i = 0; i < size; i++) {
                if (renderedEntities.get(i) == entity) return;
            }
            renderedEntities.add(entity);
        }
    }

    /** Snapshot of entities seen since the last client tick, in render order. */
    List<Object> renderedEntitiesSnapshot() {
        synchronized (renderedEntities) {
            return new ArrayList<>(renderedEntities);
        }
    }

    @Override
    public void renderOverlay(Object guiIngame) {
        OverlayRenderer o = overlay;
        if (o == null) return;
        // Forge/Lunar call us from GuiIngame/GuiScreen (and clientRender); only draw from those
        // receivers here so the HUD isn't rendered twice per frame.
        if (guiIngame == null || guiIngame == minecraft) return;
        o.render(guiIngame);
    }

    // ---- reflection helpers ------------------------------------------------

    private Object player() {
        if (fPlayer == null) return null;
        try {
            return fPlayer.get(minecraft);
        } catch (Throwable t) {
            return null;
        }
    }

    private Object world() {
        if (fWorld == null) return null;
        try {
            return fWorld.get(minecraft);
        } catch (Throwable t) {
            return null;
        }
    }

    private void ensurePlayer(Object player) {
        if (player == null || player.getClass() == playerClass) return;
        playerClass = player.getClass();
        fPosX = pf(ENTITY, "posX");
        fPosY = pf(ENTITY, "posY");
        fPosZ = pf(ENTITY, "posZ");
        fYaw = pf(ENTITY, "rotationYaw");
        fPitch = pf(ENTITY, "rotationPitch");
        fMotionX = pf(ENTITY, "motionX");
        fMotionY = pf(ENTITY, "motionY");
        fMotionZ = pf(ENTITY, "motionZ");
        fOnGround = pf(ENTITY, "onGround");
        fFallDistance = pf(ENTITY, "fallDistance");
        fHurtTime = pf(LIVING, "hurtTime");
        fHealth = pf(LIVING, "health");
        mIsSprinting = pm(ENTITY, "isSprinting", "()Z");
        mSetSprinting = pm(ENTITY, "setSprinting", "(Z)V");
        mGetHealth = pm(LIVING, "getHealth", "()F");
    }

    private Field pf(String mcpOwner, String mcpField) {
        String runtime = names.fieldName(mcpOwner, mcpField);
        return runtime == null ? null : findField(playerClass, runtime);
    }

    private Method pm(String mcpOwner, String mcpName, String mcpDesc) {
        String runtime = names.methodName(mcpOwner, mcpName, mcpDesc);
        return runtime == null ? null : findMethod(playerClass, runtime, paramTypes(mcpDesc));
    }

    private static boolean getBool(Field f, Object on) {
        try {
            return f != null && f.getBoolean(on);
        } catch (Throwable t) {
            return false;
        }
    }

    private static float getFloat(Field f, Object on) {
        try {
            return f == null ? 0f : f.getFloat(on);
        } catch (Throwable t) {
            return 0f;
        }
    }

    private static double getDouble(Field f, Object on) {
        try {
            return f == null ? 0.0 : f.getDouble(on);
        } catch (Throwable t) {
            return 0.0;
        }
    }

    private static void setFloat(Field f, Object on, float v) {
        try {
            if (f != null) f.setFloat(on, v);
        } catch (Throwable ignored) {
        }
    }

    private void ensureKeys() {
        if (keysBound || fGameSettings == null) return;
        try {
            Object gs = fGameSettings.get(minecraft);
            if (gs == null) return;
            kbAttack = gsField(gs, "keyBindAttack");
            kbUse = gsField(gs, "keyBindUseItem");
            kbForward = gsField(gs, "keyBindForward");
            kbJump = gsField(gs, "keyBindJump");
            kbBack = gsField(gs, "keyBindBack");
            kbSneak = gsField(gs, "keyBindSneak");
            Object any = kbAttack != null ? kbAttack : (kbForward != null ? kbForward : kbUse);
            if (any != null) {
                String pressed = names.fieldName(KEY_BINDING, "pressed");
                if (pressed != null) fKeyPressed = findField(any.getClass(), pressed);
            }
            keysBound = true;
        } catch (Throwable t) {
            keysBound = true;
        }
    }

    private Object gsField(Object gs, String mcpField) {
        String runtime = names.fieldName(GAME_SETTINGS, mcpField);
        if (runtime == null) return null;
        try {
            Field f = findField(gs.getClass(), runtime);
            return f == null ? null : f.get(gs);
        } catch (Throwable t) {
            return null;
        }
    }

    private boolean keyDown(Object kb) {
        ensureKeys();
        return kb != null && fKeyPressed != null && getBool(fKeyPressed, kb);
    }

    // ---- GameApi -----------------------------------------------------------

    @Override
    public boolean inGame() {
        return minecraft != null && mcClass != null;
    }

    @Override
    public boolean inWorld() {
        return world() != null && player() != null;
    }

    @Override
    public double playerX() {
        Object p = player();
        ensurePlayer(p);
        return getDouble(fPosX, p);
    }

    @Override
    public double playerY() {
        Object p = player();
        ensurePlayer(p);
        return getDouble(fPosY, p);
    }

    @Override
    public double playerZ() {
        Object p = player();
        ensurePlayer(p);
        return getDouble(fPosZ, p);
    }

    @Override
    public float yaw() {
        Object p = player();
        ensurePlayer(p);
        return getFloat(fYaw, p);
    }

    @Override
    public float pitch() {
        Object p = player();
        ensurePlayer(p);
        return getFloat(fPitch, p);
    }

    @Override
    public void setYaw(float yaw) {
        Object p = player();
        ensurePlayer(p);
        setFloat(fYaw, p, yaw);
    }

    @Override
    public void setPitch(float pitch) {
        Object p = player();
        ensurePlayer(p);
        setFloat(fPitch, p, pitch);
    }

    @Override
    public float playerHealth() {
        Object p = player();
        if (p == null) return 0f;
        ensurePlayer(p);
        try {
            if (mGetHealth != null) {
                Object v = mGetHealth.invoke(p);
                if (v instanceof Number) return ((Number) v).floatValue();
            }
        } catch (Throwable ignored) {
        }
        return getFloat(fHealth, p);
    }

    @Override
    public int playerHurtTime() {
        Object p = player();
        if (p == null) return 0;
        ensurePlayer(p);
        try {
            return fHurtTime == null ? 0 : fHurtTime.getInt(p);
        } catch (Throwable t) {
            return 0;
        }
    }

    @Override
    public boolean isSprinting() {
        Object p = player();
        if (p == null) return false;
        ensurePlayer(p);
        try {
            return mIsSprinting != null && mIsSprinting.invoke(p) == Boolean.TRUE;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void setSprinting(boolean sprinting) {
        Object p = player();
        if (p == null) return;
        ensurePlayer(p);
        try {
            if (mSetSprinting != null) mSetSprinting.invoke(p, Boolean.valueOf(sprinting));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public boolean attackKeyDown() { return keyDown(kbAttack); }

    @Override
    public boolean useKeyDown() { return keyDown(kbUse); }

    @Override
    public boolean forwardKeyDown() { return keyDown(kbForward); }

    @Override
    public boolean jumpKeyDown() { return keyDown(kbJump); }

    @Override
    public boolean backKeyDown() { return keyDown(kbBack); }

    @Override
    public void jump() {
        Object p = player();
        if (p == null) return;
        ensurePlayer(p);
        ensureExtras();
        try {
            if (mJump != null) mJump.invoke(p);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void leftClick() {
        if (!attackAllowed()) return;
        try {
            dev.aac.core.state.AacModule nhd = RootState.get().modules().get("no_hit_delay");
            if (nhd instanceof dev.aac.core.modules.NoHitDelayModule
                    && !((dev.aac.core.modules.NoHitDelayModule) nhd).canAttack(this)) return;
            dev.aac.core.state.AacModule reach = RootState.get().modules().get("reach");
            dev.aac.core.state.AacModule lagRange = RootState.get().modules().get("lag_range");
            Object target = crosshairEntity();
            if (target != null) {
                double dist = targetDistance(target);
                if (reach instanceof dev.aac.core.modules.ReachModule
                        && ((dev.aac.core.modules.ReachModule) reach).isEnabled()
                        && !((dev.aac.core.modules.ReachModule) reach).canReach(dist, this)) return;
                if (lagRange instanceof dev.aac.core.modules.LagRangeModule
                        && ((dev.aac.core.modules.LagRangeModule) lagRange).isEnabled()
                        && !((dev.aac.core.modules.LagRangeModule) lagRange).canHit(dist, this)) return;
            }
            if (mClickMouse != null) {
                // clickMouse only fires when the vanilla hit cooldown (leftClickCounter) is 0; the
                // auto clicker's own humanized rate limiter decides when a click happens.
                if (fLeftClickCounter != null) fLeftClickCounter.setInt(minecraft, 0);
                mClickMouse.invoke(minecraft);
                RootState.get().modules().dispatchAttack(this);
                applySprintReset();
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void rightClick() {
        try {
            if (mRightClickMouse != null) {
                if (fRightClickDelayTimer != null) fRightClickDelayTimer.setInt(minecraft, 0);
                mRightClickMouse.invoke(minecraft);
            }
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

    @Override
    public long tickCount() {
        return RootState.get().ticks();
    }

    @Override
    public void chat(String text) {
        if (text == null) return;
        try {
            Object p = player();
            if (p == null) return;
            ensureChat(p);
            if (ctChatText != null && mAddChatMessage != null) {
                mAddChatMessage.invoke(p, ctChatText.newInstance(text));
            }
        } catch (Throwable ignored) {
        }
    }

    private void ensureChat(Object player) {
        if (chatBound) return;
        chatBound = true;
        try {
            String component = names.className("net/minecraft/util/IChatComponent");
            String text = names.className("net/minecraft/util/ChatComponentText");
            if (component == null || text == null) return;
            Class<?> cComponent = Class.forName(component.replace('/', '.'), false, loader);
            Class<?> cText = Class.forName(text.replace('/', '.'), false, loader);
            ctChatText = cText.getConstructor(String.class);
            String method = names.methodName("net/minecraft/entity/player/EntityPlayer", "addChatMessage",
                    "(Lnet/minecraft/util/IChatComponent;)V");
            if (method == null) method = names.methodName(ENTITY, "addChatMessage", "(Lnet/minecraft/util/IChatComponent;)V");
            if (method != null) mAddChatMessage = findMethod(player.getClass(), method, new Class<?>[]{cComponent});
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void notify(String text) {
        // Rendered by the HUD layer; chat is the fallback channel for now.
        chat(text);
    }

    public Object minecraft() { return minecraft; }

    public Object currentScreen() {
        try {
            return fCurrentScreen == null ? null : fCurrentScreen.get(minecraft);
        } catch (Throwable t) {
            return null;
        }
    }

    // ---- HudSource ---------------------------------------------------------

    @Override
    public void fillArmor(dev.aac.core.modules.hud.ArmorStatusModel model) {
        if (model == null) return;
        model.clearAll();
        Object p = player();
        if (p == null) return;
        try {
            Field fInventory = findField(p.getClass(), names.fieldName("net/minecraft/entity/player/EntityPlayer", "inventory"));
            Object inv = fInventory == null ? null : fInventory.get(p);
            if (inv == null) return;
            Field fArmor = findField(inv.getClass(), names.fieldName("net/minecraft/entity/player/InventoryPlayer", "armorInventory"));
            Object arr = fArmor == null ? null : fArmor.get(inv);
            if (!(arr instanceof Object[])) return;
            Object[] stacks = (Object[]) arr;
            // Vanilla armorInventory order: 0 = boots, 1 = leggings, 2 = chestplate, 3 = helmet.
            dev.aac.core.modules.hud.ArmorStatusModel.Slot[] slots = {
                    dev.aac.core.modules.hud.ArmorStatusModel.Slot.BOOTS,
                    dev.aac.core.modules.hud.ArmorStatusModel.Slot.LEGGINGS,
                    dev.aac.core.modules.hud.ArmorStatusModel.Slot.CHESTPLATE,
                    dev.aac.core.modules.hud.ArmorStatusModel.Slot.HELMET
            };
            for (int i = 0; i < 4 && i < stacks.length; i++) {
                Object stack = stacks[i];
                if (stack == null) continue;
                int dmg = (int) getDouble(findField(stack.getClass(), names.fieldName("net/minecraft/item/ItemStack", "itemDamage")), stack);
                Object item = getFieldValue(stack, names.fieldName("net/minecraft/item/ItemStack", "item"));
                int max = 0;
                String itemName = null;
                if (item != null) {
                    Method maxDmg = findMethod(item.getClass(), names.methodName("net/minecraft/item/Item", "getMaxDamage", "()I"), new Class<?>[0]);
                    if (maxDmg != null) {
                        Object v = maxDmg.invoke(item);
                        if (v instanceof Number) max = ((Number) v).intValue();
                    }
                    Method disp = findMethod(item.getClass(), names.methodName("net/minecraft/item/Item", "getItemStackDisplayName",
                            "(Lnet/minecraft/item/ItemStack;)Ljava/lang/String;"), new Class<?>[]{stack.getClass()});
                    if (disp != null) {
                        Object v = disp.invoke(item, stack);
                        if (v instanceof String) itemName = (String) v;
                    }
                }
                int durability = max > 0 ? Math.max(0, max - dmg) : 0;
                model.set(new dev.aac.core.modules.hud.ArmorStatusModel.Piece(slots[i], itemName, durability, max));
            }
        } catch (Throwable t) {
            AacLog.warn("armor hud read failed: " + t);
        }
    }

    @Override
    public void fillPotions(dev.aac.core.modules.hud.PotionStatusModel model) {
        if (model == null) return;
        model.clear();
        Object p = player();
        if (p == null) return;
        try {
            Field fMap = findField(p.getClass(), names.fieldName("net/minecraft/entity/EntityLivingBase", "activePotionsMap"));
            Object map = fMap == null ? null : fMap.get(p);
            if (!(map instanceof java.util.Map)) return;
            for (Object o : ((java.util.Map<?, ?>) map).values()) {
                if (o == null) continue;
                int id = (int) getDouble(findField(o.getClass(), names.fieldName("net/minecraft/potion/PotionEffect", "potionID")), o);
                int amp = (int) getDouble(findField(o.getClass(), names.fieldName("net/minecraft/potion/PotionEffect", "amplifier")), o);
                int dur = (int) getDouble(findField(o.getClass(), names.fieldName("net/minecraft/potion/PotionEffect", "duration")), o);
                boolean ambient = getBool(findField(o.getClass(), names.fieldName("net/minecraft/potion/PotionEffect", "isAmbient")), o);
                String name = potionName(id);
                model.set(new dev.aac.core.modules.hud.PotionStatusModel.Effect(name, amp, dur, ambient));
            }
        } catch (Throwable t) {
            AacLog.warn("potion hud read failed: " + t);
        }
    }

    private String potionName(int id) {
        try {
            Field types = findField(runtimeClass("net/minecraft/potion/Potion"), names.fieldName("net/minecraft/potion/Potion", "potionTypes"));
            Object arr = types == null ? null : types.get(null);
            if (arr != null && arr.getClass().isArray() && id >= 0 && id < java.lang.reflect.Array.getLength(arr)) {
                Object potion = java.lang.reflect.Array.get(arr, id);
                if (potion != null) {
                    Method getName = findMethod(potion.getClass(), names.methodName("net/minecraft/potion/Potion", "getName", "()Ljava/lang/String;"), new Class<?>[0]);
                    if (getName != null) {
                        Object v = getName.invoke(potion);
                        if (v instanceof String) {
                            String s = (String) v;
                            if (s.startsWith("potion.")) s = s.substring(7);
                            return prettify(s);
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return "Potion " + id;
    }

    private static String prettify(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (i == 0) sb.append(Character.toUpperCase(c));
            else if (Character.isUpperCase(c)) sb.append(' ').append(c);
            else sb.append(c);
        }
        return sb.toString();
    }

    @Override
    public String targetName() {
        Object e = crosshairEntity();
        if (e == null) return null;
        try {
            Method getName = findMethod(e.getClass(), names.methodName("net/minecraft/entity/Entity", "getName", "()Ljava/lang/String;"), new Class<?>[0]);
            if (getName != null) {
                Object v = getName.invoke(e);
                if (v instanceof String) return (String) v;
            }
        } catch (Throwable ignored) {
        }
        return e.getClass().getSimpleName();
    }

    @Override
    public double targetHealth() {
        Object e = crosshairEntity();
        if (e == null) return -1.0;
        try {
            Method gh = findMethod(e.getClass(), names.methodName("net/minecraft/entity/EntityLivingBase", "getHealth", "()F"), new Class<?>[0]);
            if (gh != null) {
                Object v = gh.invoke(e);
                if (v instanceof Number) return ((Number) v).doubleValue();
            }
        } catch (Throwable ignored) {
        }
        return -1.0;
    }

    @Override
    public boolean hasTarget() {
        return crosshairEntity() != null;
    }

    @Override
    public java.util.List<EspTarget> espTargets() {
        java.util.List<EspTarget> out = new java.util.ArrayList<EspTarget>();
        Object self = player();
        if (self == null) return out;
        try {
            Object w = world();
            if (w == null) return out;
            if (!playerEntitiesBound) {
                playerEntitiesBound = true;
                String runtime = names.fieldName("net/minecraft/world/World", "playerEntities");
                if (runtime != null) fPlayerEntities = findField(w.getClass(), runtime);
            }
            if (fPlayerEntities == null) return out;
            Object raw = fPlayerEntities.get(w);
            if (!(raw instanceof Iterable)) return out;
            double px = playerX(), py = playerY(), pz = playerZ();
            for (Object e : (Iterable<?>) raw) {
                if (e == null || e == self) continue;
                Class<?> ec = e.getClass();
                double x = getDouble(findField(ec, names.fieldName(ENTITY, "posX")), e);
                double y = getDouble(findField(ec, names.fieldName(ENTITY, "posY")), e);
                double z = getDouble(findField(ec, names.fieldName(ENTITY, "posZ")), e);
                double wd = getDouble(findField(ec, names.fieldName(ENTITY, "width")), e);
                double ht = getDouble(findField(ec, names.fieldName(ENTITY, "height")), e);
                if (wd <= 0) wd = 0.6;
                if (ht <= 0) ht = 1.8;
                double dist = Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz));
                double health = 1.0;
                try {
                    Method gh = findMethod(ec, names.methodName("net/minecraft/entity/EntityLivingBase", "getHealth", "()F"), new Class<?>[0]);
                    if (gh != null) {
                        Object v = gh.invoke(e);
                        if (v instanceof Number) health = ((Number) v).doubleValue();
                    }
                } catch (Throwable ignored) {
                }
                String name = null;
                try {
                    Method gn = findMethod(ec, names.methodName("net/minecraft/entity/Entity", "getName", "()Ljava/lang/String;"), new Class<?>[0]);
                    if (gn != null) {
                        Object v = gn.invoke(e);
                        if (v instanceof String) name = (String) v;
                    }
                } catch (Throwable ignored) {
                }
                out.add(new EspTarget(x, y, z, wd, ht, name, health, true, dist));
            }
        } catch (Throwable t) {
            return out;
        }
        return out;
    }

    @Override
    public double eyeX() { return playerX(); }

    @Override
    public double eyeY() {
        Object p = player();
        return playerY() + (p == null ? 1.62 : eyeHeight(p));
    }

    @Override
    public double eyeZ() { return playerZ(); }

    @Override
    public float cameraYaw() { return yaw(); }

    @Override
    public float cameraPitch() { return pitch(); }

    @Override
    public float fovDegrees() {
        try {
            Object gs = fGameSettings == null ? null : fGameSettings.get(minecraft);
            if (gs != null) {
                String fovField = names.fieldName("net/minecraft/client/settings/GameSettings", "fovSetting");
                Field f = fovField == null ? null : findField(gs.getClass(), fovField);
                if (f != null) {
                    float v = f.getFloat(gs);
                    if (v > 1f) return v;
                }
            }
        } catch (Throwable ignored) {
        }
        return 70f;
    }

    private static Object getFieldValue(Object on, String name) {
        Field f = findField(on == null ? null : on.getClass(), name);
        if (f == null) return null;
        try {
            return f.get(on);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Display name of the resolved namespace mode, for diagnostics. */
    public String describe() {
        return "mode=" + (names == null ? "?" : names.mode().toString())
                + " player=" + (fPlayer != null) + " world=" + (fWorld != null)
                + " settings=" + (fGameSettings != null) + " click=" + (mClickMouse != null)
                + " keys=" + (kbAttack != null) + " sprint=" + (mSetSprinting != null)
                + " hurt=" + (fHurtTime != null) + " chat=" + (ctChatText != null);
    }
}
