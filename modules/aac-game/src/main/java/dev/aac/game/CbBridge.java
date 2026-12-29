package dev.aac.game;

import dev.aac.api.Environment;
import dev.aac.api.Namespace;
import dev.aac.core.AacLog;
import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;
import dev.aac.core.modules.AntiAfkModule;
import dev.aac.core.modules.ArmorSwitchModule;
import dev.aac.core.modules.AutoArmorModule;
import dev.aac.core.modules.AutoEatModule;
import dev.aac.core.modules.AutoGapModule;
import dev.aac.core.modules.AutoHealModule;
import dev.aac.core.modules.AutoItemModule;
import dev.aac.core.modules.AutoPearlModule;
import dev.aac.core.modules.AutoToolModule;
import dev.aac.core.modules.AutoWeaponModule;
import dev.aac.core.modules.NoSlowModule;
import dev.aac.core.modules.RefillModule;
import dev.aac.core.modules.SafeWalkModule;
import dev.aac.core.modules.ThrowDebuffModule;
import dev.aac.core.modules.ThrowPotModule;
import dev.aac.core.state.AacModule;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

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
    private Field fOnGround, fHurtTime, fHealthData;
    private Method mIsSprinting, mSetSprinting, mHealthGetter, mJump, mSwing, mUsingItem;
    private Constructor<?> boundingBox;
    private Method mBlockCollisions, mPhysicalKey;
    private Field fInventory, fCurrentItem, fMainInventory, fStackSize, fItem, fDamage;
    private Field fArmor, fTag, fCursor, fController, fOpenContainer, fPlayerContainer, fWindowId;
    private Method mDisplayName, mMaxDamage, mDamage, mDamageable, mWindowClick;
    private Field fHitResult, fHitKind, fBlockHit, fPlayers, fActiveEffects;
    private Method mHitPos, mStateAt, mBlock, mMaterial, mToolOptional, mSpeed, mHarvest;
    private Method mSpectator, mTeammate, mVisible;
    private Method mItemId, mFoodStats, mFoodLevel, mEffects, mEffectId;
    private Class<?> foodType;
    private final Set<String> warnings = new HashSet<>();
    private boolean autoSneaking;
    private AacModule heldUse;
    private long nextUseTick;
    // KeyBinding pressed flag and key code getter.
    private Field fPressed;
    private Method mKeyCode;
    // GameSettings key binding fields.
    private Field fAttackKey, fUseKey, fForwardKey, fJumpKey, fSneakKey;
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
            // Entity.setAngles updates these fields and clamps the second to +/-90.
            fYaw = field(entity, "IlIIlIlllIllIIIIIllIlllll");
            fPitch = field(entity, "IllIIllIlIllIIIlIlIllIIll");
            fOnGround = field(entity, "IlIIIIIllIlIIlIIIlIlllIlI");
            // Flag 3, including the local player's sprint timer override.
            mIsSprinting = method(entity, "IlllIlIIIlIIllIIllIllIllI");
            mSetSprinting = methodWith(entity, "IlIIllllIIIIIlIIIIllIIIll", boolean.class);
            // docs/CB_WORLD_ENTITIES.md: Entity.f_() returns the display name; the older
            // IllIllllIIIIIlIIlIllllllI() is only a helper call.
            mGetEntityName = methodWith(entity, "f_", null);
        }
        Class<?> kb = classFor(CB_KEYBIND);
        if (kb != null) {
            fPressed = field(kb, "IllllIIlIIIlllllIIIlIlIlI");
            mKeyCode = methodWith(kb, "IlIIIlIllIlIlIlIlIIIIIIll", null);
            mPhysicalKey = methodWith(classFor(CB_SETTINGS), "IlIIIlIllIlIlIlIlIIIIIIll", kb);
        }
        Class<?> player = classFor(CB_PLAYER);
        if (player != null) {
            fHurtTime = field(player, "IllllIIIlIIIlIllIIIIIllIl");
            fHealthData = field(player, "IllIlllIIIIIlIIlIIIIlIlIl");
            mHealthGetter = methodWith(player, "IlIlIlIllIlIlllIllIIIlIlI", null);
            mJump = method(player, "IlIIlIIIlIIlIllIlIlllIIII");
            mSwing = method(player, "IlllIlllIlIlIIIllIllIlIlI");
        }
        bindActions();
        bindKeys();
    }

    private void bindActions() {
        Class<?> player = classFor("IlIIlllIIIIlIllllIIlIIllI");
        mUsingItem = method(player, "IllIIIllllIIlIllIllIIllll");
        mFoodStats = method(player, "IlIlllIIlIIlIIllIIlIlIlll");
        if (mFoodStats != null) mFoodLevel = method(mFoodStats.getReturnType(), "IllIIlIlIlllIllIlIlllIlll");
        Class<?> stack = classFor("IllllIIlIlIIIIIIIIIIIIIlI");
        bindInventory(player, stack);
        bindMining(stack);
        Class<?> living = classFor(CB_PLAYER);
        fActiveEffects = field(living, "IlIIIllIIIIIIIIllIIllIllI");
        if (fWorld != null) fPlayers = field(fWorld.getType(), "IlIIIllllIllIIIIlIlllIlll");
        mSpectator = method(player, "IlIlIlIIlIIllIIIlllIIlIII");
        if (living != null) mTeammate = methodWith(living, "IllIIIIllIIlIIIllIIllIlll", living);
        if (entityType != null) mVisible = methodWith(living, "IlIIlIlIlIIlIIIIlIlIIIlll", entityType);
        foodType = classFor("IllllllIIlIlllIllIIllIIIl");
        if (stack != null) mEffects = methodWith(classFor("IllIllIIIlIlIllIIIIllIIII"), "IllllIIlIIIlllllIIIlIlIlI", stack);
        mEffectId = method(classFor("IlllIllIIlIlIllIIIlIIllIl"), "IlIIllIIIIlIlIllIlIIlIlll");

        Class<?> box = classFor("IlllIIllIIIlIlllllllllIIl");
        if (box != null && fWorld != null) {
            try {
                boundingBox = box.getConstructor(double.class, double.class, double.class,
                        double.class, double.class, double.class);
                mBlockCollisions = methodWith(fWorld.getType(), "IllIIlIlIlllIllIlIlllIlll", box);
            } catch (Throwable t) {
                warnOnce("safe_walk collision binding", t);
            }
        }
    }

    private void bindInventory(Class<?> player, Class<?> stack) {
        // runTick writes hotbar indices 0..8 to currentItem at bytecode offset 1802.
        fInventory = field(player, "IlIIllIlllIlIlIIIIIIllIIl");
        if (fInventory != null) {
            Class<?> inv = fInventory.getType();
            fCurrentItem = field(inv, "IllIIlIlIlllIllIlIlllIlll");
            fMainInventory = field(inv, "IlIIllIIIIlIlIllIlIIlIlll");
            fArmor = field(inv, "IlIIIIlIIlIlIlIllllIlIllI");
            fCursor = field(inv, "IlIlIlIIlIIllIIIlllIIlIII");
        }
        fStackSize = field(stack, "IlIlllIIIlllllllIIIIlIllI");
        fDamage = field(stack, "IlIlllIlIlIIIIIIllIIIllll");
        fItem = field(stack, "IllIIlIlIlllIllIlIlllIlll");
        fTag = field(stack, "IlIlIlIIlIIllIIIlllIIlIII");
        if (fItem != null) mItemId = methodWith(fItem.getType(), "IlIIIlIllIlIlIlIlIIIIIIll", fItem.getType());
        mDisplayName = method(stack, "IlIlIllllIIIllIlIIlIllI");
        if (mDisplayName == null) mDisplayName = method(stack, "IlIlIllllIIIllIlIlIIlIllI");
        // The patched stack's tooltip subtracts damage from IllIIII... (offset 1796).
        // In that build the getter documented as max damage returns the stack limit.
        mMaxDamage = method(stack, "IllIIIIllIIlIIIllIIllIlll");
        if (mMaxDamage == null) mMaxDamage = method(stack, "IlIIllIIIIlIlIllIlIIlIlll");
        mDamage = method(stack, "IlIlIlIIlIIllIIIlllIIlIII");
        mDamageable = method(stack, "IlIIIllIlIlIlllIlIlIIllII");

        fController = field(mcClass, "IllIIIlIlIIIlIlIllIIllllI");
        fOpenContainer = field(player, "IlIllllIlIllIIIIIlIlIIllI");
        fPlayerContainer = field(player, "IlIllIllllIIIIllllIIlllIl");
        if (fOpenContainer != null) fWindowId = field(fOpenContainer.getType(), "IlIIIllIlIlIlllIlIlIIllII");
        if (fController != null && player != null && stack != null) {
            try {
                // PlayerController invokes slotClick and sends the resulting transaction.
                Method click = fController.getType().getDeclaredMethod("IlIIIlIllIlIlIlIlIIIIIIll",
                        int.class, int.class, int.class, int.class, player);
                if (click.getReturnType() == stack) {
                    click.setAccessible(true);
                    mWindowClick = click;
                }
            } catch (Throwable t) {
                warnOnce("window click binding", t);
            }
        }
    }

    private void bindMining(Class<?> stack) {
        fHitResult = field(mcClass, CB_HIT_RESULT);
        if (fHitResult == null || fWorld == null) return;
        fHitKind = field(fHitResult.getType(), "IllIIIIllIIlIIIllIIllIlll");
        if (fHitKind != null) fBlockHit = field(fHitKind.getType(), "IlIlIllllIIIllIlIlIIlIllI");
        mHitPos = method(fHitResult.getType(), "IlIIIlIllIlIlIlIlIIIIIIll");
        if (mHitPos != null) mStateAt = methodWith(fWorld.getType(), "IllIIIIllIIlIIIllIIllIlll", mHitPos.getReturnType());
        if (mStateAt != null) mBlock = method(mStateAt.getReturnType(), "IlIIllllIIIIIlIIIIllIIIll");
        if (mBlock == null) return;
        Class<?> block = mBlock.getReturnType();
        mMaterial = method(block, "IllIllIIlIIIlIlIlIlIIIIll");
        if (mMaterial != null) mToolOptional = method(mMaterial.getReturnType(), "IlIIIIlIIlIlIlIllllIlIllI");
        mSpeed = methodWith(stack, "IlIIllllIIIIIlIIIIllIIIll", block);
        mHarvest = methodWith(stack, "IllIIIIllIIlIIIllIIllIlll", block);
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
            fSneakKey = field(gsClass, "IlllIllIIIIllIlllllIIlIII");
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
        try {
            // ModuleManager already dispatches SprintModule.onTick(this) once per world tick.
            RootState.get().tick();
        } catch (Throwable t) {
            warnOnce("core tick", t);
            releaseSneak();
            releaseUse();
            return;
        }
        boolean active = inWorld() && mcField(fScreen) == null;
        try {
            applySafeWalk(active);
        } catch (Throwable t) {
            warnOnce("safe_walk", t);
            releaseSneak();
        }
        try {
            applyHotbar(active);
        } catch (Throwable t) {
            warnOnce("hotbar", t);
            releaseUse();
        }
        if (!active) return;
        try {
            NoSlowModule slow = enabled("no_slow", NoSlowModule.class);
            if (slow != null && !isSprinting()
                    && slow.shouldKeepSprinting(useKeyDown() || usingItem(), forwardKeyDown(), this)) {
                setSprinting(true);
            }
        } catch (Throwable t) {
            warnOnce("no_slow", t);
        }
        try {
            AntiAfkModule afk = enabled("anti_afk", AntiAfkModule.class);
            if (afk != null && afk.shouldAct(System.nanoTime(), this)) {
                if (afk.setting("rotate").asNumber() > 0) setYaw(afk.nextYaw(yaw()));
                if (afk.setting("swing").asBool()) swing();
                if (afk.setting("jump").asBool() && fOnGround != null && fOnGround.getBoolean(player())) jump();
            }
        } catch (Throwable t) {
            warnOnce("anti_afk", t);
        }
        // Scaffold needs a verified placeable stack and a supporting face under the crosshair.
        // shouldPlace() and a collision query alone cannot tell what rightClick() would use.
    }

    private <T extends AacModule> T enabled(String id, Class<T> type) {
        AacModule module = RootState.get().modules().get(id);
        return type.isInstance(module) && module.isEnabled() ? type.cast(module) : null;
    }

    private void warnOnce(String action, Throwable failure) {
        if (warnings.add(action)) {
            AacLog.warn("cb " + action + (failure == null ? " unavailable" : " failed: " + failure));
        }
    }

    private void applySafeWalk(boolean active) throws IllegalAccessException {
        SafeWalkModule walk = active ? enabled("safe_walk", SafeWalkModule.class) : null;
        if (walk == null) {
            releaseSneak();
            return;
        }
        if (fOnGround == null || fPosX == null || fPosY == null || fPosZ == null || fYaw == null
                || mBlockCollisions == null || boundingBox == null || fSneakKey == null || fPressed == null) {
            warnOnce("safe_walk bindings", null);
            releaseSneak();
            return;
        }
        boolean sneak = walk.shouldSneak(fOnGround.getBoolean(player()), playerX(), playerY(), playerZ(),
                yaw(), this::hasSupport, this);
        if (!sneak) releaseSneak();
        else if (!isSneaking()) {
            setSneaking(true);
            autoSneaking = isSneaking();
        }
    }

    private boolean hasSupport(int x, int y, int z) {
        try {
            Object box = boundingBox.newInstance((double) x, y + 0.99, (double) z, x + 1.0, y + 1.0, z + 1.0);
            return !((List<?>) mBlockCollisions.invoke(mcField(fWorld), box)).isEmpty();
        } catch (Throwable t) {
            warnOnce("safe_walk collision query", t);
            return true; // Unknown terrain is not evidence of an edge.
        }
    }

    private void releaseSneak() {
        if (autoSneaking) setSneaking(false);
        autoSneaking = false;
    }

    private void releaseUse() {
        if (heldUse != null) setKey(fUseKey, false);
        heldUse = null;
    }

    // The local player reads MovementInput from KeyBinding each tick. Restore a real
    // key press on release, including a press that began while automation held it.
    private void setKey(Field key, boolean down) {
        try {
            Object binding = key.get(fSettings.get(minecraft));
            boolean physical = false;
            if (!down && mPhysicalKey != null) {
                try {
                    physical = Boolean.TRUE.equals(mPhysicalKey.invoke(null, binding));
                } catch (Throwable t) {
                    warnOnce("physical key", t);
                }
            }
            fPressed.setBoolean(binding, down || physical);
        } catch (Throwable t) {
            warnOnce("key state", t);
        }
    }

    @Override public boolean isSneaking() { return pressed(fSneakKey); }
    @Override public void setSneaking(boolean sneaking) { setKey(fSneakKey, sneaking); }
    @Override public void swing() { playerAction(mSwing, "swing"); }
    @Override public void jump() { playerAction(mJump, "jump"); }

    private void playerAction(Method action, String name) {
        try {
            if (action != null) action.invoke(player());
            else warnOnce(name, null);
        } catch (Throwable t) {
            warnOnce(name, t);
        }
    }

    private boolean usingItem() throws ReflectiveOperationException {
        return mUsingItem != null && Boolean.TRUE.equals(mUsingItem.invoke(player()));
    }

    private void applyHotbar(boolean active) throws ReflectiveOperationException {
        if (!active) {
            releaseUse();
            nextUseTick = 0;
            return;
        }
        if (heldUse != null) {
            if (heldUse.isEnabled() && usingItem() && useKeyDown()) return;
            releaseUse();
            return;
        }
        AutoGapModule gap = enabled("auto_gap", AutoGapModule.class);
        AutoHealModule heal = enabled("auto_heal", AutoHealModule.class);
        ThrowPotModule pot = enabled("throw_pot", ThrowPotModule.class);
        AutoEatModule eat = enabled("auto_eat", AutoEatModule.class);
        AutoItemModule itemUse = enabled("auto_item", AutoItemModule.class);
        ThrowDebuffModule debuff = enabled("throw_debuff", ThrowDebuffModule.class);
        AutoPearlModule pearl = enabled("auto_pearl", AutoPearlModule.class);
        AutoToolModule tool = enabled("auto_tool", AutoToolModule.class);
        AutoArmorModule armor = enabled("auto_armor", AutoArmorModule.class);
        ArmorSwitchModule swap = enabled("armor_switch", ArmorSwitchModule.class);
        RefillModule refill = enabled("refill", RefillModule.class);
        AutoWeaponModule weapon = enabled("auto_weapon", AutoWeaponModule.class);
        boolean consume = gap != null || heal != null || pot != null || eat != null
                || itemUse != null || debuff != null || pearl != null;
        boolean manage = armor != null || swap != null || refill != null;
        if ((!consume && !manage && weapon == null && tool == null) || tickCount() < nextUseTick || useKeyDown()) return;
        if (fInventory == null || fMainInventory == null || fCurrentItem == null || fStackSize == null
                || fItem == null || mItemId == null || mUsingItem == null) {
            warnOnce("hotbar bindings", null);
            return;
        }
        if (usingItem()) return;
        Object inventory = fInventory.get(player());
        if (inventory == null) return;
        int current = fCurrentItem.getInt(inventory);
        Object[] stacks = (Object[]) fMainInventory.get(inventory);
        if (current < 0 || current > 8 || stacks == null || stacks.length < 9) return;
        int apple = -1, potion = -1, splash = -1, food = -1;
        int pearlSlot = -1, pearls = 0, debuffSlot = -1;
        String debuffName = null;
        String[] names = itemUse == null ? null : new String[9];
        int[] kinds = weapon == null ? null : new int[9];
        double[] damage = weapon == null ? null : new double[9];
        // Prefer the held stack. Only AutoItem matches arbitrary display text.
        for (int i = 0; (consume || weapon != null) && i < 9; i++) {
            int slot = (current + i) % 9;
            Object stack = stacks[slot];
            if (stack == null || fStackSize.getInt(stack) <= 0) continue;
            Object item = fItem.get(stack);
            int id = (Integer) mItemId.invoke(null, item);
            if (names != null) names[slot] = itemName(stack, id);
            if (id == 322) {
                if (apple < 0) apple = slot;
            } else if (id == 368 && pearl != null) {
                if (pearlSlot < 0) pearlSlot = slot;
                pearls += fStackSize.getInt(stack);
            } else if (id == 373) {
                if (heal == null && pot == null && debuff == null) continue;
                int effect = singleEffect(item, stack);
                boolean throwable = fDamage != null && (fDamage.getInt(stack) & 0x4000) != 0;
                if (effect == 6) {
                    if (potion < 0) potion = slot;
                    if (splash < 0 && throwable) splash = slot;
                } else if (debuff != null && throwable && debuffSlot < 0 && debuffName(effect) != null) {
                    debuffSlot = slot;
                    debuffName = debuffName(effect);
                }
            } else if (eat != null && food < 0 && foodType != null && foodType.isInstance(item)) {
                food = slot;
            } else if (weapon != null) {
                classifyWeapon(id, slot, kinds, damage);
            }
        }

        // A successful decision consumes its module cooldown. Stop at the first winner.
        if (consume && (mRightClickMouse == null || fUseKey == null || fPressed == null)) {
            warnOnce("item use bindings", null);
        } else if (consume) {
            float health = readHealth(player(), -1f);
            if (!Float.isFinite(health) || health < 0) {
                warnOnce("player health", null);
                return;
            }
            if (health == 0) return;
            int apples = apple < 0 ? 0 : fStackSize.getInt(stacks[apple]);
            int potions = potion < 0 ? 0 : fStackSize.getInt(stacks[potion]);
            if (gap != null && gap.shouldEat(health, apples, this)) {
                useSlot(gap, apple);
                return;
            }
            if (heal != null && heal.shouldHeal(health, potions, apples, this)) {
                useSlot(heal, heal.setting("mode").asMode() == 0 ? potion : apple);
                return;
            }
            if (pot != null && splash >= 0 && pot.shouldThrow(health, fStackSize.getInt(stacks[splash]), this)) {
                useSlot(pot, splash);
                return;
            }
            if (eat != null && food >= 0 && eat.shouldEat(foodLevel(), fStackSize.getInt(stacks[food]),
                    current == food, this)) {
                useSlot(eat, food);
                return;
            }
            if (itemUse != null) {
                String keyword = itemUse.setting("item").asText();
                int slot = findMatchingHotbarSlot(names, keyword);
                if (slot >= 0 && !matchesItem(names[current], keyword)
                        && itemUse.shouldUse(names[current], health, true, this)) {
                    useSlot(itemUse, slot);
                    return;
                }
            }
            if (debuffSlot >= 0 && shouldDebuff(debuff, debuffName, health)) {
                useSlot(debuff, debuffSlot);
                return;
            }
            if (pearlSlot >= 0 && shouldPearl(pearl, pearls)) {
                useSlot(pearl, pearlSlot);
                return;
            }
        }
        if (tool != null && selectTool(tool, stacks, current)) return;
        if (manage && manageInventory(inventory, stacks, current, armor, swap, refill)) return;
        if (weapon != null) {
            int best = weapon.bestSlot(kinds, damage, current);
            if (weapon.shouldSwitch(best, current, this)) setSelectedSlot(best);
        }
    }

    // CB 2026.11.0's controller method is (windowId, slot, button, mode, player), and its
    // player container uses vanilla 1.8.9 slots: armor 5-8, inventory 9-35, hotbar 36-44.
    // Restrict shift-clicks to the player's own container so an open chest is never touched.
    private boolean manageInventory(Object inventory, Object[] stacks, int current,
                                    AutoArmorModule armor, ArmorSwitchModule swap, RefillModule refill) {
        if ((armor == null && swap == null) || inventory == null || stacks == null
                || fArmor == null || fStackSize == null || fItem == null || mItemId == null
                || fOpenContainer == null || fPlayerContainer == null || fWindowId == null
                || mWindowClick == null || fController == null) return false;
        try {
            Object self = player();
            Object container = fOpenContainer.get(self);
            if (self == null || container == null || container != fPlayerContainer.get(self)) return false;
            Object rawArmor = fArmor.get(inventory);
            if (!(rawArmor instanceof Object[])) return false;
            Object[] equipped = (Object[]) rawArmor;
            if (equipped.length < 4 || stacks.length < 36) return false;

            // One action per tick: find the best candidate for a slot before consulting
            // the module cooldown, otherwise the first weaker candidate could consume it.
            for (int armorSlot = 0; armorSlot < 4; armorSlot++) {
                Object worn = equipped[armorSlot];
                int wornId = itemId(worn);
                ArmorStats wornStats = armorStats(worn, wornId, armorSlot);
                Object best = null;
                int bestContainerSlot = -1;
                ArmorStats bestStats = null;
                for (int i = 0; i < 36; i++) {
                    Object candidate = stacks[i];
                    if (candidate == null || fStackSize.getInt(candidate) <= 0) continue;
                    int id = itemId(candidate);
                    ArmorStats stats = armorStats(candidate, id, armorSlot);
                    if (stats == null) continue;
                    if (bestStats == null || AutoArmorModule.score(stats.defense, stats.tier,
                            stats.durability, stats.maxDurability, false)
                            > AutoArmorModule.score(bestStats.defense, bestStats.tier,
                            bestStats.durability, bestStats.maxDurability, false)) {
                        best = candidate;
                        bestStats = stats;
                        bestContainerSlot = i < 9 ? 36 + i : 9 + (i - 9);
                    }
                }
                if (best == null || bestContainerSlot < 0) continue;
                boolean equip = false;
                if (armor != null) {
                    equip = armor.shouldEquip(bestStats.name, bestStats.tier, bestStats.defense,
                            bestStats.durability, bestStats.maxDurability, false,
                            wornStats == null ? 0 : wornStats.defense,
                            wornStats == null ? 0 : wornStats.durability,
                            wornStats == null ? 0 : wornStats.maxDurability, false, this);
                }
                if (!equip && swap != null) {
                    equip = swap.shouldSwitch(wornStats == null ? 0 : wornStats.percent,
                            bestStats.percent, true, this);
                }
                if (!equip) continue;
                int windowId = fWindowId.getInt(container);
                mWindowClick.invoke(fController.get(minecraft), windowId, bestContainerSlot, 0, 1, self);
                return true;
            }
        } catch (Throwable t) {
            warnOnce("inventory click", t);
        }
        return false;
    }

    private int itemId(Object stack) throws ReflectiveOperationException {
        if (stack == null) return -1;
        Object item = fItem.get(stack);
        return item == null ? -1 : ((Number) mItemId.invoke(null, item)).intValue();
    }

    /** Vanilla 1.8.9 armor item ids, ordered helmet/chest/legs/boots per material. */
    private ArmorStats armorStats(Object stack, int id, int armorSlot) {
        int material = (id - 298) / 4;
        int within = (id - 298) % 4;
        if (material < 0 || material > 4 || within < 0 || 3 - within != armorSlot) return null;
        int[][] defense = {{1, 3, 2, 1}, {2, 5, 4, 1}, {2, 6, 5, 2},
                {3, 8, 6, 3}, {2, 5, 3, 1}};
        // These are the runtime-confirmed ItemStack durability getters. mMaxDamage is
        // also used by the hotbar/tool path and has a build-specific fallback there.
        int max = invokeInt(stack, "IlIIllIIIIlIlIllIlIIlIlll");
        int damage = invokeInt(stack, "IlIlIlIIlIIllIIIlllIIlIII");
        int maxDurability = Math.max(1, max);
        int durability = max > 0 ? Math.max(0, max - damage) : 1;
        String name = invokeString(stack, "IlIlIllllIIIllIlIIlIllI");
        int tier = material;
        return new ArmorStats(name == null ? "" : name, tier, defense[material][within],
                durability, maxDurability, max <= 0 ? 100 : durability * 100 / maxDurability);
    }

    private static final class ArmorStats {
        final String name;
        final int tier, defense, durability, maxDurability, percent;

        ArmorStats(String name, int tier, int defense, int durability, int maxDurability, int percent) {
            this.name = name;
            this.tier = tier;
            this.defense = defense;
            this.durability = durability;
            this.maxDurability = maxDurability;
            this.percent = percent;
        }
    }

    private int singleEffect(Object item, Object stack) {
        if (mEffects == null || mEffectId == null) {
            warnOnce("potion effects", null);
            return -1;
        }
        try {
            List<?> effects = (List<?>) mEffects.invoke(item, stack);
            // Reject mixed effects, including custom potions.
            return effects != null && effects.size() == 1 ? (Integer) mEffectId.invoke(effects.get(0)) : -1;
        } catch (Throwable t) {
            warnOnce("potion effects", t);
            return -1;
        }
    }

    private static final Pattern FORMATTING = Pattern.compile("\u00a7[0-9a-fk-or]", Pattern.CASE_INSENSITIVE);
    private static final Pattern SEPARATORS = Pattern.compile("[\\s_-]+");

    static String normalizeItem(String name) {
        if (name == null) return "";
        String clean = FORMATTING.matcher(name).replaceAll("").trim().toLowerCase(Locale.ROOT);
        if (clean.startsWith("minecraft:")) clean = clean.substring(10);
        return SEPARATORS.matcher(clean).replaceAll("_");
    }

    private static boolean matchesItem(String name, String keyword) {
        String wanted = normalizeItem(keyword);
        return !wanted.isEmpty() && !"_".equals(wanted) && normalizeItem(name).contains(wanted);
    }

    static int findMatchingHotbarSlot(String[] names, String keyword) {
        if (names != null) {
            for (int i = 0; i < Math.min(9, names.length); i++) {
                if (matchesItem(names[i], keyword)) return i;
            }
        }
        return -1;
    }

    private String itemName(Object stack, int id) {
        String name = "";
        try {
            if (mDisplayName != null) name = normalizeItem((String) mDisplayName.invoke(stack));
            else warnOnce("stack display name", null);
        } catch (Throwable t) {
            warnOnce("stack display name", t);
        }
        // Keep common configured names usable with localized or renamed stacks.
        if (id == 322) return "golden_apple " + name;
        if (id == 368) return "ender_pearl " + name;
        return name;
    }

    static String debuffName(int effect) {
        switch (effect) {
            case 2: return "slowness";
            case 7: return "harming";
            case 18: return "weakness";
            case 19: return "poison";
            case 20: return "wither";
            default: return null;
        }
    }

    private double enemyDistance(Object target) throws ReflectiveOperationException {
        Object self = player();
        if (target == null || target == self) return 0;
        if (mSpectator == null || mTeammate == null || mVisible == null || mHealthGetter == null
                || fPosX == null || fPosY == null || fPosZ == null) {
            warnOnce("enemy bindings", null);
            return 0;
        }
        if (!mSpectator.getDeclaringClass().isInstance(target) || !(readHealth(target, -1f) > 0)
                || (Boolean) mSpectator.invoke(target) || (Boolean) mTeammate.invoke(self, target)
                || !(Boolean) mVisible.invoke(self, target)) return 0;
        return distanceBetween(self, target);
    }

    private boolean shouldDebuff(ThrowDebuffModule module, String name, float health) {
        try {
            Object target = currentTarget();
            double distance = enemyDistance(target);
            if (!(distance > 0)) return false;
            if (fActiveEffects == null) {
                warnOnce("throw_debuff effects", null);
                return false;
            }
            Object effects = fActiveEffects.get(target);
            if (!(effects instanceof Map)) return false;
            boolean affected = false;
            for (Object id : ((Map<?, ?>) effects).keySet()) {
                if (id instanceof Integer && debuffName((Integer) id) != null) {
                    affected = true;
                    break;
                }
            }
            return module.shouldThrow(name, distance, health, affected, this);
        } catch (Throwable t) {
            warnOnce("throw_debuff", t);
            return false;
        }
    }

    private boolean shouldPearl(AutoPearlModule module, int pearls) {
        try {
            if (fPlayers == null || fOnGround == null) {
                warnOnce("auto_pearl bindings", null);
                return false;
            }
            Object players = fPlayers.get(mcField(fWorld));
            if (!(players instanceof Iterable)) return false;
            double nearest = Double.POSITIVE_INFINITY;
            for (Object other : (Iterable<?>) players) {
                double distance = enemyDistance(other);
                if (distance > 0 && distance < nearest) nearest = distance;
            }
            return Double.isFinite(nearest) && module.shouldThrow(nearest, fOnGround.getBoolean(player()),
                    isSneaking(), pearls, this);
        } catch (Throwable t) {
            warnOnce("auto_pearl", t);
            return false;
        }
    }

    private boolean selectTool(AutoToolModule tool, Object[] stacks, int current) {
        try {
            if (tool.setting("only_while_mining").asBool() && !attackKeyDown()) return false;
            if (fHitKind == null || fBlockHit == null || mToolOptional == null || mSpeed == null
                    || mHarvest == null || mMaxDamage == null || mDamage == null) {
                warnOnce("auto_tool bindings", null);
                return false;
            }
            Object hit = mcField(fHitResult);
            if (hit == null || fHitKind.get(hit) != fBlockHit.get(null)) return false;
            Object pos = mHitPos.invoke(hit);
            if (pos == null) return false;
            Object block = mBlock.invoke(mStateAt.invoke(mcField(fWorld), pos));
            boolean optional = (Boolean) mToolOptional.invoke(mMaterial.invoke(block));
            // Use CB's actual mining speed as the tier, then let AutoTool break ties by durability.
            int[] tiers = new int[9], durability = new int[9];
            int fastest = 101;
            for (int i = 0; i < 9; i++) {
                Object stack = stacks[i];
                if (stack == null || fStackSize.getInt(stack) <= 0
                        || (!optional && !(Boolean) mHarvest.invoke(stack, block))) continue;
                float speed = (Float) mSpeed.invoke(stack, block);
                if (!(speed > 1) || !Float.isFinite(speed)) continue;
                int max = (Integer) mMaxDamage.invoke(stack);
                if (max <= 0) continue;
                durability[i] = unbreakable(stack) ? max : remaining(max, (Integer) mDamage.invoke(stack));
                if (durability[i] <= 0) continue;
                tiers[i] = Math.round(speed * 100);
                fastest = Math.max(fastest, tiers[i]);
            }
            int best = tool.bestSlot(tiers, durability, current, fastest);
            if (tool.shouldSwitch(best, current, this)) setSelectedSlot(best);
            return fastest > 101 || tiers[best] == 101; // Don't let AutoWeapon undo a mining selection.
        } catch (Throwable t) {
            warnOnce("auto_tool", t);
            return false;
        }
    }

    private boolean unbreakable(Object stack) throws ReflectiveOperationException {
        return mDamageable != null && !(Boolean) mDamageable.invoke(stack);
    }

    static int remaining(int max, int damage) {
        return Math.max(0, max - Math.max(0, damage));
    }

    private int foodLevel() {
        try {
            if (mFoodLevel != null) return (Integer) mFoodLevel.invoke(mFoodStats.invoke(player()));
            warnOnce("food level", null);
        } catch (Throwable t) {
            warnOnce("food level", t);
        }
        return -1;
    }

    private static void classifyWeapon(int id, int slot, int[] kinds, double[] damage) {
        // 1.8.9 base attack values, independent of display names and enchantments.
        switch (id) {
            case 268: case 283: kinds[slot] = 1; damage[slot] = 4; break; // wood/gold sword
            case 272: kinds[slot] = 1; damage[slot] = 5; break; // stone
            case 267: kinds[slot] = 1; damage[slot] = 6; break; // iron
            case 276: kinds[slot] = 1; damage[slot] = 7; break; // diamond
            case 271: case 286: kinds[slot] = 2; damage[slot] = 3; break; // wood/gold axe
            case 275: kinds[slot] = 2; damage[slot] = 4; break;
            case 258: kinds[slot] = 2; damage[slot] = 5; break;
            case 279: kinds[slot] = 2; damage[slot] = 6; break;
            default: break;
        }
    }

    private void useSlot(AacModule owner, int slot) throws ReflectiveOperationException {
        if (slot < 0 || slot > 8) return;
        if (selectedSlot() != slot) setSelectedSlot(slot);
        if (fCurrentItem.getInt(fInventory.get(player())) != slot) {
            warnOnce("hotbar selection", null);
            return;
        }
        rightClick();
        // CB cancels eating/drinking on the next tick if the use key is up.
        if (usingItem() && !useKeyDown()) {
            heldUse = owner;
            setKey(fUseKey, true);
        }
    }

    @Override
    public int selectedSlot() {
        try {
            if (fInventory != null && fCurrentItem != null && player() != null) {
                Object inventory = fInventory.get(player());
                if (inventory != null) return fCurrentItem.getInt(inventory);
            }
        } catch (Throwable t) {
            warnOnce("read selected slot", t);
        }
        return 0;
    }

    @Override
    public void setSelectedSlot(int slot) {
        if (slot < 0 || slot > 8 || !inWorld()) return;
        try {
            if (fInventory != null && fCurrentItem != null) fCurrentItem.setInt(fInventory.get(player()), slot);
        } catch (Throwable t) {
            warnOnce("write selected slot", t);
        }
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
            return p != null && mIsSprinting != null && Boolean.TRUE.equals(mIsSprinting.invoke(p));
        } catch (Throwable t) {
            warnOnce("sprint state", t);
            return false;
        }
    }

    @Override
    public void setSprinting(boolean sprinting) {
        Object p = player();
        if (p == null) return;
        try {
            if (mSetSprinting != null && mIsSprinting != null) {
                mSetSprinting.invoke(p, Boolean.valueOf(sprinting));
            } else warnOnce("sprint bindings", null);
        } catch (Throwable t) {
            warnOnce("sprint", t);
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
            if (mRightClickMouse != null) {
                // Match CB's four-tick rightClickDelayTimer, including other users of GameApi.
                nextUseTick = tickCount() + 4;
                mRightClickMouse.invoke(minecraft);
            }
        } catch (Throwable t) {
            warnOnce("right click", t);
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
            return distanceBetween(self, target);
        } catch (Throwable ignored) {
            return 0.0;
        }
    }

    private double distanceBetween(Object self, Object target) throws IllegalAccessException {
        double dx = fPosX.getDouble(target) - fPosX.getDouble(self);
        double dy = fPosY.getDouble(target) - fPosY.getDouble(self);
        double dz = fPosZ.getDouble(target) - fPosZ.getDouble(self);
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return Double.isFinite(d) ? d : 0;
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
