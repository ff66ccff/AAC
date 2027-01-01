package dev.aac.game;

import dev.aac.api.Environment;
import dev.aac.api.Namespace;
import dev.aac.core.AacLog;
import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;
import dev.aac.core.human.StrafeMath;
import dev.aac.core.modules.AntiBotModule;
import dev.aac.core.modules.AntiDebuffModule;
import dev.aac.core.modules.AntiFireballModule;
import dev.aac.core.modules.ArmorSwitchModule;
import dev.aac.core.modules.AutoArmorModule;
import dev.aac.core.modules.AutoItemModule;
import dev.aac.core.modules.AutoPearlModule;
import dev.aac.core.modules.AutoReconnectModule;
import dev.aac.core.modules.AutoRespawnModule;
import dev.aac.core.modules.AutoBlockModule;
import dev.aac.core.modules.AutoToolModule;
import dev.aac.core.modules.AutoTotemModule;
import dev.aac.core.modules.BlinkModule;
import dev.aac.core.modules.BlockOverlayModule;
import dev.aac.core.modules.CapeModule;
import dev.aac.core.modules.ChatFilterModule;
import dev.aac.core.modules.BlockInModule;
import dev.aac.core.modules.ChamsModule;
import dev.aac.core.modules.ChestStealerModule;
import dev.aac.core.modules.ClearWaterModule;
import dev.aac.core.modules.FakeLagModule;
import dev.aac.core.modules.FastBreakModule;
import dev.aac.core.modules.FastPlaceModule;
import dev.aac.core.modules.FreeCamModule;
import dev.aac.core.modules.FreeLookModule;
import dev.aac.core.modules.ReachModule;
import dev.aac.core.modules.RearviewModule;
import dev.aac.core.modules.hud.CapeModel;
import dev.aac.core.modules.InventoryCleanerModule;
import dev.aac.core.modules.InventoryManagerModule;
import dev.aac.core.modules.MacrosModule;
import dev.aac.core.modules.NoSlowModule;
import dev.aac.core.modules.ProjectilesModule;
import dev.aac.core.modules.ScoreboardModule;
import dev.aac.core.modules.inventory.InventorySortModel;
import dev.aac.core.modules.MLGModule;
import dev.aac.core.modules.NoClickDelayModule;
import dev.aac.core.modules.RefillModule;
import dev.aac.core.modules.SafeWalkModule;
import dev.aac.core.modules.ScaffoldModule;
import dev.aac.core.modules.HitColorModule;
import dev.aac.core.modules.SilentAuraModule;
import dev.aac.core.modules.render.SilentAuraModel;
import dev.aac.core.modules.StrafeModule;
import dev.aac.core.modules.ThrowDebuffModule;
import dev.aac.core.modules.WTapModule;
import dev.aac.core.modules.inventory.InventoryCleanerModel;
import dev.aac.core.modules.render.ChamsModel;
import dev.aac.core.state.AacModule;
import dev.aac.mapping.Mappings;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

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
    private static final String VEC3I = "net/minecraft/util/Vec3i";
    private static final String MUTABLE_POS = "net/minecraft/util/BlockPos$MutableBlockPos";
    private static final String LIVING = "net/minecraft/entity/EntityLivingBase";
    private static final String GAME_SETTINGS = "net/minecraft/client/settings/GameSettings";
    private static final String KEY_BINDING = "net/minecraft/client/settings/KeyBinding";
    private static final String PLAYER = "net/minecraft/entity/player/EntityPlayer";
    private static final String INVENTORY = "net/minecraft/entity/player/InventoryPlayer";
    private static final String STACK = "net/minecraft/item/ItemStack";
    private static final String ITEM = "net/minecraft/item/Item";
    private static final String HIT = "net/minecraft/util/MovingObjectPosition";
    private static final String ARMOR = "net/minecraft/item/ItemArmor";
    private static final String CONTAINER = "net/minecraft/inventory/Container";
    private static final String SLOT = "net/minecraft/inventory/Slot";
    private static final String GUI = "net/minecraft/client/gui/inventory/";
    private static final String SCREEN = "net/minecraft/client/gui/GuiScreen";
    private static final String BUTTON = "net/minecraft/client/gui/GuiButton";
    private static final String DISCONNECTED = "net/minecraft/client/gui/GuiDisconnected";
    private static final String WORLD = "net/minecraft/world/World";
    private static final String POS = "net/minecraft/util/BlockPos";

    private static volatile Namespace namespace = Namespace.OBF;

    private Object minecraft;
    private Class<?> mcClass;
    private ClassLoader loader;
    private NameResolver names;
    private static final String CHAT_PROPERTY = keyFromCodes(
            97, 97, 99, 46, 99, 104, 97, 116);
    private boolean chatWrapped;
    private final ThreadLocal<Boolean> expandingChat = new ThreadLocal<>();
    // clear_water fog fields on EntityRenderer.
    private boolean clearWaterBound;
    private Field fFogRed, fFogGreen, fFogBlue;
    private boolean fogApplied;
    private Object fogRenderer;
    private float savedFogRed, savedFogGreen, savedFogBlue;
    private boolean waterMaterialBound;
    private Object waterMaterialObject;
    private Method mIsInsideOfMaterial;

    // Camera features (freecam/freelook/rearview/clear_water) and render view entity.
    private static final int CAMERA_NONE = 0;
    private static final int CAMERA_FREECAM = 1;
    private static final int CAMERA_REARVIEW = 2;
    private static final int CAMERA_FREELOOK = 3;
    private static final int CAMERA_CLEARWATER = 4;
    private boolean cameraBound;
    private Field fRenderViewEntity;
    private Method mSetRenderViewEntity, mGetRenderViewEntity;
    private Method mMarkBlockRange;
    private Field fThirdPersonView, fFovSetting;
    private boolean cameraEntityBound, cameraEntityFailed, cameraWarned;
    private Constructor<?> ctCameraEntity;
    private Object cameraEntity, cameraEntityWorld;
    private Field fCamPosX, fCamPosY, fCamPosZ, fCamPrevPosX, fCamPrevPosY, fCamPrevPosZ;
    private Field fCamYaw, fCamPitch, fCamPrevYaw, fCamPrevPitch;
    private Field fCamRotYawHead, fCamPrevRotYawHead, fCamWorldObj;
    private Method mIsInvisible, mSetInvisible, mEntityGetEyeHeight, mEntityCanSee, mSameTeam;
    private int cameraMode = CAMERA_NONE;
    private boolean cameraViewInstalled;
    private boolean framePlayerHidden;
    private boolean savedFrameInvisible;
    private boolean frameFovOverridden;
    private float savedFovValue = Float.NaN;
    private boolean freeCamWasActive, freeLookWasActive, rearviewWasActive;
    private double freeCamLastX, freeCamLastY, freeCamLastZ;
    private double freeCamPrevX, freeCamPrevY, freeCamPrevZ;
    private float freeLookBaselineYaw, freeLookBaselinePitch;
    private float freeLookCumYaw, freeLookCumPitch;
    private float freeLookViewYaw, freeLookViewPitch;
    private double viewCamX, viewCamY, viewCamZ;
    private float viewCamYaw, viewCamPitch;
    private int cameraChunkX = Integer.MIN_VALUE, cameraChunkZ = Integer.MIN_VALUE;
    private boolean keyboardBound, keyboardFailed;
    private Method kIsKeyDown;
    private Field fKeyCode;
    private boolean potionBound, potionFailed;
    private Field fActivePotionsMap;
    private Constructor<?> ctPotionEffect;
    private int waterBreathingId = 13;

    // Cape texture override on NetworkPlayerInfo.locationCape.
    private Object capeInfo;
    private Field capeInfoField;
    private Object capeOriginalLocation, capeActiveLocation;
    private String capeActiveUrl;
    private final CapeTint capeTint = new CapeTint();
    private final Map<String, Object> capeTextures = new LinkedHashMap<>();
    private final Map<String, CapeDownload> capeDownloads = new LinkedHashMap<>();
    private final Set<String> capeFailedUrls = new HashSet<>();

    private static String keyFromCodes(int... codes) {
        char[] chars = new char[codes.length];
        for (int i = 0; i < codes.length; i++) chars[i] = (char) codes[i];
        return new String(chars);
    }

    private Field fPlayer, fWorld, fCurrentScreen, fInGameHasFocus, fGameSettings, fFpsCounter;
    private Field fMouseSensitivity;
    private Field fIsHittingBlock;
    private boolean hitBlockBound;
    private Field fLeftClickCounter, fRightClickDelayTimer, fObjectMouseOver;
    private Method mClickMouse, mRightClickMouse, mAttackEntity;
    // Reach getMouseOver override helpers.
    private boolean rayBound;
    private Field fRayWidth, fRayHeight, fRayTypeOfHit, fRayBlockPos, fRaySideHit, fPointedEntity;
    private Method mNoSlowUsingItem, mNoSlowRiding;
    private boolean noSlowItemsBound;
    private Field fMoveInputForward, fMoveInputStrafe;
    private final NoSlowPacketTool noSlowPackets = new NoSlowPacketTool();
    private boolean noSlowPacketsBound;
    private long lastNcpTick = -1L;
    private boolean injectingNoSlow;
    private long fastPlaceUseSinceNanos;
    private long fastPlaceActiveSinceNanos;
    private boolean fastPlaceWasEnabled;
    private long fastBreakActiveSinceTick = Long.MIN_VALUE;
    private boolean fastBreakWasEnabled;
    private boolean antiAfkMoveHeld;
    private long antiAfkMoveReleaseTick = -1L;
    private boolean mlgPickupPending;
    private Field fCurBlockDamage;
    private int autoBlockSwappedFrom = -1;
    private int autoBlockSwappedSlot = -1;
    private long autoBlockSwapUntilTick = Long.MIN_VALUE;
    private final SilentRotationPacket silentRotation = new SilentRotationPacket();
    private final PacketBurstQueue silentAuraBurst = new PacketBurstQueue();
    private final PacketBurstQueue autoBlockBurst = new PacketBurstQueue();
    private final AttackIntervalGate silentAttackGate = new AttackIntervalGate();
    private final AutoBlockPulseState autoBlockPulses = new AutoBlockPulseState();
    private boolean silentRotationBound;
    private Constructor<?> ctVec3, ctEntityHit;
    private Method mCanBeCollidedWith;

    // Crosshair target (objectMouseOver -> MovingObjectPosition.entityHit).
    private Field fEntityHit;
    // World.playerEntities list, bound on first search for an aim assist fallback target.
    private Field fPlayerEntities;
    private boolean playerEntitiesBound;
    private Field fLoadedEntities, fLoadedTileEntities;

    // Key bindings, bound on first use (gameSettings may be created after the bridge installs).
    private boolean keysBound;
    private Field fKeyPressed;
    private Object kbAttack, kbUse, kbForward, kbJump, kbBack, kbSneak, kbLeft, kbRight;

    // Player members, bound when the player object is first seen.
    private Class<?> playerClass;
    private Field fPosX, fPosY, fPosZ, fYaw, fPitch, fHurtTime, fHealth, fOnGround, fFallDistance;
    private Field fMotionX, fMotionY, fMotionZ;
    private Field fPrevPosX, fPrevPosY, fPrevPosZ, fPrevRotationYaw, fPrevRotationPitch;
    private Field fServerSprintState;
    private final WtapSilentPacket wtapSilent = new WtapSilentPacket();
    private boolean wtapSilentBound;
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
    private final BlockRecords blocks = new BlockRecords();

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
            installChatExpansion();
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

    /**
     * Wraps the existing local-command chat decision so typed chat lines can be expanded by
     * MacrosModule before the original send runs. The guard prevents re-expansion when the
     * expanded lines are sent back through the same chat method.
     */
    @SuppressWarnings("unchecked")
    private void installChatExpansion() {
        if (chatWrapped) return;
        chatWrapped = true;
        try {
            Object existing = System.getProperties().get(CHAT_PROPERTY);
            if (!(existing instanceof Function)) return;
            final Function<Object, Object> prior = (Function<Object, Object>) existing;
            Function<Object, Boolean> wrapper = new Function<Object, Boolean>() {
                @Override
                public Boolean apply(Object message) {
                    if (Boolean.TRUE.equals(expandingChat.get())) {
                        return Boolean.valueOf(Boolean.TRUE.equals(prior.apply(message)));
                    }
                    try {
                        if (message instanceof String) {
                            MacrosModule macros = enabled(RootState.get().modules().get("macros"),
                                    MacrosModule.class);
                            if (macros != null) {
                                String text = (String) message;
                                List<String> expanded = macros.expand(text);
                                if (!(expanded.size() == 1 && text.equals(expanded.get(0)))
                                        && canSendChat()) {
                                    expandingChat.set(Boolean.TRUE);
                                    try {
                                        for (String line : expanded) {
                                            if (line != null && !line.isEmpty()) sendRawChat(line);
                                        }
                                    } finally {
                                        expandingChat.remove();
                                    }
                                    return Boolean.TRUE;
                                }
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                    try {
                        return Boolean.valueOf(Boolean.TRUE.equals(prior.apply(message)));
                    } catch (Throwable ignored) {
                        return Boolean.FALSE;
                    }
                }
            };
            System.getProperties().put(CHAT_PROPERTY, wrapper);
        } catch (Throwable ignored) {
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
        if (text == null) return;
        if (Boolean.TRUE.equals(expandingChat.get())) {
            sendRawChat(text);
            return;
        }
        MacrosModule macros = enabled(RootState.get().modules().get("macros"), MacrosModule.class);
        List<String> lines = macros == null ? Collections.singletonList(text) : macros.expand(text);
        expandingChat.set(Boolean.TRUE);
        try {
            for (String line : lines) {
                if (line != null && !line.isEmpty()) sendRawChat(line);
            }
        } finally {
            expandingChat.remove();
        }
    }

    /** Sends a macro/key-bound chat line without running it through macro expansion. */
    void sendChatDirect(String text) {
        if (text == null) return;
        boolean already = Boolean.TRUE.equals(expandingChat.get());
        if (!already) expandingChat.set(Boolean.TRUE);
        try {
            sendRawChat(text);
        } finally {
            if (!already) expandingChat.remove();
        }
    }

    private boolean canSendChat() {
        Object p = player();
        if (p == null) return false;
        ensurePlayer(p);
        ensureExtras();
        return mSendChatMessage != null;
    }

    private void sendRawChat(String text) {
        Object p = player();
        if (p == null || text == null) return;
        ensurePlayer(p);
        ensureExtras();
        try {
            FreeCamModule freeCam = enabled(RootState.get().modules().get("freecam"), FreeCamModule.class);
            if (freeCam != null && freeCam.isActive() && !freeCam.allowChatting()) return;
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
        fInGameHasFocus = mcField("inGameHasFocus");
        fGameSettings = mcField("gameSettings");
        fMouseSensitivity = mappedField("net/minecraft/client/settings/GameSettings", "mouseSensitivity");
        fFpsCounter = mcField("fpsCounter");
        fLeftClickCounter = mcField("leftClickCounter");
        fRightClickDelayTimer = mcField("rightClickDelayTimer");
        fObjectMouseOver = mcField("objectMouseOver");
        mClickMouse = mcMethod("clickMouse", "()V");
        mAttackEntity = mappedMethod("net/minecraft/client/multiplayer/PlayerControllerMP", "attackEntity", "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/entity/Entity;)V");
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
            Object direct = crosshairEntity();
            if (!aimAssistAllows(player, direct, true)) direct = null;
            double[] best = anglesTo(direct, player, px, py, pz, 0.0);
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
            if (!aimAssistAllows(self, e, false)) continue;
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
        clientThread = Thread.currentThread();
        OverlayRenderer inputOverlay = overlay;
        if (inputOverlay != null) inputOverlay.pollOverlayInput();
        finishChams();
        endCameraFrame();
        updateCameraFeatures(false);
        updateCape();
        blocks.nextTick();
        synchronized (renderedEntities) {
            renderedEntities.clear();
        }
        applyFullbright();
        restoreClearWaterIfDisabled();
        if (OverlayRenderer.menuOpen) {
            suppressPlayerInput();
            return;
        }
        RootState.get().tick();
        applyWtapSilent();
        applyScreenActions();
        applyTriggerBot();
        applySilentAura();
        applyCrosshairCombat();
        flushPackets();
        applyVelocity();
        applyWorldTweaks();
        applySafeWalk();
        applyBridgeAssist();
        applyAntiAfk();
        applyNoJumpDelay();
        applyJumpReset();
        applyBacktrack();
        applyPitchLock();
        applyNoSlow();
        applyStrafe();
        boolean usedBucket = applyMLG();
        applyNoFall();
        applyAntiVoid();
        if (!usedBucket) {
            applyAutoWeapon();
            applyAutoTool(false);
            applyAutoBlock();
            applyConsumables();
        }
        applyInventoryActions();
        applyBlockActions();
        applyChatSpammer();
    }

    private Object trackedScreen;
    private long screenOpened;
    private boolean screenClicked, reconnectPending;

    private void applyScreenActions() {
        AutoRespawnModule respawn = enabled(RootState.get().modules().get("auto_respawn"), AutoRespawnModule.class);
        AutoReconnectModule reconnect = enabled(RootState.get().modules().get("auto_reconnect"), AutoReconnectModule.class);
        boolean playing = inWorld();
        if (playing && reconnectPending && reconnect != null) {
            reconnect.onReconnected();
            reconnectPending = false;
            String command = reconnect.onJoinCommand();
            if (command != null && !command.trim().isEmpty()) sendChat(command.trim());
        }
        boolean watching = playing ? respawn != null : reconnect != null;
        Object screen = watching && available(fCurrentScreen != null, "Minecraft.currentScreen") ? currentScreen() : null;
        if (trackedScreen != screen) {
            trackedScreen = screen;
            screenOpened = tickCount();
            screenClicked = false;
        }
        if (screen == null || screenClicked) return;
        try {
            if (playing) {
                if (!screenMatches(screen, "net/minecraft/client/gui/GuiGameOver", "DeathScreen")) return;
            } else {
                // Disconnect GUIs outlive the world. A missing world binding is not a disconnect.
                if (!inGame() || fWorld == null || fWorld.get(minecraft) != null
                        || !screenMatches(screen, DISCONNECTED, "DisconnectedScreen")) return;
                reconnectPending = true;
            }
            Object button = actionButton(screen, playing);
            if (button == null) return;
            Method click = mappedMethod(SCREEN, "actionPerformed", "(Lnet/minecraft/client/gui/GuiButton;)V");
            if (!available(click != null, "GuiScreen.actionPerformed")) return;
            boolean approved = playing ? respawn.shouldRespawn(true, screenOpened, this)
                    : reconnect.shouldReconnect(true, kicked(screen), System.nanoTime());
            if (approved && currentScreen() == screen && inWorld() == playing) {
                screenClicked = true;
                click.invoke(screen, button);
            }
        } catch (Throwable failure) {
            warnInventoryOnce("screen action", failure);
        }
    }

    private boolean screenMatches(Object screen, String owner, String alternate) {
        String name = screen.getClass().getSimpleName();
        return alternate.equals(name) || owner.endsWith("/" + name) || screen.getClass() == runtimeClass(owner);
    }

    private boolean kicked(Object screen) throws ReflectiveOperationException {
        Object reason = getFieldValue(screen, names.fieldName(DISCONNECTED, "reason"));
        Object message = getFieldValue(screen, names.fieldName(DISCONNECTED, "message"));
        Method plain = mappedMethod("net/minecraft/util/IChatComponent", "getUnformattedText", "()Ljava/lang/String;");
        if (message != null && plain != null && plain.getDeclaringClass().isInstance(message)) {
            message = plain.invoke(message);
        }
        String text = (reason + " " + (message instanceof String ? message : "")).toLowerCase(Locale.ROOT);
        return text.contains("kicked") || text.contains("被踢") || text.contains("踢出");
    }

    // Match a visible, enabled action by label. Neither a fixed index nor ID alone is safe
    // (hardcore death screens, return-to-menu and third-party disconnect buttons).
    private Object actionButton(Object screen, boolean death) throws ReflectiveOperationException {
        Field buttons = mappedField(SCREEN, "buttonList");
        Field visible = mappedField(BUTTON, "visible"), enabled = mappedField(BUTTON, "enabled");
        Field label = mappedField(BUTTON, "displayString");
        if (!available(buttons != null && visible != null && enabled != null && label != null,
                "screen buttons/visibility/label")) return null;
        Object list = buttons.get(screen);
        if (!(list instanceof Iterable)) return null;
        Object match = null;
        for (Object button : (Iterable<?>) list) {
            if (button == null || !visible.getBoolean(button) || !enabled.getBoolean(button)) continue;
            String text = String.valueOf(label.get(button)).trim();
            boolean matches = death ? "Respawn".equalsIgnoreCase(text) || "重生".equals(text)
                    : "Reconnect".equalsIgnoreCase(text) || "重新连接".equals(text) || "重连".equals(text);
            if (!matches) continue;
            if (match != null) return null;
            match = button;
        }
        return match;
    }

    private boolean gameplayActive() {
        if (!inWorld() || !available(fCurrentScreen != null, "Minecraft.currentScreen")) return false;
        try {
            return fCurrentScreen.get(minecraft) == null;
        } catch (IllegalAccessException failure) {
            warnInventoryOnce("current screen", failure);
            return false;
        }
    }

    private void suppressPlayerInput() {
        try {
            Object p = player();
            if (p == null) return;
            ensurePlayer(p);
            ensureExtras();
            if (mSetSprinting != null) mSetSprinting.invoke(p, Boolean.FALSE);
            Object mi = getFieldValue(p, names.fieldName("net/minecraft/client/entity/EntityPlayerSP", "movementInput"));
            if (mi == null) mi = getFieldValue(p, names.fieldName("net/minecraft/util/MovementInputFromOptions", "movementInput"));
            if (mi != null) {
                setIfPresent(mi, names.fieldName("net/minecraft/util/MovementInput", "moveForward"), 0.0f);
                setIfPresent(mi, names.fieldName("net/minecraft/util/MovementInput", "moveStrafe"), 0.0f);
                setIfPresent(mi, names.fieldName("net/minecraft/util/MovementInput", "jump"), Boolean.FALSE);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void setIfPresent(Object target, String fieldName, Object value) {
        if (target == null || fieldName == null) return;
        Field f = findField(target.getClass(), fieldName);
        if (f == null) return;
        try {
            if (value instanceof Float && f.getType() == float.class) f.setFloat(target, ((Float) value).floatValue());
            else if (value instanceof Boolean && f.getType() == boolean.class) f.setBoolean(target, ((Boolean) value).booleanValue());
        } catch (Throwable ignored) {
        }
    }

    private void applySilentAura() {
        SilentAuraModule aura = enabled(RootState.get().modules().get("silent_aura"), SilentAuraModule.class);
        if (aura == null) {
            silentAttackGate.reset();
            return;
        }
        if (mAttackEntity == null || !gameplayActive()) return;
        try {
            ensureExtras();
            Object self = player();
            Object w = world();
            Object controller = mcField("playerController");
            if (self == null || w == null || controller == null) return;
            boolean playersOnly = aura.setting("players_only").asBool();
            Object raw;
            if (playersOnly) {
                if (!playerEntitiesBound) {
                    playerEntitiesBound = true;
                    String runtime = names.fieldName("net/minecraft/world/World", "playerEntities");
                    if (runtime != null) fPlayerEntities = findField(w.getClass(), runtime);
                }
                if (fPlayerEntities == null) return;
                raw = fPlayerEntities.get(w);
            } else {
                if (fLoadedEntities == null) {
                    String field = names.fieldName(WORLD, "loadedEntityList");
                    fLoadedEntities = field == null ? null : findField(w.getClass(), field);
                }
                if (fLoadedEntities == null) return;
                raw = fLoadedEntities.get(w);
            }
            if (!(raw instanceof Iterable)) return;
            Class<?> living = runtimeClass("net/minecraft/entity/EntityLivingBase");
            Class<?> playerCls = runtimeClass("net/minecraft/entity/player/EntityPlayer");
            Method getName = null;
            Method getHealth = null;
            Field heightField = null;
            double ex = eyeX(), ey = eyeY(), ez = eyeZ();
            java.util.List<SilentAuraModel.Target> picks = new ArrayList<SilentAuraModel.Target>();
            java.util.List<Object> entities = new ArrayList<Object>();
            for (Object e : (Iterable<?>) raw) {
                if (e == null || e == self) continue;
                if (living != null && !living.isInstance(e)) continue;
                boolean isPlayer = playerCls != null && playerCls.isInstance(e);
                if (playersOnly && !isPlayer) continue;
                if (!aura.aimsInvisible() && entityInvisible(e)) continue;
                if (!aura.hitsThroughWalls() && !canEntitySee(self, e)) continue;
                Class<?> ec = e.getClass();
                if (getName == null) getName = findMethod(ec, names.methodName(ENTITY, "getName", "()Ljava/lang/String;"), new Class<?>[0]);
                if (getHealth == null) getHealth = findMethod(ec, names.methodName(LIVING, "getHealth", "()F"), new Class<?>[0]);
                if (heightField == null) heightField = findField(ec, names.fieldName(ENTITY, "height"));
                double x = getDouble(findField(ec, names.fieldName(ENTITY, "posX")), e);
                double y = getDouble(findField(ec, names.fieldName(ENTITY, "posY")), e);
                double z = getDouble(findField(ec, names.fieldName(ENTITY, "posZ")), e);
                double height = getDouble(heightField, e);
                if (height <= 0.0) height = 1.8;
                double health = 20.0;
                if (getHealth != null) {
                    try {
                        Object v = getHealth.invoke(e);
                        if (v instanceof Number) health = ((Number) v).doubleValue();
                    } catch (Throwable ignored) { }
                }
                if (health <= 0.0 || !aura.isTargetEligible(isPlayer, health, this)) continue;
                String name = null;
                if (getName != null) {
                    try {
                        Object v = getName.invoke(e);
                        if (v instanceof String) name = (String) v;
                    } catch (Throwable ignored) { }
                }
                picks.add(new SilentAuraModel.Target(name, x, y + height * 0.5, z, health, isPlayer));
                entities.add(e);
            }
            if (picks.isEmpty()) return;
            SilentAuraModel.Target[] arr = picks.toArray(new SilentAuraModel.Target[0]);
            double range = aura.setting("range").asNumber();
            double fov = aura.setting("fov").asNumber();
            SilentAuraModel.Target best = SilentAuraModel.pick(arr, ex, ey, ez, yaw(), pitch(), range, fov);
            if (best == null) return;
            int index = 0;
            for (int i = 0; i < arr.length; i++) if (arr[i] == best) { index = i; break; }
            Object target = entities.get(index);
            double dx = best.x - ex, dy = best.y - ey, dz = best.z - ez;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (!aura.shouldAttack(best.name, best.x, best.y, best.z, best.health, best.player,
                    ex, ey, ez, yaw(), pitch(), this)) return;
            long attackTick = tickCount();
            if (!silentAttackGate.ready(attackTick)) return;
            silentAttackGate.accept(attackTick, aura.attackDelayTicks());
            Object look = null;
            if (aura.rotationSilent()) {
                float[] rot = aura.aimRotation(best.x, best.y, best.z, ex, ey, ez, yaw(), pitch(), this);
                bindSilentRotation();
                boolean onGround = fOnGround != null && fOnGround.getBoolean(self);
                look = silentRotation.look(rot[0], rot[1], onGround);
            }
            final Object controllerRef = controller;
            final Object selfRef = self;
            final Object targetRef = target;
            silentAuraBurst.clear();
            silentAuraBurst.enqueuePacket(look);
            silentAuraBurst.enqueueAction(new PacketBurstQueue.Action() {
                @Override public void run() throws Exception {
                    mAttackEntity.invoke(controllerRef, selfRef, targetRef);
                }
            });
            silentAuraBurst.tick(new PacketBurstQueue.PacketSender() {
                @Override public void send(Object packet) { sendSilentRotationPacket(packet); }
            });
            applySilentAutoBlock(target, distance);
        } catch (Throwable failure) {
            warnInventoryOnce("silent_aura", failure);
        }
    }

    private void applyCrosshairCombat() {
        AntiFireballModule fireball = enabled(RootState.get().modules().get("anti_fireball"), AntiFireballModule.class);
        SilentAuraModule aura = enabled(RootState.get().modules().get("silent_aura"), SilentAuraModule.class);
        if ((fireball == null && aura == null) || lastLeftClickTick == tickCount() || !gameplayActive()) return;
        try {
            if (!available(fEntityHit != null && fObjectMouseOver != null && mClickMouse != null,
                    "combat crosshair/click")) return;
            Object target = crosshairEntity(), self = player();
            if (target == null || target == self) return;
            ensurePlayer(self);
            InventoryActions inv = inventoryActions();
            if (!available(fPosX != null && fPosY != null && fPosZ != null && inv.height != null
                    && inv.alive != null, "combat positions/height/alive") || !(Boolean) inv.alive.invoke(target)) return;
            double x = fPosX.getDouble(target), y = fPosY.getDouble(target) + inv.height.getFloat(target) * 0.5;
            double z = fPosZ.getDouble(target);
            double ex = eyeX(), ey = eyeY(), ez = eyeZ();
            boolean attack;
            if (fireball != null && available(inv.fireballType != null, "EntityFireball")
                    && inv.fireballType.isInstance(target)) {
                if (!available(fMotionX != null && fMotionY != null && fMotionZ != null, "fireball motion")) return;
                double vx = fMotionX.getDouble(target), vy = fMotionY.getDouble(target), vz = fMotionZ.getDouble(target);
                double dx = ex - x, dy = ey - y, dz = ez - z;
                if (!(dx * vx + dy * vy + dz * vz > 0)) return;
                double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
                attack = fireball.shouldAttack(Math.sqrt(dx * dx + dy * dy + dz * dz), speed, this);
            } else {
                if (aura == null || mAttackEntity != null || !available(inv.playerType != null && fYaw != null && fPitch != null,
                        "silent_aura player type/rotation")) return;
                boolean isPlayer = inv.playerType.isInstance(target);
                double health = targetHealth();
                if (!(health > 0) || (isPlayer && !(inv.enemyDistance(target) > 0))) return;
                if (!aura.aimsInvisible() && entityInvisible(target)) return;
                if (!aura.hitsThroughWalls() && !canEntitySee(self, target)) return;
                attack = aura.shouldAttack(targetName(), x, y, z, health, isPlayer, ex, ey, ez, yaw(), pitch(), this);
            }
            // clickMouse acts on the live crosshair. Never substitute a nearby entity or rotate the view.
            if (attack && crosshairEntity() == target) leftClick();
        } catch (Throwable failure) {
            warnInventoryOnce("crosshair combat", failure);
        }
    }

    // Notifications can arrive on any thread, including during a replay. Only the
    // synchronous decision on the client thread touches game state and Blink's deque.
    private final PacketObservations packets = new PacketObservations();
    private static final int MAX_DELAYED_PACKETS = 512;
    private final ArrayDeque<DelayedPacket> delayed = new ArrayDeque<>(MAX_DELAYED_PACKETS);
    private final LongSupplier nanoClock;
    private volatile Thread clientThread;
    private PacketAccess network;
    private Object packetWorld, packetManager;
    private BlinkModule packetBlink;
    private boolean flushing, packetWarning;
    private int blinkPending;
    private long blinkDue;
    private long lagDecisions;
    private long lastLagMillis;

    public VanillaBridge() {
        this(System::nanoTime);
    }

    VanillaBridge(LongSupplier nanoClock) {
        this.nanoClock = nanoClock;
    }

    @Override
    public void onMoveInput(Object movementInput) {
        try {
            NoSlowModule ns = enabled(RootState.get().modules().get("no_slow"), NoSlowModule.class);
            if (ns == null || !inWorld() || movementInput == null) return;
            Object p = player();
            if (p == null) return;
            bindNoSlowMoveInput(movementInput);
            if (!usingItemSafe() || mNoSlowRiding != null && Boolean.TRUE.equals(mNoSlowRiding.invoke(p))) return;
            double factor = ns.slowdownFactor(true, heldItemCategory(), this);
            if (factor < 0.0) return;
            double pre = factor / 0.2;
            scaleMoveInput(movementInput, fMoveInputForward, (float) pre);
            scaleMoveInput(movementInput, fMoveInputStrafe, (float) pre);
        } catch (Throwable ignored) {
        }
    }

    private void bindNoSlowMoveInput(Object movementInput) {
        if (!noSlowItemsBound) {
            noSlowItemsBound = true;
            mNoSlowUsingItem = mappedMethod(PLAYER, "isUsingItem", "()Z");
            mNoSlowRiding = mappedMethod(ENTITY, "isRiding", "()Z");
        }
        if (fMoveInputForward == null) {
            String f = names.fieldName("net/minecraft/util/MovementInput", "moveForward");
            fMoveInputForward = f == null ? null : findField(movementInput.getClass(), f);
        }
        if (fMoveInputStrafe == null) {
            String f = names.fieldName("net/minecraft/util/MovementInput", "moveStrafe");
            fMoveInputStrafe = f == null ? null : findField(movementInput.getClass(), f);
        }
    }

    private static void scaleMoveInput(Object input, Field field, float factor) {
        if (field == null || input == null) return;
        try {
            float value = field.getFloat(input);
            if (value != 0.0f) field.setFloat(input, value * factor);
        } catch (Throwable ignored) {
        }
    }

    private boolean usingItemSafe() {
        if (!noSlowItemsBound) {
            noSlowItemsBound = true;
            mNoSlowUsingItem = mappedMethod(PLAYER, "isUsingItem", "()Z");
            mNoSlowRiding = mappedMethod(ENTITY, "isRiding", "()Z");
        }
        Object p = player();
        if (p == null || mNoSlowUsingItem == null) return false;
        try {
            return Boolean.TRUE.equals(mNoSlowUsingItem.invoke(p));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void bindNoSlowPackets() {
        if (noSlowPacketsBound) return;
        noSlowPacketsBound = true;
        noSlowPackets.bind(runtimeClass("net/minecraft/network/play/client/C07PacketPlayerDigging"),
                runtimeClass("net/minecraft/network/play/client/C08PacketPlayerBlockPlacement"),
                runtimeClass("net/minecraft/item/ItemStack"));
    }

    private Object heldStack() {
        Object[] inv = mainInventory();
        int slot = selectedSlot();
        return inv != null && slot >= 0 && slot < inv.length ? inv[slot] : null;
    }

    private void sendNoSlowPacket(Object packet) {
        if (packet == null || network == null) return;
        boolean previousFlush = flushing;
        boolean previousInject = injectingNoSlow;
        try {
            if (!checkPacketConnection() || !network.available()) return;
            flushing = true;
            injectingNoSlow = true;
            network.send.invoke(packetManager, packet);
        } catch (Throwable ignored) {
        } finally {
            flushing = previousFlush;
            injectingNoSlow = previousInject;
        }
    }

    private Object[] noSlowBlockTarget() {
        if (fRayBlockPos == null) bindRay();
        if (fObjectMouseOver == null || fRayBlockPos == null) return null;
        try {
            Object cur = fObjectMouseOver.get(minecraft);
            if (cur == null) return null;
            Object pos = fRayBlockPos.get(cur);
            if (pos == null) return null;
            int dir = 0;
            if (fRaySideHit != null) {
                Object side = fRaySideHit.get(cur);
                if (side instanceof Enum) dir = ((Enum<?>) side).ordinal();
            }
            return new Object[] {pos, Integer.valueOf(dir)};
        } catch (Throwable ignored) {
            return null;
        }
    }

    private boolean handleNoSlowIntercept(Object packet) {
        NoSlowModule ns = enabled(RootState.get().modules().get("no_slow"), NoSlowModule.class);
        if (ns == null || !ns.isInteractMode() || !inWorld()) return false;
        bindNoSlowPackets();
        if (!noSlowPackets.isUseItemPlacement(packet) || !usingItemSafe()) return false;
        if (!ns.shouldInterceptInteract(heldItemCategory(), this)) return false;
        Object[] target = noSlowBlockTarget();
        if (target == null) return false;
        Object place = noSlowPackets.place(target[0], ((Number) target[1]).intValue(), heldStack());
        if (place == null) return false;
        sendNoSlowPacket(place);
        return true;
    }

    @Override
    public void onPacketSend(Object packet) {
        if (packet == null) return;
        wtapSilent.rewriteStartToStop(packet);
        packets.record(packet.getClass().getName(), true);
    }

    /** Silent W-Tap: rewrite the single client START_SPRINTING action to STOP_SPRINTING. */
    private void applyWtapSilent() {
        WTapModule wtap = enabled(RootState.get().modules().get("w_tap"), WTapModule.class);
        if (wtap == null || !inWorld()) {
            wtapSilent.reset();
            return;
        }
        if (!wtapSilentBound) {
            wtapSilentBound = true;
            wtapSilent.bind(runtimeClass("net/minecraft/network/play/client/C0BPacketEntityAction"));
        }
        Object p = player();
        if (p != null) ensurePlayer(p);
        if (wtap.consumeSilentReset()) {
            if (!isSprinting() || !wtapSilent.arm(p, fServerSprintState)) wtapSilent.reset();
        }
        wtapSilent.tickResume(p, fServerSprintState);
    }

    @Override
    public void onPacketReceive(Object packet) {
        // handleChat can run twice for one chat packet. Count entries, not unique packets.
        if (packet != null) packets.record(packet.getClass().getName(), false);
    }

    @Override
    public boolean filterReceivedChat(Object packet) {
        if (packet == null || names == null) return false;
        try {
            ChatFilterModule filter = enabled(RootState.get().modules().get("chat_filter"), ChatFilterModule.class);
            // The incoming packet hook cannot reliably distinguish a local echo from another
            // player's message. When filter_own is disabled, leave the packet untouched.
            if (filter == null || !filter.filterOwn()) return false;
            Object component = chatComponent(packet);
            String text = chatText(component);
            if (text == null || !filter.matches(text)) return false;
            // CENSOR needs a component mutation API, which is not safe across mappings. HIDE
            // is represented by ChatFilterModule.apply returning the empty string.
            return filter.apply(text).isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private Object chatComponent(Object packet) {
        String owner = "net/minecraft/network/play/server/S02PacketChat";
        Method getter = findMethod(packet.getClass(), names.methodName(owner, "getChatComponent",
                "()Lnet/minecraft/util/IChatComponent;"), new Class<?>[0]);
        if (getter == null) getter = findMethod(packet.getClass(), "getChatComponent", new Class<?>[0]);
        if (getter != null) {
            try {
                return getter.invoke(packet);
            } catch (Throwable ignored) {
                return null;
            }
        }
        Field field = findField(packet.getClass(), names.fieldName(owner, "chatComponent"));
        if (field == null) field = findField(packet.getClass(), "chatComponent");
        try {
            return field == null ? null : field.get(packet);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private String chatText(Object component) {
        if (component == null) return null;
        String owner = "net/minecraft/util/IChatComponent";
        Method plain = findMethod(component.getClass(), names.methodName(owner, "getUnformattedText",
                "()Ljava/lang/String;"), new Class<?>[0]);
        if (plain == null) plain = findMethod(component.getClass(), "getUnformattedText", new Class<?>[0]);
        String text = invokeString(plain, component);
        if (text != null) return text;
        Method formatted = findMethod(component.getClass(), names.methodName(owner, "getFormattedText",
                "()Ljava/lang/String;"), new Class<?>[0]);
        if (formatted == null) formatted = findMethod(component.getClass(), "getFormattedText", new Class<?>[0]);
        return invokeString(formatted, component);
    }

    private static String invokeString(Method method, Object target) {
        if (method == null) return null;
        try {
            Object value = method.invoke(target);
            return value instanceof String ? (String) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static final class PacketObservations {
        private final Map<String, Long> counts = new LinkedHashMap<>();

        synchronized void record(String type, boolean outbound) {
            String direction = outbound ? "send:" : "receive:";
            String key = direction + type;
            if (counts.size() >= 256 && !counts.containsKey(key)) key = direction + "other";
            counts.put(key, counts.getOrDefault(key, 0L) + 1);
        }

        synchronized String describe() {
            return " packetEntries=" + counts;
        }
    }

    static final class PacketAccess {
        private static final String HANDLER = "net/minecraft/client/network/NetHandlerPlayClient";
        private static final String MANAGER = "net/minecraft/network/NetworkManager";
        final Class<?> packetType;
        final Method handler, manager, open, send;

        PacketAccess(NameResolver names, Class<?> client, Class<?> packetType) {
            this.packetType = packetType;
            handler = findMethod(client, names.methodName(MC, "getNetHandler", "()L" + HANDLER + ";"), new Class<?>[0]);
            manager = findMethod(handler == null ? null : handler.getReturnType(),
                    names.methodName(HANDLER, "getNetworkManager", "()L" + MANAGER + ";"), new Class<?>[0]);
            Class<?> type = manager == null ? null : manager.getReturnType();
            open = findMethod(type, names.methodName(MANAGER, "isChannelOpen", "()Z"), new Class<?>[0]);
            send = packetType == null ? null : findMethod(type,
                    names.methodName(MANAGER, "sendPacket", "(Lnet/minecraft/network/Packet;)V"),
                    new Class<?>[]{packetType});
        }

        boolean available() {
            return send != null && send.getReturnType() == void.class && open != null && open.getReturnType() == boolean.class;
        }

        Object current(Object client) throws ReflectiveOperationException {
            Object connection = handler.invoke(client);
            Object target = connection == null ? null : manager.invoke(connection);
            return target != null && Boolean.TRUE.equals(open.invoke(target)) ? target : null;
        }
    }

    private static final class DelayedPacket {
        final Object packet;
        final long queuedAt;
        long lagNanos;
        boolean waitingForBlink;

        DelayedPacket(Object packet, long queuedAt, long lagMillis, boolean waitingForBlink) {
            this.packet = packet;
            this.queuedAt = queuedAt;
            this.lagNanos = lagMillis * 1_000_000L;
            this.waitingForBlink = waitingForBlink;
        }
    }

    @Override
    public boolean cancelPacketSend(Object packet) {
        if (packet == null || Thread.currentThread() != clientThread || flushing) return false;
        if (!injectingNoSlow && handleNoSlowIntercept(packet)) return true;
        BlinkModule blink = enabled(RootState.get().modules().get("blink"), BlinkModule.class);
        FakeLagModule lag = enabled(RootState.get().modules().get("fake_lag"), FakeLagModule.class);
        if (blink == null && lag == null) return false;
        try {
            if (!checkPacketConnection() || !network.packetType.isInstance(packet)
                    || delayed.size() >= MAX_DELAYED_PACKETS) return false;
            long millis = 0;
            if (lag != null) {
                boolean combat = playerHurtTime() > 0 || (hasTarget()
                        && (attackKeyDown() || lastLeftClickTick == tickCount()));
                if (lag.shouldLag(combat, this)) millis = lag.lagMillis();
            }
            if (blink == null && millis == 0) return false;
            long now = nanoClock.getAsLong();
            DelayedPacket entry = new DelayedPacket(packet, now, millis, blink != null);
            if (blink != null) {
                blink.onPacket(now);
                packetBlink = blink;
                blinkPending++;
            }
            delayed.addLast(entry);
            if (millis > 0) {
                lagDecisions++;
                lastLagMillis = millis;
            }
            return true;
        } catch (Throwable failure) {
            warnPacketOnce(failure);
            return false;
        }
    }

    private boolean checkPacketConnection() throws ReflectiveOperationException {
        Object current = player() == null ? null : world();
        if (network == null && current != null) {
            network = new PacketAccess(names, mcClass, runtimeClass("net/minecraft/network/Packet"));
            if (!network.available()) warnPacketOnce(new NoSuchMethodException("1.8.9 NetworkManager bindings"));
        }
        Object manager = current == null || !network.available() ? null : network.current(minecraft);
        if (packetWorld != current || packetManager != manager) {
            clearPackets();
            packetWorld = current;
            packetManager = manager;
        }
        return manager != null;
    }

    private void clearPackets() {
        delayed.clear();
        if (packetBlink != null && blinkPending > 0) packetBlink.onWorldLeave(this);
        packetBlink = null;
        blinkPending = 0;
        packetWorld = packetManager = null;
    }

    private void flushPackets() {
        if (flushing) return;
        if (delayed.isEmpty()) {
            packetWorld = packetManager = null;
            return;
        }
        try {
            if (!checkPacketConnection() || delayed.isEmpty()) return;
            long now = nanoClock.getAsLong();
            releasePacketHolds(now);
            while (!delayed.isEmpty()) {
                DelayedPacket head = delayed.peekFirst();
                if (head.waitingForBlink || now - head.queuedAt < head.lagNanos) break;
                delayed.removeFirst();
                flushing = true;
                try {
                    network.send.invoke(packetManager, head.packet);
                } catch (Throwable failure) {
                    // The original body may already have written the packet. Never retry it.
                    warnPacketOnce(failure);
                } finally {
                    flushing = false;
                }
                // A listener or the send itself can close or replace the connection.
                if (!delayed.isEmpty() && !checkPacketConnection()) break;
            }
        } catch (Throwable failure) {
            clearPackets();
            warnPacketOnce(failure);
        }
    }

    private void releasePacketHolds(long now) {
        BlinkModule blink = enabled(RootState.get().modules().get("blink"), BlinkModule.class);
        int pending = 0;
        if (blinkPending > 0 && blink != null && blink == packetBlink) {
            blinkDue += blink.due(now).size();
            pending = blink.pending();
        }
        boolean lagging = enabled(RootState.get().modules().get("fake_lag"), FakeLagModule.class) != null;
        // Blink removes a FIFO prefix. The remaining count also handles equal
        // timestamps and a disable/enable cycle that cleared the model between ticks.
        for (DelayedPacket entry : delayed) {
            if (!lagging) entry.lagNanos = 0;
            if (blinkPending > pending && entry.waitingForBlink) {
                entry.waitingForBlink = false;
                blinkPending--;
            }
            if (lagging && blinkPending == pending) break;
        }
        if (blinkPending == 0) packetBlink = null;
    }

    private void warnPacketOnce(Throwable failure) {
        if (!packetWarning) {
            packetWarning = true;
            AacLog.warn("Packet delay/replay failed: " + (failure.getCause() == null ? failure : failure.getCause()));
        }
    }

    private Object safeWalkPlayer;

    private void applySafeWalk() {
        SafeWalkModule walk = enabled(RootState.get().modules().get("safe_walk"), SafeWalkModule.class);
        if (walk == null && safeWalkPlayer == null) return;
        if (!inWorld()) {
            safeWalkPlayer = null;
            return;
        }
        Object self = player();
        if (safeWalkPlayer != self) safeWalkPlayer = null;
        try {
            ensurePlayer(self);
            ensureExtras();
            ensureKeys();
            if (!available(mSetSneaking != null && mIsSneaking != null && kbSneak != null && fKeyPressed != null,
                    "safe_walk sneak state/key")) return;
            boolean sneak = walk != null && gameplayActive()
                    && available(fOnGround != null && fPosX != null && fPosY != null && fPosZ != null
                    && fYaw != null, "safe_walk position/ground")
                    && (!walk.blocksOnly() || inventoryActions().holdingBlock())
                    && walk.shouldSneak(fOnGround.getBoolean(self), playerX(), playerY(), playerZ(), yaw(),
                    inventoryActions()::solidAt, this);
            // Only release our own request. Manual sneak and the following BridgeAssist take priority.
            if (keyDown(kbSneak)) {
                safeWalkPlayer = null;
            } else if (sneak) {
                if (!isSneaking()) safeWalkPlayer = self;
                setSneaking(true);
            } else if (safeWalkPlayer != null) {
                setSneaking(false);
                safeWalkPlayer = null;
            }
        } catch (Throwable failure) {
            warnInventoryOnce("safe_walk", failure);
        }
    }

    private void applyBlockActions() {
        ScaffoldModule scaffold = enabled(RootState.get().modules().get("scaffold"), ScaffoldModule.class);
        BlockInModule surround = enabled(RootState.get().modules().get("block_in"), BlockInModule.class);
        FastPlaceModule place = enabled(RootState.get().modules().get("fast_place"), FastPlaceModule.class);
        FastBreakModule mine = enabled(RootState.get().modules().get("fastbreak"), FastBreakModule.class);
        if ((scaffold == null && surround == null && place == null && mine == null) || !gameplayActive()) return;
        try {
            InventoryActions inv = inventoryActions();
            ensureKeys();
            tickBlockModuleTimers(place, mine);
            if (place != null || mine != null) inv.updateBlockDelays(place, mine);
            if ((scaffold != null || surround != null) && lastRightClickTick != tickCount() && !hasTarget()
                    && !attackKeyDown() && !useKeyDown()
                    && (place == null || (place.canPlace(this) && fastPlaceAllows(place)))) {
                inv.placeBlock(scaffold, surround);
            }
        } catch (Throwable failure) {
            warnInventoryOnce("block actions", failure);
        }
    }

    // Only rate-limit actual block hits. Missing optional bindings must not suppress other clicks.
    private boolean blockClick(boolean placing) {
        try {
            if (!gameplayActive()) return false;
            InventoryActions inv = inventoryActions();
            return inv.blockHit() != null && (!placing || inv.holdingBlock());
        } catch (Throwable failure) {
            warnInventoryOnce("block click", failure);
            return false;
        }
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
            String category = heldItemCategory();
            boolean using = usingItemSafe() || useKeyDown();
            if (ns.shouldKeepSprinting(using, forwardKeyDown(), category, this) && !isSprinting()) {
                setSprinting(true);
            }
            if (ns.isNcpMode()) {
                boolean moving = forwardKeyDown() || backKeyDown() || isSprinting();
                if (ns.shouldSendNcp(usingItemSafe(), moving, category, this)
                        && lastNcpTick != tickCount()) {
                    lastNcpTick = tickCount();
                    bindNoSlowPackets();
                    Object release = noSlowPackets.releaseUse();
                    if (release != null) sendNoSlowPacket(release);
                    Object refresh = noSlowPackets.emptyUse();
                    if (refresh != null) sendNoSlowPacket(refresh);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void tickBlockModuleTimers(FastPlaceModule place, FastBreakModule mine) {
        long now = nanoClock.getAsLong();
        if (place != null) {
            if (!fastPlaceWasEnabled) {
                fastPlaceWasEnabled = true;
                fastPlaceActiveSinceNanos = now;
                fastPlaceUseSinceNanos = 0L;
            }
            if (useKeyDown()) {
                if (fastPlaceUseSinceNanos == 0L) fastPlaceUseSinceNanos = now;
            } else {
                fastPlaceUseSinceNanos = 0L;
            }
        } else {
            fastPlaceWasEnabled = false;
            fastPlaceActiveSinceNanos = 0L;
            fastPlaceUseSinceNanos = 0L;
        }
        if (mine != null) {
            if (!fastBreakWasEnabled) {
                fastBreakWasEnabled = true;
                fastBreakActiveSinceTick = tickCount();
            }
        } else {
            fastBreakWasEnabled = false;
            fastBreakActiveSinceTick = Long.MIN_VALUE;
        }
    }

    private boolean fastPlaceAllows(FastPlaceModule place) {
        if (place == null || !inWorld()) return false;
        boolean block = holdingBlock();
        String apply = place.applyTo();
        if ("BLOCKS".equalsIgnoreCase(apply) && !block) return false;
        if ("PROJECTILES".equalsIgnoreCase(apply) && block) return false;
        if (place.blocksOnly() && !block) return false;
        String held = heldRawItemName();
        if (!matchesFilter(place.itemFilter(), held)) return false;
        if (place.pitchCheck() && pitch() < 0.0f) return false;
        if (place.onlyWhileHolding() && !useKeyDown()) return false;
        long now = nanoClock.getAsLong();
        if (place.minHoldTime() > 0.0) {
            if (!useKeyDown() || fastPlaceUseSinceNanos == 0L) return false;
            if (now - fastPlaceUseSinceNanos < (long) (place.minHoldTime() * 1_000_000.0)) return false;
        }
        if (place.startDelayValue() > 0.0) {
            if (fastPlaceActiveSinceNanos == 0L) return false;
            if (now - fastPlaceActiveSinceNanos < (long) (place.startDelayValue() * 1_000_000.0)) return false;
        }
        return true;
    }

    private boolean fastBreakAllows(FastBreakModule mine) {
        if (mine == null || !inWorld()) return false;
        if (mine.onlyWhileMining() && !attackKeyDown()) return false;
        String held = heldRawItemName();
        if (mine.onlyWhileHolding()) {
            if (held == null || !matchesFilter(mine.toolFilter(), held)) return false;
        } else if (!mine.toolFilter().trim().isEmpty() && !matchesFilter(mine.toolFilter(), held)) {
            return false;
        }
        if (!mine.blockFilter().trim().isEmpty()) {
            String blockId = inventoryActions().targetBlockId();
            if (!matchesFilter(mine.blockFilter(), blockId)) return false;
        }
        if (mine.startDelayTicks() > 0) {
            if (fastBreakActiveSinceTick == Long.MIN_VALUE
                    || tickCount() - fastBreakActiveSinceTick < mine.startDelayTicks()) return false;
        }
        return true;
    }

    private int findSwordSlot() {
        try {
            Object[] inv = mainInventory();
            if (inv == null) return -1;
            for (int i = 0; i < 9 && i < inv.length; i++) {
                if (inv[i] == null) continue;
                String name = stackName(inv[i]);
                if (name != null && name.toLowerCase(Locale.ROOT).endsWith("sword")) return i;
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    private void applyAutoBlockDecision(AutoBlockModule ab, Object target, double distance,
                                        boolean holdingSword) {
        if (ab == null || target == null) return;
        Class<?> playerType = runtimeClass(PLAYER);
        if (ab.isPlayersOnly() && (playerType == null || !playerType.isInstance(target))) return;
        boolean canBlock = holdingSword;
        int swordSlot = -1;
        if (!canBlock && ab.isSwapMode()) {
            swordSlot = findSwordSlot();
            if (swordSlot >= 0) canBlock = true;
        }
        if (!ab.shouldBlock(canBlock, distance, useKeyDown(), this)) return;
        final int swapSlot = swordSlot >= 0 && selectedSlot() != swordSlot ? swordSlot : -1;
        if (swapSlot >= 0) {
            int previous = selectedSlot();
            autoBlockSwappedFrom = previous;
            autoBlockSwappedSlot = swapSlot;
            autoBlockSwapUntilTick = tickCount() + 10;
        }
        final boolean interact = ab.isInteractMode() || ab.isDualMode();
        autoBlockBurst.clear();
        if (swapSlot >= 0) {
            autoBlockBurst.enqueueAction(new PacketBurstQueue.Action() {
                @Override public void run() { setSelectedSlot(swapSlot); }
            });
        }
        autoBlockBurst.enqueueAction(new PacketBurstQueue.Action() {
            @Override public void run() { rightClick(); }
        });
        if (interact) {
            autoBlockBurst.enqueueAction(new PacketBurstQueue.Action() {
                @Override public void run() { swing(); }
            });
        }
        try {
            autoBlockBurst.tick(null);
        } catch (Throwable ignored) {
        }
        autoBlockPulses.arm(tickCount(), interact);
    }

    private void tickAutoBlockState(AutoBlockModule ab) {
        if (ab == null || !(ab.isInteractMode() || ab.isDualMode())) {
            autoBlockPulses.reset();
        } else if (autoBlockPulses.due(tickCount())) {
            autoBlockPulses.consume(tickCount());
            try {
                autoBlockBurst.clear();
                autoBlockBurst.enqueueAction(new PacketBurstQueue.Action() {
                    @Override public void run() { swing(); }
                });
                autoBlockBurst.tick(null);
            } catch (Throwable ignored) {
            }
        }
        if (autoBlockSwappedSlot < 0) return;
        if (ab != null && tickCount() <= autoBlockSwapUntilTick) return;
        try {
            if (selectedSlot() == autoBlockSwappedSlot && autoBlockSwappedFrom >= 0) {
                setSelectedSlot(autoBlockSwappedFrom);
            }
        } catch (Throwable ignored) {
        }
        autoBlockSwappedSlot = -1;
        autoBlockSwappedFrom = -1;
        autoBlockSwapUntilTick = Long.MIN_VALUE;
    }

    private void applyBreakDamage(Object control, double targetProgress) {
        try {
            if (fCurBlockDamage == null) {
                fCurBlockDamage = mappedField(
                        "net/minecraft/client/multiplayer/PlayerControllerMP", "curBlockDamageMP");
            }
            if (fCurBlockDamage == null || control == null) return;
            float current = fCurBlockDamage.getFloat(control);
            if (current > 0.0f && current < targetProgress) {
                fCurBlockDamage.setFloat(control, (float) targetProgress);
            }
        } catch (Throwable ignored) {
        }
    }

    private void applySilentAutoBlock(Object target, double distance) {
        try {
            AutoBlockModule ab = enabled(RootState.get().modules().get("auto_block"), AutoBlockModule.class);
            if (ab == null || target == null) return;
            boolean holdingSword = false;
            Object[] inv = mainInventory();
            if (inv != null) {
                int slot = selectedSlot();
                if (slot >= 0 && slot < inv.length && inv[slot] != null) {
                    String held = stackName(inv[slot]);
                    holdingSword = held != null && held.endsWith("Sword");
                }
            }
            applyAutoBlockDecision(ab, target, distance, holdingSword);
        } catch (Throwable ignored) {
        }
    }

    private void bindSilentRotation() {
        if (silentRotationBound) return;
        silentRotationBound = true;
        silentRotation.bind(runtimeClass("net/minecraft/network/play/client/C03PacketPlayer"),
                runtimeClass("net/minecraft/network/play/client/C03PacketPlayer$C05PacketPlayerLook"));
    }

    private void sendSilentRotationPacket(Object packet) {
        if (packet == null || network == null) return;
        boolean previousFlush = flushing;
        boolean previousInject = injectingNoSlow;
        try {
            if (!checkPacketConnection() || !network.available()) return;
            flushing = true;
            injectingNoSlow = true;
            network.send.invoke(packetManager, packet);
        } catch (Throwable ignored) {
        } finally {
            flushing = previousFlush;
            injectingNoSlow = previousInject;
        }
    }

    private String heldItemCategory() {
        try {
            Object[] inv = mainInventory();
            int slot = selectedSlot();
            if (inv == null || slot < 0 || slot >= inv.length || inv[slot] == null) return "OTHER";
            String name = stackName(inv[slot]);
            if (name == null) return "OTHER";
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.contains("potion") || lower.contains("apple") || lower.contains("bread")
                    || lower.contains("beef") || lower.contains("porkchop") || lower.contains("chicken")
                    || lower.contains("fish") || lower.contains("carrot") || lower.contains("potato")) {
                return "CONSUME";
            }
            if (lower.contains("sword") || lower.contains("shield") || lower.contains("block")) {
                return "BLOCKING";
            }
            if (lower.contains("bow")) return "BOW";
        } catch (Throwable ignored) {
        }
        return "OTHER";
    }

    // Opening the overlay releases focus without installing a Minecraft screen.
    private boolean gameplayFocused() throws IllegalAccessException {
        return gameplayActive() && (fInGameHasFocus == null || fInGameHasFocus.getBoolean(minecraft));
    }

    private void applyStrafe() {
        StrafeModule strafe = enabled(RootState.get().modules().get("strafe"), StrafeModule.class);
        if (strafe == null) return;
        try {
            if (!gameplayFocused()) return;
            Object self = player();
            ensurePlayer(self);
            ensureKeys();
            if (!available(fOnGround != null && fYaw != null && fMotionX != null && fMotionZ != null
                    && fMotionX.getType() == double.class && fMotionZ.getType() == double.class
                    && fKeyPressed != null && kbForward != null && kbBack != null && kbLeft != null
                    && kbRight != null && kbSneak != null, "strafe motion/keys")
                    || fOnGround.getBoolean(self) || fKeyPressed.getBoolean(kbSneak)) return;
            int forward = Boolean.compare(fKeyPressed.getBoolean(kbForward), fKeyPressed.getBoolean(kbBack));
            int side = Boolean.compare(fKeyPressed.getBoolean(kbLeft), fKeyPressed.getBoolean(kbRight));
            if (forward == 0 && side == 0) return;
            double[] input = strafe.adjustMotion(forward, side);
            if (input[0] == forward && input[1] == side) return;
            InventoryActions inv = inventoryActions();
            if (!available(inv.airSpeed != null, "strafe jumpMovementFactor") || !inv.canMoveInAir(self)) return;
            float speed = inv.airSpeed.getFloat(self), yaw = fYaw.getFloat(self);
            if (!(speed > 0) || !Float.isFinite(speed) || !Float.isFinite(yaw)) return;
            // runTick precedes vanilla input sampling. Add only the adjustment to its normalized
            // air acceleration, leaving existing momentum, gravity and friction to vanilla.
            double[] motion = StrafeMath.accelerate(fMotionX.getDouble(self), fMotionZ.getDouble(self),
                    input[0] - forward, input[1] - side, yaw, 1.0, speed / Math.hypot(forward, side));
            if (!Double.isFinite(motion[0]) || !Double.isFinite(motion[1])) return;
            fMotionX.setDouble(self, motion[0]);
            fMotionZ.setDouble(self, motion[1]);
        } catch (Throwable failure) {
            warnInventoryOnce("strafe", failure);
        }
    }

    // Sample the fall before NoFall can reset it. Give an emergency use priority over other hotbar actions.
    private boolean applyMLG() {
        MLGModule mlg = enabled(RootState.get().modules().get("mlg"), MLGModule.class);
        if (mlg == null || lastRightClickTick == tickCount()) return false;
        try {
            if (!gameplayFocused()) return false;
            Object self = player();
            ensurePlayer(self);
            if (mlgPickupPending) {
                if (fOnGround != null && fOnGround.getBoolean(self)) {
                    mlgPickupPending = false;
                    rightClick();
                }
                return false;
            }
            if (!available(fOnGround != null && fFallDistance != null && fMotionY != null,
                    "mlg fall state") || fOnGround.getBoolean(self)) return false;
            double fall = fFallDistance.getDouble(self), vy = fMotionY.getDouble(self);
            if (!Double.isFinite(fall) || fall < mlg.setting("min_fall").asNumber()
                    || !Double.isFinite(vy) || vy >= 0) return false;
            ensureKeys();
            if (!available(kbUse != null && kbAttack != null && fKeyPressed != null, "mlg mouse keys")
                    || fKeyPressed.getBoolean(kbUse) || fKeyPressed.getBoolean(kbAttack)) return false;
            return inventoryActions().useWaterBucket(mlg, self, fall);
        } catch (Throwable failure) {
            warnInventoryOnce("mlg", failure);
            return false;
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
            if (aw.isOnlyWhileTargeting() && crosshairEntity() == null) return;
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
        return countKind(kind, null);
    }

    private int countKind(int kind, String filter) {
        Object[] inv = mainInventory();
        if (inv == null) return 0;
        int n = 0;
        for (int i = 0; i < 9 && i < inv.length; i++) {
            if (inv[i] == null) continue;
            String name = stackName(inv[i]);
            if (itemKind(name) == kind && matchesFilter(filter, name)) n++;
        }
        return n;
    }

    private int findKind(int kind) {
        return findKind(kind, null);
    }

    private int findKind(int kind, String filter) {
        Object[] inv = mainInventory();
        if (inv == null) return -1;
        for (int i = 0; i < 9 && i < inv.length; i++) {
            if (inv[i] == null) continue;
            String name = stackName(inv[i]);
            if (itemKind(name) == kind && matchesFilter(filter, name)) return i;
        }
        return -1;
    }

    private boolean holdingKind(int kind, String filter) {
        Object[] inv = mainInventory();
        int slot = selectedSlot();
        if (inv == null || slot < 0 || slot >= inv.length || inv[slot] == null) return false;
        String name = stackName(inv[slot]);
        return itemKind(name) == kind && matchesFilter(filter, name);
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
            if (!(abm instanceof dev.aac.core.modules.AutoBlockModule) || !abm.isEnabled()) {
                tickAutoBlockState(null);
                return;
            }
            dev.aac.core.modules.AutoBlockModule ab = (dev.aac.core.modules.AutoBlockModule) abm;
            tickAutoBlockState(ab);
            Object target = crosshairEntity();
            if (ab.isPlayersOnly() && target != null) {
                Class<?> playerType = runtimeClass(PLAYER);
                if (playerType == null || !playerType.isInstance(target)) target = null;
            }
            double dist = target == null ? 0.0 : targetDistance(target);
            String held = null;
            Object[] inv = mainInventory();
            if (inv != null) {
                int slot = selectedSlot();
                if (slot >= 0 && slot < inv.length && inv[slot] != null) held = stackName(inv[slot]);
            }
            boolean holdingSword = held != null && held.endsWith("Sword");
            applyAutoBlockDecision(ab, target, dist, holdingSword);
        } catch (Throwable ignored) {
        }
    }

    private void applyConsumables() {
        try {
            // mainInventory/foodLevel bind lazily after the player and inventory exist.
            dev.aac.core.state.AacModule agm = RootState.get().modules().get("auto_gap");
            if (agm instanceof dev.aac.core.modules.AutoGapModule && agm.isEnabled()) {
                dev.aac.core.modules.AutoGapModule m = (dev.aac.core.modules.AutoGapModule) agm;
                String filter = m.gappleFilter();
                int gapples = countKind(1, filter);
                if (m.shouldEat(playerHealth(), gapples, this)) {
                    int slot = findKind(1, filter);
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
                    if (slot < 0 && m.allowFallback()) slot = findKind(potionMode ? 1 : 0);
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
                String filter = m.foodFilter();
                int foods = countKind(3, filter);
                boolean holdingFood = holdingKind(3, filter);
                if (m.shouldEat(foodLevel(), foods, holdingFood, this)) {
                    int slot = findKind(3, filter);
                    if (slot >= 0) {
                        setSelectedSlot(slot);
                        rightClick();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private InventoryActions inventoryActions;
    private long lastLeftClickTick = Long.MIN_VALUE;
    private long lastRightClickTick = Long.MIN_VALUE;
    private final Set<String> inventoryWarnings = new HashSet<>();

    private void warnInventoryOnce(String reason, Throwable failure) {
        if (inventoryWarnings.add(reason)) {
            AacLog.warn("Inventory action skipped: " + reason + (failure == null ? "" : " (" + failure + ")"));
        }
    }

    private boolean available(boolean bound, String reason) {
        if (!bound) warnInventoryOnce(reason, null);
        return bound;
    }

    private static <T extends AacModule> T enabled(AacModule module, Class<T> type) {
        return type.isInstance(module) && module.isEnabled() ? type.cast(module) : null;
    }

    private InventoryActions inventoryActions() {
        if (inventoryActions == null) inventoryActions = new InventoryActions();
        return inventoryActions;
    }

    static int offhandIndex(boolean chest, int slotCount) {
        return !chest && slotCount == 46 ? 45 : -1;
    }

    @Override
    public boolean hasOffhand() {
        try {
            Object self = player();
            if (self == null || names == null) return false;
            InventoryActions inventory = inventoryActions();
            if (inventory.inventoryContainer == null || inventory.slots == null) return false;
            Object container = inventory.inventoryContainer.get(self);
            if (container == null || container.getClass() != inventory.playerContainer) return false;
            Object list = inventory.slots.get(container);
            return list instanceof List && offhandIndex(false, ((List<?>) list).size()) >= 0;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    private int autoToolPrevSlot = -1;
    private long autoToolSwitchedTick = Long.MIN_VALUE;

    private void applyAutoTool(boolean clicking) {
        if (!inWorld()) return;
        AutoToolModule tool = enabled(RootState.get().modules().get("auto_tool"), AutoToolModule.class);
        if (tool == null) {
            autoToolPrevSlot = -1;
            return;
        }
        try {
            if (!available(fCurrentScreen != null, "Minecraft.currentScreen") || fCurrentScreen.get(minecraft) != null) return;
            if (!clicking && tool.swapBack() && autoToolPrevSlot >= 0
                    && (!attackKeyDown() || tickCount() - autoToolSwitchedTick > 2)) {
                setSelectedSlot(autoToolPrevSlot);
                autoToolPrevSlot = -1;
                return;
            }
            if (!clicking && tool.setting("only_while_mining").asBool()) {
                ensureKeys();
                if (!available(kbAttack != null && fKeyPressed != null, "attack key") || !attackKeyDown()) return;
            }
            inventoryActions().selectTool(tool);
        } catch (Throwable failure) {
            warnInventoryOnce("auto_tool", failure);
        }
    }

    private void applyInventoryActions() {
        if (!inWorld()) return;
        AutoItemModule item = enabled(RootState.get().modules().get("auto_item"), AutoItemModule.class);
        ThrowDebuffModule debuff = enabled(RootState.get().modules().get("throw_debuff"), ThrowDebuffModule.class);
        AutoPearlModule pearl = enabled(RootState.get().modules().get("auto_pearl"), AutoPearlModule.class);
        AutoArmorModule armor = enabled(RootState.get().modules().get("auto_armor"), AutoArmorModule.class);
        ArmorSwitchModule swap = enabled(RootState.get().modules().get("armor_switch"), ArmorSwitchModule.class);
        ChestStealerModule chest = enabled(RootState.get().modules().get("chest_stealer"), ChestStealerModule.class);
        RefillModule refill = enabled(RootState.get().modules().get("refill"), RefillModule.class);
        InventoryCleanerModule cleaner = enabled(RootState.get().modules().get("inventory_cleaner"), InventoryCleanerModule.class);
        AutoTotemModule totem = enabled(RootState.get().modules().get("auto_totem"), AutoTotemModule.class);
        InventoryManagerModule manager = enabled(RootState.get().modules().get("inventory_manager"),
                InventoryManagerModule.class);
        if (item == null && debuff == null && pearl == null && armor == null && swap == null
                && chest == null && refill == null && cleaner == null && totem == null && manager == null) return;
        try {
            if (!available(fCurrentScreen != null, "Minecraft.currentScreen")) return;
            Object screen = fCurrentScreen.get(minecraft);
            if (screen == null) {
                if ((item != null || debuff != null || pearl != null) && lastRightClickTick != tickCount()) {
                    inventoryActions().useHotbar(item, debuff, pearl);
                }
            } else if (armor != null || swap != null || chest != null || refill != null || cleaner != null
                    || totem != null || manager != null) {
                inventoryActions().handleWindow(screen, armor, swap, chest, refill, cleaner, totem, manager);
            }
        } catch (Throwable failure) {
            warnInventoryOnce("inventory access", failure);
        }
    }

    private Field mappedField(String owner, String name) {
        return findField(runtimeClass(owner), names.fieldName(owner, name));
    }

    private Method mappedMethod(String owner, String name, String descriptor) {
        return findMethod(runtimeClass(owner), names.methodName(owner, name, descriptor), paramTypes(descriptor));
    }

    /** Optional 1.8.9 members. Resolve once, including negative lookups, on the first enabled action. */
    private final class InventoryActions {
        final Field count = mappedField(STACK, "stackSize");
        final Field damage = mappedField(STACK, "itemDamage");
        final Field tag = mappedField(STACK, "stackTagCompound");
        final Method maxDamage = mappedMethod(STACK, "getMaxDamage", "()I");
        final Method damageable = mappedMethod(STACK, "isItemStackDamageable", "()Z");
        final Method stackable = mappedMethod(STACK, "isStackable", "()Z");
        final Field registry = mappedField(ITEM, "itemRegistry");
        final Method registryKey = mappedMethod("net/minecraft/util/RegistryNamespaced", "getNameForObject",
                "(Ljava/lang/Object;)Ljava/lang/Object;");

        final Field hitType = mappedField(HIT, "typeOfHit");
        final Method hitPos = mappedMethod(HIT, "getBlockPos", "()Lnet/minecraft/util/BlockPos;");
        final Method stateAt = mappedMethod("net/minecraft/world/World", "getBlockState",
                "(Lnet/minecraft/util/BlockPos;)Lnet/minecraft/block/state/IBlockState;");
        final Method blockOf = mappedMethod("net/minecraft/block/state/IBlockState", "getBlock", "()Lnet/minecraft/block/Block;");
        final Method material = mappedMethod("net/minecraft/block/Block", "getMaterial", "()Lnet/minecraft/block/material/Material;");
        final Method optionalTool = mappedMethod("net/minecraft/block/material/Material", "isToolNotRequired", "()Z");
        final Method strength = mappedMethod(STACK, "getStrVsBlock", "(Lnet/minecraft/block/Block;)F");
        final Method enchantment = mappedMethod("net/minecraft/enchantment/EnchantmentHelper",
                "getEnchantmentLevel", "(ILnet/minecraft/item/ItemStack;)I");
        final Method harvest = mappedMethod(STACK, "canHarvestBlock", "(Lnet/minecraft/block/Block;)Z");

        private Object[] hotbar() throws IllegalAccessException {
            Object[] stacks = mainInventory();
            if (!available(stacks != null && stacks.length >= 9 && fCurrentItem != null, "mainInventory/currentItem")) return null;
            int selected = fCurrentItem.getInt(fInventoryPlayer.get(player()));
            return selected >= 0 && selected < 9 ? stacks : null;
        }

        final Class<?> blockItem = runtimeClass("net/minecraft/item/ItemBlock");
        final Field sideHit = mappedField(HIT, "sideHit");
        final Method offset = mappedMethod(POS, "offset", "(Lnet/minecraft/util/EnumFacing;)Lnet/minecraft/util/BlockPos;");
        final Method air = mappedMethod(WORLD, "isAirBlock", "(Lnet/minecraft/util/BlockPos;)Z");
        final Method loaded = mappedMethod(WORLD, "isBlockLoaded", "(Lnet/minecraft/util/BlockPos;)Z");
        final Method solid = mappedMethod("net/minecraft/block/material/Material", "isSolid", "()Z");
        final Method replaceable = mappedMethod("net/minecraft/block/Block", "isReplaceable",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/BlockPos;)Z");
        final Method placeable = mappedMethod("net/minecraft/item/ItemBlock", "canPlaceBlockOnSide",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;"
                        + "Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;)Z");
        final Field blockHitDelay = mappedField("net/minecraft/client/multiplayer/PlayerControllerMP", "blockHitDelay");
        final Constructor<?> position = blockPositionConstructor();
        int previousUseDelay, previousMineDelay;

        private Constructor<?> blockPositionConstructor() {
            Class<?> type = runtimeClass(POS);
            try {
                return type == null ? null : type.getConstructor(int.class, int.class, int.class);
            } catch (NoSuchMethodException ignored) {
                return null;
            }
        }

        private boolean solidAt(int x, int y, int z) {
            // An unknown sample must not be mistaken for a ledge.
            if (!available(position != null && loaded != null && stateAt != null && blockOf != null
                    && material != null && solid != null, "safe_walk block material")) return true;
            try {
                Object pos = position.newInstance(x, y, z);
                if (!(Boolean) loaded.invoke(world(), pos)) return true;
                Object block = blockOf.invoke(stateAt.invoke(world(), pos));
                return (Boolean) solid.invoke(material.invoke(block));
            } catch (Throwable failure) {
                warnInventoryOnce("safe_walk block query", failure);
                return true;
            }
        }

        private Object blockHit() throws IllegalAccessException {
            if (!available(fObjectMouseOver != null && hitType != null, "block hit type")) return null;
            Object hit = fObjectMouseOver.get(minecraft);
            Object type = hit == null ? null : hitType.get(hit);
            return type instanceof Enum && "BLOCK".equals(((Enum<?>) type).name()) ? hit : null;
        }

        private String targetBlockId() {
            try {
                Object hit = blockHit();
                if (hit == null || hitPos == null || stateAt == null || blockOf == null
                        || registry == null || registryKey == null) return null;
                Object pos = hitPos.invoke(hit);
                Object world = world();
                if (pos == null || world == null) return null;
                Object block = blockOf.invoke(stateAt.invoke(world, pos));
                if (block == null) return null;
                Object key = registryKey.invoke(registry.get(null), block);
                return key == null ? null : key.toString();
            } catch (Throwable ignored) {
                return null;
            }
        }

        private boolean isBlockStack(Object stack) throws IllegalAccessException {
            return stack != null && available(blockItem != null && fStackItem != null && count != null,
                    "block item/stack size") && count.getInt(stack) > 0 && blockItem.isInstance(fStackItem.get(stack));
        }

        private boolean holdingBlock() throws IllegalAccessException {
            Object[] stacks = hotbar();
            return stacks != null && isBlockStack(stacks[selectedSlot()]);
        }

        private int blockSlot(Object[] stacks) throws IllegalAccessException {
            int current = selectedSlot();
            if (isBlockStack(stacks[current])) return current;
            for (int i = 0; i < 9; i++) {
                if (isBlockStack(stacks[i])) return i;
            }
            return -1;
        }

        // Held mouse buttons also go through vanilla directly. A rising timer signals a new
        // action, not another use on every tick of the same cooldown.
        private void updateBlockDelays(FastPlaceModule place, FastBreakModule mine) throws IllegalAccessException {
            if (blockHit() == null) {
                previousUseDelay = previousMineDelay = 0;
                return;
            }
            tickBlockModuleTimers(place, mine);
            boolean placeHeld = place != null && fastPlaceAllows(place);
            if (place != null && useKeyDown() && available(fRightClickDelayTimer != null, "rightClickDelayTimer")
                    && placeHeld) {
                int delay = fRightClickDelayTimer.getInt(minecraft);
                if (delay > previousUseDelay && lastRightClickTick != tickCount()) place.onUse(VanillaBridge.this);
                if (delay > 0 && place.canPlace(VanillaBridge.this)) {
                    fRightClickDelayTimer.setInt(minecraft, 0);
                    delay = 0;
                }
                previousUseDelay = delay;
            } else {
                previousUseDelay = 0;
            }
            if (mine != null && attackKeyDown() && available(controller != null && blockHitDelay != null,
                    "playerController.blockHitDelay")) {
                Object control = controller.get(minecraft);
                if (control == null) return;
                int delay = blockHitDelay.getInt(control);
                if (delay > previousMineDelay && lastLeftClickTick != tickCount()) mine.onMine(VanillaBridge.this);
                if (delay > 0 && fastBreakAllows(mine) && mine.canMine(VanillaBridge.this)) {
                    blockHitDelay.setInt(control, 0);
                    delay = 0;
                    applyBreakDamage(control, mine.breakDamage());
                }
                previousMineDelay = delay;
            } else {
                previousMineDelay = 0;
            }
        }

        private void placeBlock(ScaffoldModule scaffold, BlockInModule surround) throws ReflectiveOperationException {
            Object[] stacks = hotbar();
            if (stacks == null || !available(fPosX != null && fPosY != null && fPosZ != null
                    && usingItem != null, "placement position/isUsingItem") || (Boolean) usingItem.invoke(player())) return;
            int slot = blockSlot(stacks);
            if (slot < 0) return;
            double x = playerX(), y = playerY(), z = playerZ();
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return;
            int[] below = ScaffoldModule.blockBelow(x, y, z);
            boolean canTarget = available(fObjectMouseOver != null && hitType != null && hitPos != null
                    && sideHit != null && offset != null, "placement hit face");
            Object hit = canTarget ? blockHit() : null;
            Object base = hit == null ? null : hitPos.invoke(hit);
            Object face = hit == null ? null : sideHit.get(hit);
            Object pos = base == null || face == null ? null : offset.invoke(base, face);
            if (canTarget && pos == null) return; // Normal miss, not a missing binding.
            BlockRecord dest = pos == null ? null : POSITION_READERS.get(pos.getClass()).read(pos, "");
            if (canTarget && !available(dest != null, "placement coordinates")) return;
            // A use acts on the cached crosshair, not a newly written pitch. Only click if the
            // actual neighbor is one of the module's targets and vanilla allows placement there.
            int dx = dest == null ? 0 : dest.x - below[0];
            int dz = dest == null ? 0 : dest.z - below[2];
            boolean under = scaffold != null && (dest == null || dest.y == below[1]);
            if (under && (dx != 0 || dz != 0)) {
                under = matchesOffset(dx, dz, ScaffoldModule.expandOffsets(scaffold.setting("expand").asInt()));
            }
            int[] around = surround == null ? null : surround.orderedOffsets();
            boolean beside = around != null && (dest == null || (dest.y == below[1] + 1 && matchesOffset(dx, dz, around)));
            if (!under && !beside) return;
            boolean click = dest != null && available(loaded != null && air != null && stateAt != null
                    && blockOf != null && replaceable != null && placeable != null && mRightClickMouse != null,
                    "placement block checks/right click");
            if (click) {
                Object w = world();
                if (!(Boolean) loaded.invoke(w, base) || !(Boolean) loaded.invoke(w, pos) || !(Boolean) air.invoke(w, pos)
                        || (Boolean) replaceable.invoke(blockOf.invoke(stateAt.invoke(w, base)), w, base)
                        || !(Boolean) placeable.invoke(fStackItem.get(stacks[slot]), w, base, face, player(), stacks[slot])) return;
            }
            boolean useScaffold = under && scaffold.shouldPlace(VanillaBridge.this);
            if (useScaffold && scaffold.isTowerMode() && !scaffold.towerEnabled()) return;
            if (!useScaffold && !(beside && surround.shouldPlace(VanillaBridge.this))) return;
            boolean autoSwitch = useScaffold ? scaffold.autoSwitch()
                    : surround != null && surround.autoSwitch();
            if (!autoSwitch) {
                int current = selectedSlot();
                if (current < 0 || current >= stacks.length || !isBlockStack(stacks[current])) return;
                slot = current;
            }
            if (!useScaffold || scaffold.rotationStatic()) {
                int bx = dest != null ? dest.x : below[0] + (useScaffold ? 0 : around[0]);
                int by = dest != null ? dest.y : below[1] + (useScaffold ? 0 : 1);
                int bz = dest != null ? dest.z : below[2] + (useScaffold ? 0 : around[1]);
                if (available(fPitch != null, "placement pitch")) {
                    setPitch((float) ScaffoldModule.facingYawPitch(x, y, z, bx, by, bz)[1]);
                    applyPitchLock();
                }
            }
            if (click && fObjectMouseOver.get(minecraft) == hit) {
                useSlot(slot);
                if (useScaffold && scaffold.swingEnabled()) swing();
            } else if (!click) setSelectedSlot(slot); // Missing hit bindings: prepare only, never blind-click.
        }

        private boolean matchesOffset(int dx, int dz, int[] offsets) {
            for (int i = 0; i < offsets.length; i += 2) {
                if (dx == offsets[i] && dz == offsets[i + 1]) return true;
            }
            return false;
        }

        private void selectTool(AutoToolModule tool) throws ReflectiveOperationException {
            if (!available(fObjectMouseOver != null && hitType != null && hitPos != null && stateAt != null
                    && blockOf != null && material != null && optionalTool != null, "auto_tool block hit/material")) return;
            Object hit = fObjectMouseOver.get(minecraft);
            if (hit == null || !"BLOCK".equals(((Enum<?>) hitType.get(hit)).name())) return;
            Object pos = hitPos.invoke(hit);
            if (pos == null) return;
            Object block = blockOf.invoke(stateAt.invoke(world(), pos));
            if (block == null || !available(strength != null && harvest != null && maxDamage != null
                    && damage != null && damageable != null, "auto_tool mining speed/harvest/durability")) return;
            Object[] stacks = hotbar();
            if (stacks == null) return;
            boolean needsTool = !Boolean.TRUE.equals(optionalTool.invoke(material.invoke(block)));
            // Vanilla already accounts for tool class and harvest level. Use speed as the
            // effective tier before applying optional enchantment and durability tie-breaks.
            int[] tiers = new int[9], remaining = new int[9];
            int[] preferences = enchantment != null && (tool.preferEfficiency()
                    || tool.preferSilkTouch() || tool.preferFortune()) ? new int[9] : null;
            int fastest = 101;
            for (int i = 0; i < 9; i++) {
                Object stack = stacks[i];
                if (stack == null || (needsTool && !Boolean.TRUE.equals(harvest.invoke(stack, block)))) continue;
                if (!matchesFilter(tool.toolTypes(), stackName(stack))) continue;
                float speed = (Float) strength.invoke(stack, block);
                if (!(speed > 1.0f)) continue;
                int max = (Integer) maxDamage.invoke(stack);
                if (max <= 0) continue;
                remaining[i] = Boolean.TRUE.equals(damageable.invoke(stack)) ? max - damage.getInt(stack) : max;
                if (remaining[i] <= 0) continue;
                if (preferences != null) preferences[i] = EnchantmentPreference.tool(tool, enchantment, stack);
                tiers[i] = Math.round(speed * 100);
                fastest = Math.max(fastest, tiers[i]);
            }
            int current = selectedSlot();
            int best = tool.bestSlot(tiers, remaining, current, fastest, preferences);
            if (best != current && tool.shouldSwitch(best, current, VanillaBridge.this)) {
                if (tool.swapBack() && autoToolPrevSlot < 0) autoToolPrevSlot = current;
                autoToolSwitchedTick = tickCount();
                setSelectedSlot(best);
            }
        }

        final Method usingItem = mappedMethod(PLAYER, "isUsingItem", "()Z");
        final Method alive = mappedMethod(ENTITY, "isEntityAlive", "()Z");
        final Method spectator = mappedMethod(PLAYER, "isSpectator", "()Z");
        final Field airSpeed = mappedField(LIVING, "jumpMovementFactor");
        final Field capabilities = mappedField(PLAYER, "capabilities");
        final Field flying = mappedField("net/minecraft/entity/player/PlayerCapabilities", "isFlying");
        final Method riding = mappedMethod(ENTITY, "isRiding", "()Z");
        final Method inWater = mappedMethod(ENTITY, "isInWater", "()Z");
        final Method inLava = mappedMethod(ENTITY, "isInLava", "()Z");
        final Method onLadder = mappedMethod(LIVING, "isOnLadder", "()Z");
        final Field waterBucket = mappedField("net/minecraft/init/Items", "water_bucket");
        final Field provider = mappedField(WORLD, "provider");
        final Method vaporizes = mappedMethod("net/minecraft/world/WorldProvider", "doesWaterVaporize", "()Z");
        final Method bucketTrace = mappedMethod(ITEM, "getMovingObjectPositionFromPlayer",
                "(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;Z)Lnet/minecraft/util/MovingObjectPosition;");
        final Method teammate = mappedMethod(LIVING, "isOnSameTeam", "(Lnet/minecraft/entity/EntityLivingBase;)Z");
        final Method visible = mappedMethod(LIVING, "canEntityBeSeen", "(Lnet/minecraft/entity/Entity;)Z");
        final Method distance = mappedMethod(ENTITY, "getDistanceToEntity", "(Lnet/minecraft/entity/Entity;)F");
        final Class<?> playerType = runtimeClass(PLAYER);
        final Class<?> fireballType = runtimeClass("net/minecraft/entity/projectile/EntityFireball");
        final Field height = mappedField(ENTITY, "height");
        final Field players = mappedField("net/minecraft/world/World", "playerEntities");
        final Field effects = mappedField(LIVING, "activePotionsMap");
        final Field effectId = mappedField("net/minecraft/potion/PotionEffect", "potionID");
        final Method splash = mappedMethod("net/minecraft/item/ItemPotion", "isSplash", "(I)Z");
        final Method potionEffects = mappedMethod("net/minecraft/item/ItemPotion", "getEffects",
                "(Lnet/minecraft/item/ItemStack;)Ljava/util/List;");

        private boolean canMoveInAir(Object self) throws ReflectiveOperationException {
            return available(alive != null && spectator != null && capabilities != null && flying != null
                    && riding != null && usingItem != null && inWater != null && inLava != null
                    && onLadder != null, "air movement state")
                    && (Boolean) alive.invoke(self) && !(Boolean) spectator.invoke(self)
                    && !flying.getBoolean(capabilities.get(self)) && !(Boolean) riding.invoke(self)
                    && !(Boolean) usingItem.invoke(self) && !(Boolean) inWater.invoke(self)
                    && !(Boolean) inLava.invoke(self) && !(Boolean) onLadder.invoke(self);
        }

        private boolean useWaterBucket(MLGModule module, Object self, double fall) throws ReflectiveOperationException {
            Object hit = blockHit();
            if (hit == null || !available(hitPos != null && sideHit != null && offset != null && loaded != null
                    && air != null && fPosX != null && fPosY != null && fPosZ != null && waterBucket != null
                    && provider != null && vaporizes != null && bucketTrace != null && mRightClickMouse != null,
                    "mlg landing/bucket bindings") || !canMoveInAir(self)) return false;
            Object face = sideHit.get(hit);
            if (!(face instanceof Enum) || !"UP".equals(((Enum<?>) face).name())) return false;
            Object base = hitPos.invoke(hit);
            if (base == null) return false;
            Object pos = offset.invoke(base, face);
            if (pos == null) return false;
            BlockRecord dest = POSITION_READERS.get(pos.getClass()).read(pos, "");
            Object w = world();
            if (dest == null || dest.x != Math.floor(fPosX.getDouble(self)) || dest.z != Math.floor(fPosZ.getDouble(self))
                    || !(dest.y < fPosY.getDouble(self)) || (Boolean) vaporizes.invoke(provider.get(w))
                    || !(Boolean) loaded.invoke(w, base) || !(Boolean) loaded.invoke(w, pos)
                    || (Boolean) air.invoke(w, base) || !(Boolean) air.invoke(w, pos)) return false;

            Object[] stacks = hotbar();
            if (stacks == null || !available(count != null && fStackItem != null, "mlg hotbar stack")) return false;
            Object bucket = waterBucket.get(null);
            if (bucket == null) return false;
            for (int slot = 0; slot < 9; slot++) {
                if (!module.autoSwitch() && slot != selectedSlot()) continue;
                Object stack = stacks[slot];
                if (stack == null || count.getInt(stack) <= 0 || fStackItem.get(stack) != bucket) continue;
                // Filled buckets ray-trace again on use. The view may have changed since objectMouseOver.
                Object trace = bucketTrace.invoke(bucket, w, self, false);
                if (trace == null || hitType.get(trace) != hitType.get(hit) || sideHit.get(trace) != face
                        || !base.equals(hitPos.invoke(trace)) || fObjectMouseOver.get(minecraft) != hit
                        || !module.shouldMLG(false, fall, true, VanillaBridge.this)) return false;
                int previous = selectedSlot();
                float previousPitch = pitch();
                boolean straightForward = forwardKeyDown() && !backKeyDown();
                float aimPitch = module.nextAimPitch(straightForward);
                Object silentLook = null;
                if (module.silentAim()) {
                    bindSilentRotation();
                    boolean onGroundNow = fOnGround != null && fOnGround.getBoolean(self);
                    silentLook = silentRotation.look(yaw(), aimPitch, onGroundNow);
                } else if (aimPitch >= 60.0f && aimPitch <= 90.0f && fPitch != null) {
                    setPitch(aimPitch);
                }
                boolean placed = false;
                try {
                    if (silentLook != null) sendSilentRotationPacket(silentLook);
                    placed = useSlot(slot) && lastRightClickTick == tickCount();
                    if (placed && module.pickupWater()) mlgPickupPending = true;
                } finally {
                    if (!module.silentAim()
                            && (module.restoreRotation() || !module.staticMode()) && fPitch != null) {
                        setPitch(previousPitch);
                    }
                    if (player() == self && selectedSlot() == slot
                            && (!placed || !module.pickupWater())) setSelectedSlot(previous);
                }
                return placed;
            }
            return false;
        }

        private String itemId(Object stack) throws ReflectiveOperationException {
            if (stack == null) return "";
            if (registry != null && registryKey != null) {
                Object key = registryKey.invoke(registry.get(null), fStackItem.get(stack));
                if (key != null) return normalizeItem(key.toString());
            }
            String name = stackName(stack);
            if (!available(name != null, "item registry/unlocalized name")) return "";
            return normalizeItem(name);
        }

        private void useHotbar(AutoItemModule item, ThrowDebuffModule debuff, AutoPearlModule pearl)
                throws ReflectiveOperationException {
            Object[] stacks = hotbar();
            if (stacks == null || !available(fStackItem != null && count != null && usingItem != null
                    && mRightClickMouse != null, "item/stackSize/isUsingItem/rightClickMouse")
                    || Boolean.TRUE.equals(usingItem.invoke(player()))) return;
            // Decisions consume cooldowns. Stop after one action and respect earlier users of rightClick.
            if (item != null) {
                try {
                    if (useConfiguredItem(item, stacks)) return;
                } catch (Throwable failure) {
                    warnInventoryOnce("auto_item", failure);
                }
            }
            if (debuff != null) {
                try {
                    if (throwDebuff(debuff, stacks)) return;
                } catch (Throwable failure) {
                    warnInventoryOnce("throw_debuff", failure);
                }
            }
            if (pearl != null) {
                try {
                    throwPearl(pearl, stacks);
                } catch (Throwable failure) {
                    warnInventoryOnce("auto_pearl", failure);
                }
            }
        }

        private boolean useConfiguredItem(AutoItemModule module, Object[] stacks) throws ReflectiveOperationException {
            String configured = module.setting("item").asText();
            String wanted = normalizeItem(configured);
            if (wanted.isEmpty() || !available(mGetHealth != null || fHealth != null, "player health")) return false;
            float health = playerHealth();
            if (!(health > 0)) return false;
            String held = itemId(stacks[selectedSlot()]);
            if (wanted.equals(held)) return false;
            for (int i = 0; i < 9; i++) {
                if (stacks[i] != null && count.getInt(stacks[i]) > 0 && wanted.equals(itemId(stacks[i]))) {
                    return module.shouldUse(held, health, true, VanillaBridge.this) && useSlot(i);
                }
            }
            String fallback = module.fallbackItem();
            if (fallback != null && !fallback.trim().isEmpty()) {
                String fallbackWanted = normalizeItem(fallback);
                if (!fallbackWanted.isEmpty() && !fallbackWanted.equals(held)) {
                    for (int i = 0; i < 9; i++) {
                        if (stacks[i] != null && count.getInt(stacks[i]) > 0
                                && fallbackWanted.equals(itemId(stacks[i]))) {
                            return module.shouldUse(held, health, true, VanillaBridge.this) && useSlot(i);
                        }
                    }
                }
            }
            return false;
        }

        private double enemyDistance(Object target) throws ReflectiveOperationException {
            Object self = player();
            if (target == null || target == self || !available(playerType != null && alive != null
                    && spectator != null && teammate != null && visible != null && distance != null,
                    "enemy type/alive/team/visibility/distance") || !playerType.isInstance(target)
                    || !(Boolean) alive.invoke(target) || (Boolean) spectator.invoke(target)
                    || (Boolean) teammate.invoke(self, target) || !(Boolean) visible.invoke(self, target)) return 0;
            double d = (Float) distance.invoke(self, target);
            return Double.isFinite(d) ? d : 0;
        }

        private boolean throwDebuff(ThrowDebuffModule module, Object[] stacks) throws ReflectiveOperationException {
            if (!available(fObjectMouseOver != null && fEntityHit != null, "throw_debuff entity hit")) return false;
            Object target = crosshairEntity();
            double range = enemyDistance(target);
            if (range <= 0 || !available(effects != null && effectId != null && splash != null
                    && potionEffects != null && damage != null && (mGetHealth != null || fHealth != null),
                    "throw_debuff potion effects/splash/health")) return false;
            Object active = effects.get(target);
            if (!(active instanceof Map)) return false;
            boolean hasDebuff = false;
            for (Object id : ((Map<?, ?>) active).keySet()) {
                if (id instanceof Integer && debuffName((Integer) id) != null) hasDebuff = true;
            }
            for (int i = 0; i < 9; i++) {
                Object stack = stacks[i];
                if (stack == null || count.getInt(stack) <= 0) continue;
                Object potion = fStackItem.get(stack);
                if (!potionEffects.getDeclaringClass().isInstance(potion)
                        || !(Boolean) splash.invoke(null, damage.getInt(stack))) continue;
                Object list = potionEffects.invoke(potion, stack);
                if (!(list instanceof Iterable)) continue;
                for (Object effect : (Iterable<?>) list) {
                    String name = debuffName(effectId.getInt(effect));
                    if (name != null) {
                        return module.shouldThrow(name, range, playerHealth(), hasDebuff, VanillaBridge.this)
                                && useSlot(i);
                    }
                }
            }
            return false;
        }

        private void throwPearl(AutoPearlModule module, Object[] stacks) throws ReflectiveOperationException {
            int slot = -1, pearls = 0;
            for (int i = 0; i < 9; i++) {
                if (!"ender_pearl".equals(itemId(stacks[i])) || count.getInt(stacks[i]) <= 0) continue;
                if (slot < 0) slot = i;
                pearls += count.getInt(stacks[i]);
            }
            if (slot < 0 || !available(players != null && fOnGround != null && mIsSneaking != null,
                    "auto_pearl playerEntities/onGround/isSneaking")) return;
            Object list = players.get(world());
            if (!(list instanceof Iterable)) return;
            double nearest = Double.POSITIVE_INFINITY;
            for (Object other : (Iterable<?>) list) {
                double d = enemyDistance(other);
                if (d > 0 && d < nearest) nearest = d;
            }
            if (Double.isFinite(nearest) && module.shouldThrow(nearest, fOnGround.getBoolean(player()),
                    isSneaking(), pearls, VanillaBridge.this)) useSlot(slot);
        }

        private boolean useSlot(int slot) throws IllegalAccessException {
            setSelectedSlot(slot);
            if (!available(fCurrentItem.getInt(fInventoryPlayer.get(player())) == slot, "hotbar selection")) return false;
            rightClick();
            return true;
        }

        final Class<?> guiChest = runtimeClass(GUI + "GuiChest");
        final Class<?> guiInventory = runtimeClass(GUI + "GuiInventory");
        final Class<?> playerContainer = runtimeClass("net/minecraft/inventory/ContainerPlayer");
        final Class<?> chestContainer = runtimeClass("net/minecraft/inventory/ContainerChest");
        final Field chestInventory = mappedField("net/minecraft/inventory/ContainerChest", "lowerChestInventory");
        final Field guiContainer = mappedField(GUI + "GuiContainer", "inventorySlots");
        final Field openContainer = mappedField(PLAYER, "openContainer");
        final Field inventoryContainer = mappedField(PLAYER, "inventoryContainer");
        final Field windowId = mappedField(CONTAINER, "windowId");
        final Field slots = mappedField(CONTAINER, "inventorySlots");
        final Field carried = mappedField(INVENTORY, "itemStack");
        final Field owner = mappedField(SLOT, "inventory");
        final Field index = mappedField(SLOT, "slotIndex");
        final Field number = mappedField(SLOT, "slotNumber");
        final Method getStack = mappedMethod(SLOT, "getStack", "()Lnet/minecraft/item/ItemStack;");
        final Field controller = mcField("playerController");
        final Method windowClick = mappedMethod("net/minecraft/client/multiplayer/PlayerControllerMP",
                "windowClick", "(IIIILnet/minecraft/entity/player/EntityPlayer;)Lnet/minecraft/item/ItemStack;");

        private void handleWindow(Object screen, AutoArmorModule armor, ArmorSwitchModule swap,
                                  ChestStealerModule chest, RefillModule refill, InventoryCleanerModule cleaner,
                                  AutoTotemModule totem, InventoryManagerModule manager)
                throws ReflectiveOperationException {
            if (chest != null || refill != null) available(guiChest != null, "GuiChest");
            if (armor != null || swap != null || refill != null || cleaner != null || totem != null
                    || manager != null) {
                available(guiInventory != null, "GuiInventory");
            }
            boolean isChest = screen.getClass() == guiChest;
            if (isChest ? chest == null && refill == null : screen.getClass() != guiInventory
                    || (armor == null && swap == null && refill == null && cleaner == null && totem == null
                    && manager == null)) return;
            Object[] inv = mainInventory();
            if (!available(inv != null && inv.length == 36 && fStackItem != null && count != null
                    && controller != null && windowClick != null && guiContainer != null && openContainer != null
                    && carried != null && windowId != null && slots != null && owner != null && number != null
                    && index != null && getStack != null, "windowClick/container/slot bindings")) return;
            if (!available(isChest ? chestContainer != null && chestInventory != null
                    : playerContainer != null && inventoryContainer != null, "container type/inventory")) return;
            Object container = guiContainer.get(screen);
            if (container == null || container.getClass() != (isChest ? chestContainer : playerContainer)) return;
            if (!isChest && inventoryContainer.get(player()) != container) return;
            Window window = new Window(screen, container, isChest);
            if (!window.valid()) return;
            // A decision may mutate the window immediately. Never reuse a snapshot after a click.
            if (!isChest && (armor != null || swap != null) && equipArmor(window, armor, swap)) return;
            if (!isChest && totem != null && equipTotem(window, totem)) return;
            if (refill != null && refillHotbar(window, refill)) return;
            if (isChest && chest != null) takeChestSlot(window, chest);
            // Never discard newly looted items in a chest or touch crafting, armor or hotbar slots.
            if (!isChest && cleaner != null && cleanInventory(window, cleaner)) return;
            if (!isChest && manager != null) manageInventory(window, manager);
        }

        /** Vanilla layouts end in 27 storage and 9 hotbar slots. Validate ownership before using offsets. */
        private final class Window {
            final Object screen, container, self, inventory, control, chest;
            final int id, storage, hotbar, offhand;
            final List<?> slotList;
            final Object[] stacks;

            Window(Object screen, Object container, boolean isChest) throws IllegalAccessException {
                this.screen = screen;
                this.container = container;
                self = player();
                inventory = fInventoryPlayer.get(self);
                control = controller.get(minecraft);
                chest = isChest ? chestInventory.get(container) : null;
                id = windowId.getInt(container);
                slotList = (List<?>) slots.get(container);
                storage = isChest ? slotList.size() - 36 : 9;
                hotbar = storage + 27;
                offhand = offhandIndex(isChest, slotList.size());
                stacks = new Object[slotList.size()];
            }

            boolean current() throws IllegalAccessException {
                return inWorld() && player() == self && fCurrentScreen.get(minecraft) == screen
                        && guiContainer.get(screen) == container && openContainer.get(self) == container
                        && windowId.getInt(container) == id && controller.get(minecraft) == control
                        && fInventoryPlayer.get(self) == inventory;
            }

            boolean valid() throws ReflectiveOperationException {
                if (control == null || !current() || carried.get(inventory) != null) return false;
                if (screen.getClass() == guiChest) {
                    if (id <= 0 || chest == null || chest == inventory || storage < 9 || storage > 54 || storage % 9 != 0) return false;
                } else if (id != 0 || slotList.size() < 45 || slotList.size() > 46) return false;
                for (int i = chest == null ? 5 : 0; i < stacks.length; i++) {
                    Object slot = slotList.get(i);
                    if (slot == null) return false;
                    if (i == offhand) {
                        // 1.9+ style offhand slot; only its stack is needed.
                        stacks[i] = getStack.invoke(slot);
                        if (stacks[i] != null && count.getInt(stacks[i]) <= 0) return false;
                        continue;
                    }
                    boolean fromChest = chest != null && i < storage;
                    int expected = fromChest ? i : i < storage ? 44 - i : i < hotbar ? i - storage + 9 : i - hotbar;
                    if (owner.get(slot) != (fromChest ? chest : inventory)
                            || index.getInt(slot) != expected || number.getInt(slot) != i) return false;
                    stacks[i] = getStack.invoke(slot);
                    if (stacks[i] != null && count.getInt(stacks[i]) <= 0) return false;
                }
                return true;
            }

            void refresh(int slot) throws ReflectiveOperationException {
                if (slot < 0 || slot >= stacks.length) return;
                stacks[slot] = getStack.invoke(slotList.get(slot));
            }

            Object carriedStack() throws IllegalAccessException {
                return carried.get(inventory);
            }

            void click(int slot, int button, int mode) throws ReflectiveOperationException {
                if (slot < 0 || slot >= stacks.length || !current() || slots.get(container) != slotList
                        || slotList.size() != stacks.length || getStack.invoke(slotList.get(slot)) != stacks[slot]) return;
                windowClick.invoke(control, id, slot, button, mode, self);
            }

            boolean swap(int a, int b) throws ReflectiveOperationException {
                if (a == b || !current()) return false;
                Object firstStack = stacks[a], secondStack = stacks[b];
                if (firstStack == null && secondStack == null) return false;
                int first = firstStack != null ? a : b;
                int second = first == a ? b : a;
                Object moved = first == a ? firstStack : secondStack;
                click(first, 0, 0);
                if (!stackMatches(moved, carriedStack())) {
                    refresh(first);
                    return false;
                }
                refresh(first);
                click(second, 0, 0);
                Object placed = getStack.invoke(slotList.get(second));
                refresh(second);
                if (!stackMatches(moved, placed)) {
                    if (stackMatches(moved, carriedStack())) click(first, 0, 0);
                    refresh(first);
                    return false;
                }
                Object other = first == a ? secondStack : firstStack;
                if (other != null) {
                    if (!stackMatches(other, carriedStack())) return false;
                    click(first, 0, 0);
                    Object restored = getStack.invoke(slotList.get(first));
                    refresh(first);
                    return stackMatches(other, restored) && carriedStack() == null;
                }
                return carriedStack() == null;
            }
        }

        private boolean stackMatches(Object expected, Object actual) throws IllegalAccessException {
            if (expected == actual) return true;
            if (expected == null || actual == null) return false;
            return fStackItem.get(expected) == fStackItem.get(actual)
                    && count.getInt(expected) == count.getInt(actual)
                    && damage.getInt(expected) == damage.getInt(actual)
                    && java.util.Objects.equals(tag.get(expected), tag.get(actual));
        }

        private boolean isTotem(String id) {
            return id != null && id.toLowerCase(Locale.ROOT).contains("totem");
        }

        private boolean equipTotem(Window w, AutoTotemModule module) throws ReflectiveOperationException {
            if (w.offhand < 0) {
                available(false, "auto_totem offhand slot (1.9+ inventory container)");
                return false;
            }
            if (!available(fStackItem != null && count != null && registry != null && registryKey != null,
                    "auto_totem item identity")) return false;
            Object offhand = w.stacks[w.offhand];
            boolean offhandHas = offhand != null && count.getInt(offhand) > 0;
            int totems = 0;
            int source = -1;
            int searchFrom = module.allowInventory() ? w.storage : w.hotbar;
            int searchTo = module.allowInventory() ? w.hotbar : Math.min(w.stacks.length, w.hotbar + 9);
            for (int i = searchFrom; i < searchTo; i++) {
                Object stack = w.stacks[i];
                if (stack == null || count.getInt(stack) <= 0) continue;
                if (!isTotem(itemId(stack))) continue;
                totems += count.getInt(stack);
                if (source < 0) source = i;
            }
            float health = playerHealth();
            if (!module.shouldEquipTotem(health, totems, offhandHas, VanillaBridge.this) || source < 0) {
                return false;
            }
            Object candidate = w.stacks[source];
            w.click(source, 0, 0);
            if (!stackMatches(candidate, w.carriedStack())) {
                w.refresh(source);
                return false;
            }
            w.refresh(source);
            w.click(w.offhand, 0, 0);
            Object placed = getStack.invoke(w.slotList.get(w.offhand));
            w.refresh(w.offhand);
            if (stackMatches(candidate, placed) && w.carriedStack() == null) return true;
            if (stackMatches(candidate, w.carriedStack())) {
                w.click(source, 0, 0);
                w.refresh(source);
            }
            return false;
        }

        private void manageInventory(Window w, InventoryManagerModule module) throws ReflectiveOperationException {
            if (!module.ready(tickCount())) return;
            if (!available(fStackItem != null && count != null && registry != null && registryKey != null
                    && damage != null && maxDamage != null && damageable != null && tag != null,
                    "inventory_manager stack data")) return;
            for (int i = w.storage; i < w.hotbar; i++) {
                Object stack = w.stacks[i];
                if (stack == null || count.getInt(stack) <= 0) continue;
                String id = itemId(stack);
                if (id.isEmpty()) continue;
                double durability = durabilityPercent(stack);
                if (!module.shouldDrop(id, count.getInt(stack), durability)) continue;
                w.click(i, 1, 4);
                module.markAction(tickCount());
                return;
            }
            if (!module.shouldSort()) return;
            List<SortEntry> entries = new ArrayList<>();
            for (int i = w.storage; i < w.hotbar; i++) {
                Object stack = w.stacks[i];
                if (stack == null || count.getInt(stack) <= 0) continue;
                String id = itemId(stack);
                double durability = durabilityPercent(stack);
                String category = sortCategory(id, count.getInt(stack), durability, module);
                entries.add(new SortEntry(i, new InventorySortModel.Item(id,
                        category, count.getInt(stack), durability)));
            }
            if (entries.size() < 2) return;
            List<SortEntry> desired = new ArrayList<>(entries);
            final String sortMode = module.sortMode();
            Collections.sort(desired, new java.util.Comparator<SortEntry>() {
                @Override
                public int compare(SortEntry left, SortEntry right) {
                    if ("NAME".equals(sortMode)) {
                        int names = left.item.name.compareToIgnoreCase(right.item.name);
                        if (names != 0) return names;
                    } else if ("COUNT".equals(sortMode)) {
                        int counts = Integer.compare(right.item.count, left.item.count);
                        if (counts != 0) return counts;
                    }
                    return InventorySortModel.compare(left.item, right.item);
                }
            });
            for (int i = 0; i < desired.size(); i++) {
                SortEntry target = desired.get(i);
                if (target.slot == entries.get(i).slot) continue;
                int currentSlot = entries.get(i).slot;
                if (w.swap(currentSlot, target.slot)) module.markAction(tickCount());
                return;
            }
        }

        private double durabilityPercent(Object stack) throws ReflectiveOperationException {
            if (stack == null || fStackItem == null || damage == null || maxDamage == null) return -1.0;
            if (!Boolean.TRUE.equals(damageable.invoke(stack))) return -1.0;
            int max = (Integer) maxDamage.invoke(stack);
            if (max <= 0) return -1.0;
            int left = Math.max(0, max - damage.getInt(stack));
            return left * 100.0 / max;
        }

        private String sortCategory(String id, int stackCount, double durability,
                                    InventoryManagerModule module) {
            String name = id == null ? "" : id.toLowerCase(Locale.ROOT);
            if (name.contains("sword") || name.contains("axe") || name.contains("bow")) return "weapon";
            if (name.contains("helmet") || name.contains("chestplate") || name.contains("leggings")
                    || name.contains("boots")) return "armor";
            if (module != null && module.shouldDrop(id, stackCount, durability)) return "junk";
            return "other";
        }

        private final class SortEntry {
            final int slot;
            final InventorySortModel.Item item;

            SortEntry(int slot, InventorySortModel.Item item) {
                this.slot = slot;
                this.item = item;
            }
        }

        private void takeChestSlot(Window w, ChestStealerModule module) throws ReflectiveOperationException {
            if (module.onlyChests()) {
                boolean ender = w.chest != null && w.chest.getClass().getName().toLowerCase(Locale.ROOT)
                        .contains("ender");
                if (ender && !module.enderChest()) return;
            }
            boolean space = false;
            for (int i = w.storage; i < w.stacks.length; i++) {
                if (w.stacks[i] == null) space = true;
            }
            if (!space) return;
            int[] values = new int[w.storage];
            for (int i = 0; i < values.length; i++) {
                if (w.stacks[i] == null) continue;
                String name = itemId(w.stacks[i]);
                if (!matchesFilter(module.itemFilter(), name)) continue;
                // nextSlot uses 10 as its valuable cutoff. Unknown IDs never qualify as valuables.
                values[i] = name.startsWith("diamond") || name.startsWith("iron_") || name.startsWith("gold_")
                        || "golden_apple".equals(name) || "ender_pearl".equals(name) || "emerald".equals(name)
                        || "potion".equals(name) ? 10 : 1;
            }
            int next = module.nextSlot(values, 0, VanillaBridge.this);
            if (next >= 0 && next < values.length && values[next] > 0) w.click(next, 0, 1);
        }

        private boolean refillHotbar(Window w, RefillModule module) throws ReflectiveOperationException {
            if (!available(stackable != null && damage != null && tag != null, "refill stack comparison")) return false;
            // Mode 2 swaps a player storage slot with the specified hotbar key. Never exchange
            // the player's existing stack with a foreign inventory.
            int[] counts = new int[w.hotbar];
            for (int key = 0; key < 9; key++) {
                Object held = w.stacks[w.hotbar + key];
                if (held == null || !(Boolean) stackable.invoke(held)) continue;
                String heldId = itemId(held);
                if (!matchesFilter(module.itemFilter(), heldId)
                        || matchesFilterNonEmpty(module.blacklist(), heldId)) continue;
                int size = count.getInt(held);
                if (size >= module.setting("threshold").asInt()) continue;
                int best = -1;
                for (int i = w.storage; i < w.hotbar; i++) {
                    Object other = w.stacks[i];
                    counts[i] = other != null && count.getInt(other) > size && sameItem(held, other)
                            ? count.getInt(other) : 0;
                    if (counts[i] > 0 && (best < 0
                            || (module.preferFullStacks() ? counts[i] > counts[best]
                            : counts[i] < counts[best]))) best = i;
                }
                if (best < 0 || !module.shouldRefill(size, VanillaBridge.this)) continue;
                int next = module.nextSlot(counts, "SMART".equals(module.mode()) ? best : w.storage, VanillaBridge.this);
                if (next < w.storage || next >= w.hotbar || counts[next] <= size) return false;
                w.click(next, key, 2);
                return true;
            }
            return false;
        }

        private boolean sameItem(Object a, Object b) throws IllegalAccessException {
            return a != null && b != null && fStackItem.get(a) != null && fStackItem.get(a) == fStackItem.get(b)
                    && damage.getInt(a) == damage.getInt(b) && java.util.Objects.equals(tag.get(a), tag.get(b));
        }

        private boolean cleanInventory(Window w, InventoryCleanerModule module) throws ReflectiveOperationException {
            if (!available(stackable != null && tag != null && damage != null && registry != null
                    && registryKey != null, "inventory_cleaner stack identity/tags")) return false;
            List<InventoryCleanerModel.Entry> entries = new ArrayList<>();
            for (int i = w.storage; i < w.hotbar; i++) {
                Object stack = w.stacks[i];
                if (stack == null || tag.get(stack) != null || !(Boolean) stackable.invoke(stack)) continue;
                Object key = registryKey.invoke(registry.get(null), fStackItem.get(stack));
                if (key == null || key.toString().isEmpty()) continue;
                entries.add(new InventoryCleanerModel.Entry(i, key + "#" + damage.getInt(stack),
                        count.getInt(stack), false, false));
            }
            int[] drops = module.slotsToDrop(entries);
            if (drops.length > 0 && drops[0] >= w.storage && drops[0] < w.hotbar) {
                w.click(drops[0], 1, 4);
                return true;
            }
            return false;
        }

        final Field armorType = mappedField(ARMOR, "armorType");
        final Field defense = mappedField(ARMOR, "damageReduceAmount");
        final Method armorMaterial = mappedMethod(ARMOR, "getArmorMaterial", "()Lnet/minecraft/item/ItemArmor$ArmorMaterial;");
        final Method accepts = mappedMethod(SLOT, "isItemValid", "(Lnet/minecraft/item/ItemStack;)Z");

        private final class Piece {
            final int slot, type, points, tier, remaining, max, percent;
            final boolean unbreakable;
            final double score;
            int protection;

            Piece(int slot, Object stack, Object item) throws ReflectiveOperationException {
                this.slot = slot;
                type = armorType.getInt(item);
                points = defense.getInt(item);
                String name = ((Enum<?>) armorMaterial.invoke(item)).name();
                tier = "DIAMOND".equals(name) ? 4 : "IRON".equals(name) ? 3 : "CHAIN".equals(name) ? 2
                        : "GOLD".equals(name) ? 1 : 0;
                max = (Integer) maxDamage.invoke(stack);
                unbreakable = max > 0 && !(Boolean) damageable.invoke(stack);
                remaining = unbreakable ? max : max - damage.getInt(stack);
                percent = max <= 0 ? 0 : (int) (remaining * 100L / max);
                score = AutoArmorModule.score(points, tier, remaining, max, unbreakable);
            }
        }

        private boolean equipArmor(Window w, AutoArmorModule armor, ArmorSwitchModule swap)
                throws ReflectiveOperationException {
            if (!available(armorType != null && defense != null && armorMaterial != null && damage != null
                    && maxDamage != null && damageable != null && accepts != null && tag != null,
                    "armor type/defense/material/durability/slot validation")) return false;
            boolean preferEnchanted = armor != null && armor.preferEnchanted();
            boolean preferProtection = swap != null && swap.preferProtection();
            Piece[] worn = new Piece[4], upgrade = new Piece[4], replacement = new Piece[4];
            for (int i = 5; i < w.stacks.length; i++) {
                Object stack = w.stacks[i];
                if (stack == null || count.getInt(stack) != 1) continue;
                Object item = fStackItem.get(stack);
                if (!armorType.getDeclaringClass().isInstance(item)) continue;
                Piece p = new Piece(i, stack, item);
                int t = p.type;
                if (t < 0 || t >= 4 || p.max <= 0) continue;
                if (i < w.storage) {
                    if (i == t + 5) worn[t] = p;
                    continue;
                }
                Piece old = worn[t];
                if (p.remaining <= 0 || (old == null && w.stacks[5 + t] != null)
                        || !(Boolean) accepts.invoke(w.slotList.get(5 + t), stack)) continue;
                if (preferEnchanted || preferProtection) {
                    p.protection = EnchantmentPreference.protection(enchantment, stack);
                }
                boolean fromHotbar = i >= w.hotbar;
                // shouldEquip assumes a zero tier for worn armor. Compare both real tiers first.
                if (armor != null && !(armor.onlyInventory() && fromHotbar)
                        && (old == null || p.score > old.score)
                        && (!preferEnchanted || armor.accepts(itemId(stack), p.remaining, p.max))
                        && (upgrade[t] == null || EnchantmentPreference.better(preferEnchanted,
                        p.protection, p.score, upgrade[t].protection, upgrade[t].score))) upgrade[t] = p;
                if (swap != null && !(swap.onlyInventory() && fromHotbar)
                        && old != null && p.points >= old.points && p.tier >= old.tier
                        && swap.gainsEnough(old.percent, p.percent) && (replacement[t] == null
                        || EnchantmentPreference.better(preferProtection, p.protection, p.percent,
                        replacement[t].protection, replacement[t].percent))) replacement[t] = p;
            }
            for (int t = 0; t < 4; t++) {
                Piece old = worn[t], p = upgrade[t], spare = replacement[t];
                if (armor != null && p != null && (!armor.setting("only_while_low").asBool()
                        || (available(mGetHealth != null || fHealth != null, "player health") && playerHealth() > 0))
                        && armor.shouldEquip(itemId(w.stacks[p.slot]), p.tier, p.points, p.remaining, p.max,
                        p.unbreakable, old == null ? 0 : old.points, old == null ? 0 : old.remaining,
                        old == null ? 0 : old.max, old != null && old.unbreakable, VanillaBridge.this)) {
                    swapArmor(w, p);
                    return true;
                }
                if (swap != null && spare != null && old.percent <= swap.setting("durability_threshold").asInt()
                        && swap.shouldSwitch(old.percent, spare.percent, true, VanillaBridge.this)) {
                    swapArmor(w, spare);
                    return true;
                }
            }
            return false;
        }

        private void swapArmor(Window w, Piece piece) throws ReflectiveOperationException {
            int target = 5 + piece.type;
            if (w.stacks[target] == null) {
                w.click(piece.slot, 0, 1); // Shift-click into an empty armor slot.
            } else if (piece.slot >= w.hotbar) {
                w.click(target, piece.slot - w.hotbar, 2);
            } else {
                // Number-key swaps avoid leaving armor on the cursor. Vanilla copies stacks
                // during a swap, so confirm each local result before the next click.
                int key = 8;
                for (int i = 0; i < 9; i++) {
                    if (w.stacks[w.hotbar + i] == null) { key = i; break; }
                }
                Object candidate = w.stacks[piece.slot], old = w.stacks[target];
                Object hotbarSlot = w.slotList.get(w.hotbar + key);
                w.click(piece.slot, key, 2);
                if (!sameItem(candidate, getStack.invoke(hotbarSlot))) return;
                w.stacks[piece.slot] = getStack.invoke(w.slotList.get(piece.slot));
                w.click(target, key, 2);
                if (sameItem(old, getStack.invoke(hotbarSlot))
                        && sameItem(candidate, getStack.invoke(w.slotList.get(target)))) w.click(piece.slot, key, 2);
            }
        }
    }

    /** Case-insensitive comma/whitespace filter match; an empty filter matches everything. */
    static boolean matchesFilter(String filter, String name) {
        if (filter == null || filter.trim().isEmpty()) return true;
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        for (String token : filter.toLowerCase(Locale.ROOT).split("[,\\s]+")) {
            if (!token.isEmpty() && lower.contains(token)) return true;
        }
        return false;
    }

    static boolean matchesFilterNonEmpty(String filter, String name) {
        if (filter == null || filter.trim().isEmpty()) return false;
        return matchesFilter(filter, name);
    }

    private static String normalizeItem(String raw) {
        String name = raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (name.startsWith("minecraft:")) name = name.substring(10);
        if (name.startsWith("item.") || name.startsWith("tile.")) name = name.substring(5);
        if ("applegold".equals(name) || "goldenapple".equals(name)) return "golden_apple";
        if ("enderpearl".equals(name)) return "ender_pearl";
        return name;
    }

    private static String debuffName(int id) {
        switch (id) {
            case 2: return "slowness";
            case 7: return "harming";
            case 18: return "weakness";
            case 19: return "poison";
            case 20: return "wither";
            default: return null;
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
                    dev.aac.core.modules.ScaffoldModule scaffold = enabled(
                            RootState.get().modules().get("scaffold"), dev.aac.core.modules.ScaffoldModule.class);
                    if (scaffold != null) mult *= scaffold.timerSpeed();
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
            boolean allowed = !ba.blocksOnly() || inventoryActions().holdingBlock();
            boolean sneak = allowed && ba.shouldSneak(onGround, backKeyDown(), forwardKeyDown(), this);
            if (sneak) {
                if (ba.sprintPause() && isSprinting()) setSprinting(false);
                setSneaking(true);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Anti AFK: periodic rotation + optional jump/swing. */
    private void applyAntiAfk() {
        try {
            dev.aac.core.state.AacModule aam = RootState.get().modules().get("anti_afk");
            if (!(aam instanceof dev.aac.core.modules.AntiAfkModule) || !aam.isEnabled()) return;
            dev.aac.core.modules.AntiAfkModule aa = (dev.aac.core.modules.AntiAfkModule) aam;
            releaseAntiAfkMove();
            if (aa.shouldAct(System.nanoTime(), this)) {
                double rotate = aa.setting("rotate").asNumber();
                if (rotate > 0) {
                    setYaw(aa.nextYaw(yaw()));
                    setPitch(aa.nextPitch(pitch()));
                }
                if (aa.setting("swing").asBool()) swing();
                if (aa.setting("jump").asBool()) jump();
                if (aa.setting("swap_slot").asBool()) setSelectedSlot((selectedSlot() + 1) % 9);
                if (aa.moveEnabled()) pressAntiAfkMove();
            }
        } catch (Throwable ignored) {
        }
    }

    private void pressAntiAfkMove() {
        try {
            ensureKeys();
            if (kbForward != null && fKeyPressed != null) {
                fKeyPressed.setBoolean(kbForward, true);
                antiAfkMoveHeld = true;
                antiAfkMoveReleaseTick = tickCount();
            }
        } catch (Throwable ignored) {
        }
    }

    private void releaseAntiAfkMove() {
        if (!antiAfkMoveHeld || antiAfkMoveReleaseTick != tickCount()) return;
        antiAfkMoveHeld = false;
        antiAfkMoveReleaseTick = -1L;
        try {
            if (kbForward != null && fKeyPressed != null) fKeyPressed.setBoolean(kbForward, false);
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
            boolean present = target != null;
            if (present && tb.isPlayersOnly()) {
                Class<?> playerType = runtimeClass(PLAYER);
                present = playerType != null && playerType.isInstance(target);
            }
            if (present && tb.isWeaponOnly() && !holdingWeapon()) present = false;
            double dist = target == null ? 0.0 : targetDistance(target);
            tb.onTarget(present, dist, RootState.get().ticks());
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
                float next = full.smoothGamma()
                        ? full.applySmoothGamma(cur, originalGamma)
                        : full.gammaToApply(originalGamma);
                fGamma.setFloat(gs, next);
            } else if (full.restoreGamma() && cur != originalGamma) {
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
            if (velocity.isOnlyWhileTargeting() && crosshairEntity() == null) return;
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

    @Override
    public void onRenderBlock(Object blockState) {
        if (blockState != null) blockRenderCalls.incrementAndGet();
        blocks.begin(blockState);
    }

    @Override
    public void onRenderBlockPos(Object blockPos) {
        blocks.finish(blockPos);
    }

    /** Oldest first, covering this tick and the previous tick, up to 4096 records total. */
    @Override
    public List<BlockRecord> blockRecords() {
        return blocks.snapshot();
    }

    public static final class BlockRecord {
        public final int x, y, z;
        public final String state;

        private BlockRecord(int x, int y, int z, String state) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.state = state;
        }
    }

    static final class BlockRecords {
        private static final int LIMIT = 4096;
        private final ArrayDeque<BlockRecord> records = new ArrayDeque<>(LIMIT);
        // Previous tick's records form a prefix of the queue, even after eviction.
        private int previousCount;
        private volatile long tick;

        // Each chunk worker receives the two entry hooks in order.
        private static final class Pending {
            long tick;
            String state;
        }

        private final ThreadLocal<Pending> pending = ThreadLocal.withInitial(Pending::new);

        void begin(Object blockState) {
            Pending last = pending.get();
            last.tick = tick;
            last.state = blockState == null ? null : stateName(blockState);
        }

        private static String stateName(Object state) {
            // Vanilla states share an implementation class. Their text includes the registry ID.
            try {
                String name = state.toString();
                if (name != null && (name.indexOf(':') > 0 || name.toLowerCase(Locale.ROOT).contains("spawner"))) {
                    return name;
                }
            } catch (RuntimeException | LinkageError ignored) {
                // Keep the class name for clients without a usable state description.
            }
            return state.getClass().getName();
        }

        void finish(Object pos) {
            Pending last = pending.get();
            String state = last.state;
            long started = last.tick;
            last.state = null;
            if (state == null || pos == null || started != tick) return;

            BlockRecord record;
            try {
                record = POSITION_READERS.get(pos.getClass()).read(pos, state);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                return;
            }
            if (record == null) return;
            synchronized (this) {
                if (started != tick) return;
                if (records.size() == LIMIT) {
                    records.removeFirst();
                    if (previousCount > 0) previousCount--;
                }
                records.addLast(record);
            }
        }

        synchronized void nextTick() {
            tick++;
            for (int i = 0; i < previousCount; i++) records.removeFirst();
            previousCount = records.size();
        }

        synchronized List<BlockRecord> snapshot() {
            return new ArrayList<>(records);
        }
    }

    private interface PositionReader {
        BlockRecord read(Object pos, String state) throws ReflectiveOperationException;
    }

    // Cache failures too. A chunk can submit thousands of positions of the same runtime class.
    private static final ClassValue<PositionReader> POSITION_READERS = new ClassValue<PositionReader>() {
        @Override
        protected PositionReader computeValue(Class<?> type) {
            PositionReader reader = positionReader(type, new NameResolver(NameResolver.Mode.NAMED, null));
            if (reader == null) {
                reader = positionReader(type, new NameResolver(NameResolver.Mode.SRG, Mappings.forSrg("1.8.9")));
            }
            if (reader == null) {
                reader = positionReader(type, new NameResolver(NameResolver.Mode.OBF, Mappings.forObf("1.8.9")));
            }
            return reader != null ? reader : (pos, state) -> null;
        }
    };

    private static PositionReader positionReader(Class<?> type, NameResolver resolver) {
        // MutableBlockPos overrides Vec3i's getters and can reuse the same object for many blocks.
        Method x = coordinateGetter(type, resolver, "getX");
        Method y = coordinateGetter(type, resolver, "getY");
        Method z = coordinateGetter(type, resolver, "getZ");
        if (x != null && y != null && z != null) {
            return (pos, state) -> new BlockRecord((int) x.invoke(pos), (int) y.invoke(pos), (int) z.invoke(pos), state);
        }
        // Obfuscated BlockPos constants shadow Vec3i fields. Only trust getters in that namespace.
        if (resolver.mode() == NameResolver.Mode.OBF) return null;
        if (resolver.mode() == NameResolver.Mode.SRG) {
            PositionReader mutable = fieldReader(type, resolver, MUTABLE_POS);
            if (mutable != null) return mutable;
        }
        return fieldReader(type, resolver, VEC3I);
    }

    private static Method coordinateGetter(Class<?> type, NameResolver resolver, String name) {
        String mapped = resolver.methodName(VEC3I, name, "()I");
        Method getter = findMethod(type, mapped, new Class<?>[0]);
        return getter != null && getter.getReturnType() == int.class && !Modifier.isStatic(getter.getModifiers())
                ? getter : null;
    }

    private static PositionReader fieldReader(Class<?> type, NameResolver resolver, String owner) {
        Field x = findField(type, resolver.fieldName(owner, "x"));
        Field y = findField(type, resolver.fieldName(owner, "y"));
        Field z = findField(type, resolver.fieldName(owner, "z"));
        if (!coordinateField(x) || !coordinateField(y) || !coordinateField(z)) return null;
        return (pos, state) -> new BlockRecord(x.getInt(pos), y.getInt(pos), z.getInt(pos), state);
    }

    private static boolean coordinateField(Field field) {
        return field != null && field.getType() == int.class && !Modifier.isStatic(field.getModifiers());
    }

    public int blockRenderCalls() {
        return blockRenderCalls.get();
    }

    void resetBlockRenderCalls() {
        blockRenderCalls.set(0);
    }

    private WorldGl worldGl;
    private final AtomicBoolean worldGlFailed = new AtomicBoolean();

    @Override
    public void onMouseOver(Object renderer) {
        try {
            ReachModule reach = enabled(RootState.get().modules().get("reach"), ReachModule.class);
            if (reach == null || !inWorld() || !gameplayActive()) return;
            double d = reach.rayReach(this);
            if (!(d > 0.0)) return;
            bindRay();
            if (!reach.reachesThroughWalls() && isBlockHit()) return;
            Object p = player();
            if (p == null) return;
            ensurePlayer(p);
            double ex = eyeX(), ey = eyeY(), ez = eyeZ();
            float yaw = cameraYaw(), pitch = cameraPitch();
            float f = (float) Math.cos(-yaw * 0.017453292F - (float) Math.PI);
            float f1 = (float) Math.sin(-yaw * 0.017453292F - (float) Math.PI);
            float f2 = -(float) Math.cos(-pitch * 0.017453292F);
            float f3 = (float) Math.sin(-pitch * 0.017453292F);
            Object w = world();
            if (w == null) return;
            if (fLoadedEntities == null) {
                String field = names.fieldName(WORLD, "loadedEntityList");
                fLoadedEntities = field == null ? null : findField(w.getClass(), field);
            }
            Object raw = fLoadedEntities == null ? null : fLoadedEntities.get(w);
            if (!(raw instanceof Iterable)) return;
            Class<?> living = runtimeClass(LIVING);
            Class<?> itemFrame = runtimeClass("net/minecraft/entity/item/EntityItemFrame");
            final Class<?> livingCls = living;
            final Class<?> frameCls = itemFrame;
            final Method collide = mCanBeCollidedWith;
            java.util.function.Predicate<Object> filter = new java.util.function.Predicate<Object>() {
                @Override
                public boolean test(Object e) {
                    if (e == null) return false;
                    boolean allowed = livingCls != null && livingCls.isInstance(e)
                            || frameCls != null && frameCls.isInstance(e);
                    if (!allowed) return false;
                    if (collide != null) {
                        try {
                            return Boolean.TRUE.equals(collide.invoke(e));
                        } catch (Throwable ignored) {
                            return true;
                        }
                    }
                    return true;
                }
            };
            ReachTrace.Hit hit = ReachTrace.trace((Iterable<?>) raw, p, null,
                    fPosX, fPosY, fPosZ, fRayWidth, fRayHeight,
                    ex, ey, ez, f1 * f2, f3, f * f2, d, 0.6, 0.1, filter);
            if (hit == null) return;
            if (!applyEntityHit(hit)) return;
        } catch (Throwable t) {
            AacLog.warn("reach mouse-over skipped: " + t);
        }
    }

    private void bindRay() {
        if (rayBound) return;
        rayBound = true;
        try {
            mCanBeCollidedWith = mappedMethod(ENTITY, "canBeCollidedWith", "()Z");
            fRayWidth = mappedField(ENTITY, "width");
            fRayHeight = mappedField(ENTITY, "height");
            fPointedEntity = mcField("pointedEntity");
            fRayTypeOfHit = mappedField(HIT, "typeOfHit");
            fRayBlockPos = mappedField(HIT, "blockPos");
            fRaySideHit = mappedField(HIT, "sideHit");
            Class<?> vec = runtimeClass("net/minecraft/util/Vec3");
            Class<?> mop = runtimeClass(HIT);
            if (vec != null) {
                for (Constructor<?> c : vec.getDeclaredConstructors()) {
                    Class<?>[] ps = c.getParameterTypes();
                    if (ps.length == 3 && ps[0] == double.class && ps[1] == double.class
                            && ps[2] == double.class) {
                        c.setAccessible(true);
                        ctVec3 = c;
                        break;
                    }
                }
            }
            Class<?> entityCls = runtimeClass(ENTITY);
            if (mop != null && vec != null && entityCls != null) {
                for (Constructor<?> c : mop.getDeclaredConstructors()) {
                    Class<?>[] ps = c.getParameterTypes();
                    if (ps.length == 2 && ps[1] == vec && ps[0].isAssignableFrom(entityCls)) {
                        c.setAccessible(true);
                        ctEntityHit = c;
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean isBlockHit() {
        if (fObjectMouseOver == null) return false;
        try {
            Object cur = fObjectMouseOver.get(minecraft);
            if (cur == null) return false;
            if (fRayBlockPos != null && fRayBlockPos.get(cur) != null) return true;
            if (fRayTypeOfHit == null) return false;
            Object kind = fRayTypeOfHit.get(cur);
            return kind instanceof Enum && "BLOCK".equals(((Enum<?>) kind).name());
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean applyEntityHit(ReachTrace.Hit hit) {
        if (fObjectMouseOver == null || ctVec3 == null || ctEntityHit == null) return false;
        try {
            Object vec = ctVec3.newInstance(hit.hitX, hit.hitY, hit.hitZ);
            Object mop = ctEntityHit.newInstance(hit.entity, vec);
            fObjectMouseOver.set(minecraft, mop);
            if (fPointedEntity != null) fPointedEntity.set(minecraft, hit.entity);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public void onWorldRender(Object renderer) {
        updateCameraFeatures(true);
        rememberClearWaterRenderer(renderer);
        if (worldGlFailed.get()) return;
        try {
            dev.aac.core.state.ModuleManager modules = RootState.get().modules();
            dev.aac.core.modules.ItemEspModule itemEsp =
                    enabled(modules.get("item_esp"), dev.aac.core.modules.ItemEspModule.class);
            dev.aac.core.modules.StorageEspModule storageEsp =
                    enabled(modules.get("storage_esp"), dev.aac.core.modules.StorageEspModule.class);
            dev.aac.core.modules.HitboxesModule hitboxes =
                    enabled(modules.get("hitboxes"), dev.aac.core.modules.HitboxesModule.class);
            dev.aac.core.modules.TrajectoriesModule trajectories =
                    enabled(modules.get("trajectories"), dev.aac.core.modules.TrajectoriesModule.class);
            BlockOverlayModule blockOverlay = enabled(modules.get("block_overlay"), BlockOverlayModule.class);
            ProjectilesModule projectiles = enabled(modules.get("projectiles"), ProjectilesModule.class);
            dev.aac.core.modules.XrayModule xray = enabled(modules.get("xray"),
                    dev.aac.core.modules.XrayModule.class);
            if (itemEsp == null && storageEsp == null && hitboxes == null && trajectories == null
                    && blockOverlay == null && projectiles == null && xray == null) return;
            if (worldGl == null) worldGl = new WorldGl(loader);
            if (!worldGl.begin()) return;
            try {
                double camX = eyeX(), camY = eyeY(), camZ = eyeZ();
                if (blockOverlay != null) {
                    try {
                        BlockRecord target = blockOverlayTarget();
                        if (target != null) {
                            worldGl.depthTest(!blockOverlay.throughWalls());
                            double[] pos = smoothedBlockTarget(blockOverlay, target, System.nanoTime());
                            double x0 = pos[0] - camX, y0 = pos[1] - camY, z0 = pos[2] - camZ;
                            worldGl.box(x0, y0, z0, x0 + 1.0, y0 + 1.0, z0 + 1.0,
                                    blockOverlay.outlineColor(), blockOverlay.fillColor(),
                                    blockOverlay.drawOutline(), blockOverlay.drawFill(),
                                    blockOverlay.lineWidth());
                            worldGl.depthTest(false);
                        }
                    } catch (Throwable ignored) {
                    }
                }
                WorldMarkers.draw(worldGl, this, camX, camY, camZ, itemEsp, storageEsp, projectiles);
                if (hitboxes != null) {
                    WorldMarkers.hitboxes(worldGl, espTargets(), camX, camY, camZ, hitboxes);
                }
                if (xray != null) {
                    try {
                        double range = xray.range();
                        int alpha = Math.max(4, Math.min(255, Math.round(xray.opacity() * 255f)));
                        int outline = (alpha << 24) | 0x0055FFFF;
                        int fill = (Math.max(4, alpha / 2) << 24) | 0x0055FFFF;
                        int shown = 0;
                        List<BlockRecord> records = blocks.snapshot();
                        for (int i = records.size() - 1; i >= 0 && shown < 512; i--) {
                            BlockRecord record = records.get(i);
                            if (record == null || record.state == null) continue;
                            String id = record.state;
                            int bracket = id.indexOf('[');
                            if (bracket >= 0) id = id.substring(0, bracket);
                            if (!xray.shouldShow(id, true)) continue;
                            double dx = record.x + 0.5 - camX, dy = record.y + 0.5 - camY,
                                    dz = record.z + 0.5 - camZ;
                            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                            if (distance > range) continue;
                            worldGl.box(record.x - camX, record.y - camY, record.z - camZ,
                                    record.x - camX + 1.0, record.y - camY + 1.0,
                                    record.z - camZ + 1.0, outline, fill,
                                    xray.outline(), xray.fill(), 2f);
                            if (xray.tracers()) {
                                worldGl.line(0, 0, 0, dx, dy, dz, outline, 2f);
                            }
                            shown++;
                        }
                    } catch (Throwable ignored) {
                    }
                }
                if (trajectories != null) {
                    boolean holding = true;
                    if (trajectories.onlyWhileHolding()) {
                        holding = false;
                        Object p = player();
                        if (p != null) {
                            ensurePlayer(p);
                            ensureExtras();
                            Object[] inv = mainInventory();
                            int slot = selectedSlot();
                            holding = inv != null && slot >= 0 && slot < inv.length && inv[slot] != null;
                        }
                    }
                    if (holding) {
                        double[] look = dev.aac.core.modules.render.CameraMath.lookVector(yaw(), pitch());
                        double[] points = trajectories.sample(playerX(), playerY() + 1.52, playerZ(),
                                look[0] * 1.5, look[1] * 1.5, look[2] * 1.5, 0.03);
                        if (points.length >= 6) {
                            double maxDistance = trajectories.distance();
                            boolean cull = trajectories.cullBehind();
                            double eyePx = camX, eyePy = camY, eyePz = camZ;
                            int count = points.length / 3;
                            int keep = 0;
                            double[] relative = new double[points.length];
                            for (int i = 0; i < count; i++) {
                                double px = points[i * 3], py = points[i * 3 + 1], pz = points[i * 3 + 2];
                                double dx = px - camX, dy = py - camY, dz = pz - camZ;
                                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                                if (distance > maxDistance) break;
                                if (cull && look[0] * dx + look[1] * dy + look[2] * dz < 0) break;
                                relative[keep * 3] = px - eyePx;
                                relative[keep * 3 + 1] = py - eyePy;
                                relative[keep * 3 + 2] = pz - eyePz;
                                keep++;
                            }
                            if (keep >= 2) {
                                double[] trimmed = new double[keep * 3];
                                System.arraycopy(relative, 0, trimmed, 0, trimmed.length);
                                double mid = keep / 2.0;
                                double midDist = Math.sqrt(
                                        (points[(int) mid * 3] - camX) * (points[(int) mid * 3] - camX)
                                        + (points[(int) mid * 3 + 1] - camY) * (points[(int) mid * 3 + 1] - camY)
                                        + (points[(int) mid * 3 + 2] - camZ) * (points[(int) mid * 3 + 2] - camZ));
                                int color = trajectories.colorFor(midDist);
                                float width = trajectories.lineWidth();
                                if (trajectories.drawLine()) worldGl.polyline(trimmed, color, width);
                                if (trajectories.drawDots()) worldGl.points(trimmed, color, 3f);
                                if (trajectories.showImpact()) {
                                    int last = keep - 1;
                                    double ix = relative[last * 3], iy = relative[last * 3 + 1],
                                            iz = relative[last * 3 + 2];
                                    double size = 0.05;
                                    worldGl.box(ix - size, iy - size, iz - size,
                                            ix + size, iy + size, iz + size,
                                            trajectories.colorFor(maxDistance), false, true, 1f);
                                }
                            }
                        }
                    }
                }
            } finally {
                worldGl.end();
            }
        } catch (Throwable failure) {
            if (worldGlFailed.compareAndSet(false, true)) {
                Throwable cause = failure instanceof java.lang.reflect.InvocationTargetException
                        && failure.getCause() != null ? failure.getCause() : failure;
                AacLog.warn("3D world render disabled for this bridge: " + cause);
            }
        }
    }

    private BlockRecord smoothBlockTarget;
    private long smoothBlockStart;
    private double[] smoothBlockFrom = new double[3], smoothBlockTo = new double[3];

    private double[] smoothedBlockTarget(BlockOverlayModule module, BlockRecord target, long now) {
        double tx = target.x, ty = target.y, tz = target.z;
        boolean changed = smoothBlockTarget == null || smoothBlockTarget.x != target.x
                || smoothBlockTarget.y != target.y || smoothBlockTarget.z != target.z;
        if (changed) {
            double[] current = smoothBlockTarget == null
                    ? new double[] {tx, ty, tz} : interpolatedBlock(module, now);
            smoothBlockFrom[0] = current[0];
            smoothBlockFrom[1] = current[1];
            smoothBlockFrom[2] = current[2];
            smoothBlockTo[0] = tx;
            smoothBlockTo[1] = ty;
            smoothBlockTo[2] = tz;
            smoothBlockStart = now;
            smoothBlockTarget = target;
        }
        if (!module.smooth() || module.smoothTimeMs() <= 0) {
            return new double[] {tx, ty, tz};
        }
        return interpolatedBlock(module, now);
    }

    private double[] interpolatedBlock(BlockOverlayModule module, long now) {
        if (!module.smooth() || module.smoothTimeMs() <= 0) {
            return new double[] {smoothBlockTo[0], smoothBlockTo[1], smoothBlockTo[2]};
        }
        double frac = Math.max(0.0, Math.min(1.0,
                (now - smoothBlockStart) / (double) module.smoothTimeMs()));
        return new double[] {
                smoothBlockFrom[0] + (smoothBlockTo[0] - smoothBlockFrom[0]) * frac,
                smoothBlockFrom[1] + (smoothBlockTo[1] - smoothBlockFrom[1]) * frac,
                smoothBlockFrom[2] + (smoothBlockTo[2] - smoothBlockFrom[2]) * frac
        };
    }

    private BlockRecord blockOverlayTarget() {
        try {
            if (!inWorld() || fObjectMouseOver == null || fCurrentScreen == null) return null;
            if (fCurrentScreen.get(minecraft) != null) return null;
            InventoryActions inv = inventoryActions();
            if (inv.hitType == null || inv.hitPos == null) return null;
            Object hit = fObjectMouseOver.get(minecraft);
            if (hit == null) return null;
            Object type = inv.hitType.get(hit);
            if (!(type instanceof Enum) || !"BLOCK".equals(((Enum<?>) type).name())) return null;
            Object pos = inv.hitPos.invoke(hit);
            if (pos == null) return null;
            PositionReader reader = POSITION_READERS.get(pos.getClass());
            return reader == null ? null : reader.read(pos, "");
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void ensureClearWaterBound(Object renderer) {
        if (clearWaterBound || renderer == null) return;
        clearWaterBound = true;
        try {
            Class<?> type = renderer.getClass();
            fFogRed = findField(type, names.fieldName("net/minecraft/client/renderer/EntityRenderer", "fogColorRed"));
            fFogGreen = findField(type, names.fieldName("net/minecraft/client/renderer/EntityRenderer", "fogColorGreen"));
            fFogBlue = findField(type, names.fieldName("net/minecraft/client/renderer/EntityRenderer", "fogColorBlue"));
            if (fFogRed != null && fFogGreen != null && fFogBlue != null) {
                savedFogRed = fFogRed.getFloat(renderer);
                savedFogGreen = fFogGreen.getFloat(renderer);
                savedFogBlue = fFogBlue.getFloat(renderer);
            }
        } catch (Throwable ignored) {
            fFogRed = fFogGreen = fFogBlue = null;
        }
    }

    private void rememberClearWaterRenderer(Object renderer) {
        if (renderer == null) return;
        ensureClearWaterBound(renderer);
        fogRenderer = renderer;
    }

    /**
     * Applies the configured water tint once the world pass has recomputed vanilla fog colors.
     * The render view entity gets a temporary Water Breathing effect while clear_water is active
     * so vanilla setupFog/updateFogColor use the clear water density (0.01) and bright color;
     * this hook still applies the module tint before the translucent water/particle passes.
     */
    private void applyClearWaterTint() {
        try {
            ClearWaterModule module = enabled(RootState.get().modules().get("clear_water"),
                    ClearWaterModule.class);
            if (module == null || !module.enabledForRender() || !module.affectFog() || !inWorld()) return;
            if (fogRenderer == null || fFogRed == null || fFogGreen == null || fFogBlue == null) return;
            Object view = currentRenderViewEntity();
            if (view == null) view = player();
            if (!isInWaterMaterial(view)) return;
            float[] rgb = module.fogColor();
            if (rgb == null || rgb.length < 3) return;
            fFogRed.setFloat(fogRenderer, rgb[0]);
            fFogGreen.setFloat(fogRenderer, rgb[1]);
            fFogBlue.setFloat(fogRenderer, rgb[2]);
            fogApplied = true;
        } catch (Throwable ignored) {
        }
    }

    private void restoreClearWaterIfDisabled() {
        try {
            if (!fogApplied) return;
            ClearWaterModule module = enabled(RootState.get().modules().get("clear_water"),
                    ClearWaterModule.class);
            if (module != null && inWorld()) return;
            if (fogRenderer != null && fFogRed != null && fFogGreen != null && fFogBlue != null) {
                fFogRed.setFloat(fogRenderer, savedFogRed);
                fFogGreen.setFloat(fogRenderer, savedFogGreen);
                fFogBlue.setFloat(fogRenderer, savedFogBlue);
            }
            fogApplied = false;
        } catch (Throwable ignored) {
        }
    }

    private void ensureWaterMaterialBound() {
        if (waterMaterialBound) return;
        waterMaterialBound = true;
        try {
            Class<?> material = runtimeClass("net/minecraft/block/material/Material");
            Class<?> entity = runtimeClass(ENTITY);
            if (material != null && entity != null) {
                String desc = "(Lnet/minecraft/block/material/Material;)Z";
                String method = names.methodName(ENTITY, "isInsideOfMaterial", desc);
                Class<?>[] params = paramTypes(desc);
                if (method != null && params != null) {
                    mIsInsideOfMaterial = findMethod(entity, method, params);
                }
                String field = names.fieldName("net/minecraft/block/material/Material", "water");
                Field f = field == null ? null : findField(material, field);
                if (f != null) waterMaterialObject = f.get(null);
            }
        } catch (Throwable ignored) {
            mIsInsideOfMaterial = null;
            waterMaterialObject = null;
        }
    }

    private boolean isInWaterMaterial(Object entity) {
        try {
            ensureWaterMaterialBound();
            if (entity == null || mIsInsideOfMaterial == null || waterMaterialObject == null) return false;
            return Boolean.TRUE.equals(mIsInsideOfMaterial.invoke(entity, waterMaterialObject));
        } catch (Throwable ignored) {
            return false;
        }
    }

    // ---- camera features (freecam / freelook / rearview / clear_water) ------

    private void ensureCameraBound() {
        if (cameraBound || names == null || minecraft == null) return;
        cameraBound = true;
        try {
            fRenderViewEntity = mcField("renderViewEntity");
            mSetRenderViewEntity = mcMethod("setRenderViewEntity", "(Lnet/minecraft/entity/Entity;)V");
            mGetRenderViewEntity = mcMethod("getRenderViewEntity", "()Lnet/minecraft/entity/Entity;");
            mMarkBlockRange = mappedMethod(WORLD, "markBlockRangeForRenderUpdate", "(IIIIII)V");
            Object gs = fGameSettings == null ? null : fGameSettings.get(minecraft);
            if (gs != null) {
                String fovField = names.fieldName(GAME_SETTINGS, "fovSetting");
                fFovSetting = fovField == null ? null : findField(gs.getClass(), fovField);
                String tpField = names.fieldName(GAME_SETTINGS, "thirdPersonView");
                fThirdPersonView = tpField == null ? null : findField(gs.getClass(), tpField);
            }
            Class<?> entityClass = runtimeClass(ENTITY);
            if (entityClass != null) {
                String inv = names.methodName(ENTITY, "isInvisible", "()Z");
                mIsInvisible = inv == null ? null : findMethod(entityClass, inv, new Class<?>[0]);
                String setInv = names.methodName(ENTITY, "setInvisible", "(Z)V");
                mSetInvisible = setInv == null ? null : findMethod(entityClass, setInv, new Class<?>[]{boolean.class});
                String eye = names.methodName(ENTITY, "getEyeHeight", "()F");
                mEntityGetEyeHeight = eye == null ? null : findMethod(entityClass, eye, new Class<?>[0]);
                String seenDesc = "(Lnet/minecraft/entity/Entity;)Z";
                String seen = names.methodName(LIVING, "canEntityBeSeen", seenDesc);
                Class<?>[] seenParams = paramTypes(seenDesc);
                Class<?> livingClass = runtimeClass(LIVING);
                mEntityCanSee = seen == null || seenParams == null || livingClass == null
                        ? null : findMethod(livingClass, seen, seenParams);
                String teamDesc = "(Lnet/minecraft/entity/EntityLivingBase;)Z";
                String team = names.methodName(LIVING, "isOnSameTeam", teamDesc);
                Class<?>[] teamParams = paramTypes(teamDesc);
                mSameTeam = team == null || teamParams == null || livingClass == null
                        ? null : findMethod(livingClass, team, teamParams);
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean entityInvisible(Object entity) {
        try {
            ensureCameraBound();
            return mIsInvisible != null && entity != null
                    && Boolean.TRUE.equals(mIsInvisible.invoke(entity));
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** True when visibility is confirmed; missing bindings stay permissive. */
    private boolean canEntitySee(Object viewer, Object target) {
        try {
            ensureCameraBound();
            if (mEntityCanSee == null || viewer == null || target == null) return true;
            return Boolean.TRUE.equals(mEntityCanSee.invoke(viewer, target));
        } catch (Throwable ignored) {
            return true;
        }
    }

    private boolean sameTeam(Object self, Object target) {
        try {
            ensureCameraBound();
            if (mSameTeam == null || self == null || target == null) return false;
            return Boolean.TRUE.equals(mSameTeam.invoke(self, target));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private String heldRawItemName() {
        try {
            Object[] inv = mainInventory();
            int slot = selectedSlot();
            if (inv == null || slot < 0 || slot >= inv.length || inv[slot] == null) return null;
            return stackName(inv[slot]);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Override
    public boolean holdingWeapon() {
        try {
            Object[] inv = mainInventory();
            int slot = selectedSlot();
            return inv != null && slot >= 0 && slot < inv.length && inv[slot] != null
                    && weaponKind(stackName(inv[slot])) != 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean aimAssistAllows(Object self, Object entity, boolean directCrosshair) {
        if (entity == null) return false;
        dev.aac.core.modules.AimAssistModule aim = enabled(RootState.get().modules().get("aim_assist"),
                dev.aac.core.modules.AimAssistModule.class);
        if (aim == null) return true;
        if (aim.isWeaponOnly() && !holdingWeapon()) return false;
        if (!aim.aimsInvisible() && entityInvisible(entity)) return false;
        if (aim.ignoresTeams() && sameTeam(self, entity)) return false;
        if (!directCrosshair && !aim.aimsThroughWalls() && !canEntitySee(self, entity)) return false;
        return true;
    }

    @Override
    public float mouseSensitivity() {
        try {
            Object gs = fGameSettings == null ? null : fGameSettings.get(minecraft);
            if (gs != null && fMouseSensitivity != null) {
                return dev.aac.core.human.MouseSensitivity.clampSensitivity(fMouseSensitivity.getFloat(gs));
            }
        } catch (Throwable ignored) {
        }
        return -1f;
    }

    @Override
    public boolean holdingBlock() {
        try {
            return inventoryActions().holdingBlock();
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public boolean breakingBlock() {
        try {
            if (!hitBlockBound) {
                hitBlockBound = true;
                fIsHittingBlock = mappedField("net/minecraft/client/multiplayer/PlayerControllerMP", "isHittingBlock");
            }
            Object control = mcField("playerController");
            return control != null && fIsHittingBlock != null && fIsHittingBlock.getBoolean(control);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public boolean containerOpen() {
        try {
            Object screen = currentScreen();
            return screen != null && OverlayRenderer.isInventoryScreen(screen, names);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean bindCameraEntity() {
        if (cameraEntityBound) return ctCameraEntity != null;
        cameraEntityBound = true;
        if (cameraEntityFailed || names == null) return false;
        try {
            Class<?> cls = runtimeClass("net/minecraft/client/entity/EntityOtherPlayerMP");
            if (cls == null) {
                cameraEntityFailed = true;
                return false;
            }
            for (Constructor<?> c : cls.getDeclaredConstructors()) {
                Class<?>[] p = c.getParameterTypes();
                if (p.length == 2 && p[0].getName().contains("World")) {
                    c.setAccessible(true);
                    ctCameraEntity = c;
                    break;
                }
            }
            if (ctCameraEntity == null) {
                cameraEntityFailed = true;
                warnCameraOnce("camera features disabled: EntityOtherPlayerMP constructor missing", null);
                return false;
            }
            fCamPosX = findField(cls, names.fieldName(ENTITY, "posX"));
            fCamPosY = findField(cls, names.fieldName(ENTITY, "posY"));
            fCamPosZ = findField(cls, names.fieldName(ENTITY, "posZ"));
            fCamPrevPosX = findField(cls, names.fieldName(ENTITY, "prevPosX"));
            fCamPrevPosY = findField(cls, names.fieldName(ENTITY, "prevPosY"));
            fCamPrevPosZ = findField(cls, names.fieldName(ENTITY, "prevPosZ"));
            fCamYaw = findField(cls, names.fieldName(ENTITY, "rotationYaw"));
            fCamPitch = findField(cls, names.fieldName(ENTITY, "rotationPitch"));
            fCamPrevYaw = findField(cls, names.fieldName(ENTITY, "prevRotationYaw"));
            fCamPrevPitch = findField(cls, names.fieldName(ENTITY, "prevRotationPitch"));
            String head = names.fieldName(ENTITY, "rotationYawHead");
            fCamRotYawHead = head == null ? null : findField(cls, head);
            String prevHead = names.fieldName(ENTITY, "prevRotationYawHead");
            fCamPrevRotYawHead = prevHead == null ? null : findField(cls, prevHead);
            fCamWorldObj = findField(cls, names.fieldName(ENTITY, "worldObj"));
            return true;
        } catch (Throwable failure) {
            cameraEntityFailed = true;
            warnCameraOnce("camera features disabled: " + failure, failure);
            return false;
        }
    }

    private void warnCameraOnce(String message, Throwable failure) {
        if (cameraWarned) return;
        cameraWarned = true;
        AacLog.warn(message);
    }

    private Object ensureCameraEntity() {
        if (cameraEntityFailed || names == null) return null;
        Object world = world();
        Object player = player();
        if (world == null || player == null) return null;
        if (cameraEntity != null && cameraEntityWorld == world) return cameraEntity;
        if (!bindCameraEntity()) return null;
        try {
            ensurePlayer(player);
            Object profile = playerProfile(player);
            if (profile == null) {
                cameraEntityFailed = true;
                warnCameraOnce("camera features disabled: local player has no GameProfile", null);
                return null;
            }
            Object entity = ctCameraEntity.newInstance(world, profile);
            cameraEntity = entity;
            cameraEntityWorld = world;
            if (fCamWorldObj != null) fCamWorldObj.set(entity, world);
            return entity;
        } catch (Throwable failure) {
            cameraEntity = null;
            cameraEntityWorld = null;
            cameraEntityFailed = true;
            warnCameraOnce("camera features disabled: " + failure, failure);
            return null;
        }
    }

    private Object playerProfile(Object player) {
        try {
            String method = names.methodName(PLAYER, "getGameProfile", "()Lcom/mojang/authlib/GameProfile;");
            if (method != null) {
                Method m = findMethod(player == null ? null : player.getClass(), method, new Class<?>[0]);
                if (m != null) {
                    Object v = m.invoke(player);
                    if (v != null) return v;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private String playerName(Object player) {
        try {
            String method = names.methodName(ENTITY, "getName", "()Ljava/lang/String;");
            if (method != null) {
                Method m = findMethod(player == null ? null : player.getClass(), method, new Class<?>[0]);
                if (m != null) {
                    Object v = m.invoke(player);
                    if (v instanceof String) return (String) v;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Object profile = playerProfile(player);
            if (profile != null) {
                Method m = profile.getClass().getMethod("getName");
                Object v = m.invoke(profile);
                if (v instanceof String) return (String) v;
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    private Object currentRenderViewEntity() {
        try {
            if (mGetRenderViewEntity != null) return mGetRenderViewEntity.invoke(minecraft);
            if (fRenderViewEntity != null) return fRenderViewEntity.get(minecraft);
        } catch (Throwable ignored) {
        }
        return player();
    }

    private void setRenderViewEntity(Object entity) {
        try {
            if (mSetRenderViewEntity != null) {
                mSetRenderViewEntity.invoke(minecraft, entity);
            } else if (fRenderViewEntity != null) {
                fRenderViewEntity.set(minecraft, entity);
            }
        } catch (Throwable ignored) {
        }
    }

    private void installCameraView(Object entity) {
        if (entity == null || minecraft == null) return;
        if (currentRenderViewEntity() != entity) setRenderViewEntity(entity);
        cameraViewInstalled = true;
    }

    private void restoreCameraView() {
        if (!cameraViewInstalled) return;
        cameraViewInstalled = false;
        Object player = player();
        if (player != null) setRenderViewEntity(player);
        else if (currentRenderViewEntity() == cameraEntity) setRenderViewEntity(null);
    }

    void endCameraFrame() {
        restoreCameraView();
        restoreFramePlayerVisibility();
        restoreFrameFov();
    }

    private int thirdPersonView() {
        try {
            Object gs = fGameSettings == null ? null : fGameSettings.get(minecraft);
            if (gs != null && fThirdPersonView != null) return fThirdPersonView.getInt(gs);
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private void applyFrameFov(float fov) {
        try {
            Object gs = fGameSettings == null ? null : fGameSettings.get(minecraft);
            if (gs == null || fFovSetting == null) return;
            if (!frameFovOverridden) {
                savedFovValue = fFovSetting.getFloat(gs);
                frameFovOverridden = true;
            }
            fFovSetting.setFloat(gs, fov);
        } catch (Throwable ignored) {
        }
    }

    private void restoreFrameFov() {
        if (!frameFovOverridden) return;
        frameFovOverridden = false;
        try {
            Object gs = fGameSettings == null ? null : fGameSettings.get(minecraft);
            if (gs != null && fFovSetting != null && !Float.isNaN(savedFovValue)) {
                fFovSetting.setFloat(gs, savedFovValue);
            }
        } catch (Throwable ignored) {
        }
        savedFovValue = Float.NaN;
    }

    private boolean playerIsInvisible(Object player) {
        try {
            if (mIsInvisible != null && player != null) {
                return Boolean.TRUE.equals(mIsInvisible.invoke(player));
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private void setEntityInvisible(Object entity, boolean invisible) {
        try {
            if (mSetInvisible != null && entity != null) {
                mSetInvisible.invoke(entity, Boolean.valueOf(invisible));
            }
        } catch (Throwable ignored) {
        }
    }

    private void setFramePlayerHidden(boolean hide) {
        Object player = player();
        if (player == null) return;
        if (hide) {
            if (!framePlayerHidden) {
                savedFrameInvisible = playerIsInvisible(player);
                framePlayerHidden = true;
            }
            setEntityInvisible(player, true);
        } else if (framePlayerHidden) {
            restoreFramePlayerVisibility();
        }
    }

    private void restoreFramePlayerVisibility() {
        if (!framePlayerHidden) return;
        framePlayerHidden = false;
        Object player = player();
        if (player != null) setEntityInvisible(player, savedFrameInvisible);
    }

    private static void setDoubleField(Field field, Object target, double value) {
        try {
            if (field != null) field.setDouble(target, value);
        } catch (Throwable ignored) {
        }
    }

    private static void setFloatField(Field field, Object target, float value) {
        try {
            if (field != null) field.setFloat(target, value);
        } catch (Throwable ignored) {
        }
    }

    private static void setBoolField(Field field, Object target, boolean value) {
        try {
            if (field != null) field.setBoolean(target, value);
        } catch (Throwable ignored) {
        }
    }

    private void setCameraPose(Object entity, double x, double y, double z,
                               double prevX, double prevY, double prevZ,
                               float yaw, float pitch, float prevYaw, float prevPitch) {
        setDoubleField(fCamPosX, entity, x);
        setDoubleField(fCamPosY, entity, y);
        setDoubleField(fCamPosZ, entity, z);
        setDoubleField(fCamPrevPosX, entity, prevX);
        setDoubleField(fCamPrevPosY, entity, prevY);
        setDoubleField(fCamPrevPosZ, entity, prevZ);
        setFloatField(fCamYaw, entity, yaw);
        setFloatField(fCamPitch, entity, pitch);
        setFloatField(fCamPrevYaw, entity, prevYaw);
        setFloatField(fCamPrevPitch, entity, prevPitch);
        setFloatField(fCamRotYawHead, entity, yaw);
        setFloatField(fCamPrevRotYawHead, entity, prevYaw);
    }

    private double prevPlayerX() {
        Object p = player();
        ensurePlayer(p);
        return getDouble(fPrevPosX, p);
    }

    private double prevPlayerY() {
        Object p = player();
        ensurePlayer(p);
        return getDouble(fPrevPosY, p);
    }

    private double prevPlayerZ() {
        Object p = player();
        ensurePlayer(p);
        return getDouble(fPrevPosZ, p);
    }

    private float prevYaw() {
        Object p = player();
        ensurePlayer(p);
        return getFloat(fPrevRotationYaw, p);
    }

    private float prevPitch() {
        Object p = player();
        ensurePlayer(p);
        return getFloat(fPrevRotationPitch, p);
    }

    private static float wrapDegrees(float angle) {
        float wrapped = angle % 360.0f;
        if (wrapped > 180.0f) wrapped -= 360.0f;
        if (wrapped <= -180.0f) wrapped += 360.0f;
        return wrapped;
    }

    private void resetPlayerView(float yaw, float pitch) {
        Object player = player();
        if (player == null) return;
        ensurePlayer(player);
        setYaw(yaw);
        setPitch(pitch);
        setFloat(fPrevRotationYaw, player, yaw);
        setFloat(fPrevRotationPitch, player, pitch);
    }

    private void ensureKeyboardBound() {
        if (keyboardBound) return;
        keyboardBound = true;
        if (names == null) return;
        try {
            Class<?> keyboard = Class.forName("org.lwjgl.input.Keyboard", false, loader);
            kIsKeyDown = keyboard.getMethod("isKeyDown", int.class);
        } catch (Throwable ignored) {
            keyboardFailed = true;
        }
        try {
            ensureKeys();
            if (kbForward != null) {
                String codeField = names.fieldName(KEY_BINDING, "keyCode");
                fKeyCode = codeField == null ? null : findField(kbForward.getClass(), codeField);
            }
        } catch (Throwable ignored) {
            fKeyCode = null;
        }
    }

    private boolean rawKeyDown(Object keyBinding) {
        if (keyBinding == null) return false;
        ensureKeyboardBound();
        if (kIsKeyDown != null && fKeyCode != null) {
            try {
                int code = fKeyCode.getInt(keyBinding);
                if (code <= 0) return false;
                return Boolean.TRUE.equals(kIsKeyDown.invoke(null, Integer.valueOf(code)));
            } catch (Throwable ignored) {
            }
        }
        return keyDown(keyBinding);
    }

    private void zeroKeyPressed(Object keyBinding) {
        if (keyBinding == null || fKeyPressed == null) return;
        try {
            fKeyPressed.setBoolean(keyBinding, false);
        } catch (Throwable ignored) {
        }
    }

    private void freezePlayerForFreeCam() {
        Object p = player();
        if (p == null) return;
        ensurePlayer(p);
        ensureKeys();
        ensureKeyboardBound();
        zeroKeyPressed(kbForward);
        zeroKeyPressed(kbBack);
        zeroKeyPressed(kbLeft);
        zeroKeyPressed(kbRight);
        zeroKeyPressed(kbJump);
        zeroKeyPressed(kbSneak);
        zeroKeyPressed(kbAttack);
        zeroKeyPressed(kbUse);
        suppressPlayerInput();
        setFloat(fMotionX, p, 0.0f);
        setFloat(fMotionY, p, 0.0f);
        setFloat(fMotionZ, p, 0.0f);
        setFloat(fFallDistance, p, 0.0f);
        setBoolField(fOnGround, p, true);
    }

    private void ensurePotionBound() {
        if (potionBound) return;
        potionBound = true;
        if (names == null) {
            potionFailed = true;
            return;
        }
        try {
            fActivePotionsMap = mappedField(LIVING, "activePotionsMap");
            Class<?> potion = runtimeClass("net/minecraft/potion/Potion");
            if (potion != null) {
                String field = names.fieldName("net/minecraft/potion/Potion", "waterBreathing");
                Field f = field == null ? null : findField(potion, field);
                if (f != null) {
                    Object value = f.get(null);
                    if (value != null) {
                        String getId = names.methodName("net/minecraft/potion/Potion", "getId", "()I");
                        if (getId != null) {
                            Method m = findMethod(potion, getId, new Class<?>[0]);
                            if (m != null) {
                                Object id = m.invoke(value);
                                if (id instanceof Number) waterBreathingId = ((Number) id).intValue();
                            }
                        }
                    }
                }
            }
            Class<?> effect = runtimeClass("net/minecraft/potion/PotionEffect");
            if (effect != null) {
                ctPotionEffect = effect.getConstructor(int.class, int.class, int.class);
                ctPotionEffect.setAccessible(true);
            }
            if (fActivePotionsMap == null || ctPotionEffect == null) potionFailed = true;
        } catch (Throwable ignored) {
            potionFailed = true;
        }
    }

    @SuppressWarnings("unchecked")
    private void configureCameraPotion(Object entity, boolean enable) {
        if (entity == null) return;
        ensurePotionBound();
        if (potionFailed || fActivePotionsMap == null || ctPotionEffect == null) return;
        try {
            Object raw = fActivePotionsMap.get(entity);
            if (!(raw instanceof Map)) return;
            Map<Object, Object> effects = (Map<Object, Object>) raw;
            Integer key = Integer.valueOf(waterBreathingId);
            if (enable) {
                if (!effects.containsKey(key)) {
                    effects.put(key, ctPotionEffect.newInstance(key, Integer.valueOf(72000), Integer.valueOf(0)));
                }
            } else {
                effects.remove(key);
            }
        } catch (Throwable ignored) {
        }
    }

    private void markChunksAround(double x, double z) {
        if (mMarkBlockRange == null) return;
        Object world = world();
        if (world == null) return;
        try {
            int cx = ((int) Math.floor(x)) >> 4;
            int cz = ((int) Math.floor(z)) >> 4;
            mMarkBlockRange.invoke(world,
                    Integer.valueOf((cx - 1) << 4), Integer.valueOf(0), Integer.valueOf((cz - 1) << 4),
                    Integer.valueOf(((cx + 2) << 4) - 1), Integer.valueOf(256),
                    Integer.valueOf(((cz + 2) << 4) - 1));
        } catch (Throwable ignored) {
        }
    }

    private void updateCameraChunks(double x, double z) {
        int cx = ((int) Math.floor(x)) >> 4;
        int cz = ((int) Math.floor(z)) >> 4;
        if (cx == cameraChunkX && cz == cameraChunkZ) return;
        cameraChunkX = cx;
        cameraChunkZ = cz;
        markChunksAround(x, z);
    }

    private void updateCameraFeatures(boolean frame) {
        try {
            if (names == null || minecraft == null) return;
            ensureCameraBound();
            if (!inWorld()) {
                if (cameraMode != CAMERA_NONE || freeCamWasActive || freeLookWasActive || rearviewWasActive) {
                    deactivateCameraState();
                }
                freeCamWasActive = false;
                freeLookWasActive = false;
                rearviewWasActive = false;
                restoreCape();
                restoreClearWaterIfDisabled();
                return;
            }
            Object player = player();
            if (player == null) return;
            ensurePlayer(player);
            dev.aac.core.state.ModuleManager modules = RootState.get().modules();
            FreeCamModule freeCam = enabled(modules.get("freecam"), FreeCamModule.class);
            FreeLookModule freeLook = enabled(modules.get("freelook"), FreeLookModule.class);
            RearviewModule rearview = enabled(modules.get("rearview"), RearviewModule.class);
            ClearWaterModule clearWater = enabled(modules.get("clear_water"), ClearWaterModule.class);
            boolean freeCamActive = freeCam != null && freeCam.isActive();
            boolean freeLookActive = freeLook != null && freeLook.isActive();
            boolean rearActive = rearview != null && rearview.isActive();
            if (freeCamActive && freeCam.disableOnDamage() && playerHurtTime() > 0) {
                freeCam.setEnabled(false);
                freeCamActive = false;
            }
            if (rearActive && rearview.disableOnDamage() && playerHurtTime() > 0) {
                rearview.setEnabled(false);
                rearActive = false;
            }

            if (freeCamActive) {
                if (!freeCamWasActive) {
                    freeCamWasActive = true;
                    double ex = playerX();
                    double ey = playerY();
                    double ez = playerZ();
                    freeCam.setPosition(ex, ey, ez);
                    freeCamLastX = freeCamPrevX = ex;
                    freeCamLastY = freeCamPrevY = ey;
                    freeCamLastZ = freeCamPrevZ = ez;
                }
                if (!frame && gameplayActive() && !OverlayRenderer.menuOpen) {
                    ensureKeyboardBound();
                    double forward = (rawKeyDown(kbForward) ? 1.0 : 0.0) - (rawKeyDown(kbBack) ? 1.0 : 0.0);
                    double strafe = (rawKeyDown(kbRight) ? 1.0 : 0.0) - (rawKeyDown(kbLeft) ? 1.0 : 0.0);
                    double vertical = (rawKeyDown(kbJump) ? 1.0 : 0.0) - (rawKeyDown(kbSneak) ? 1.0 : 0.0);
                    freeCamPrevX = freeCamLastX;
                    freeCamPrevY = freeCamLastY;
                    freeCamPrevZ = freeCamLastZ;
                    freeCam.step(yaw(), forward, strafe, vertical);
                    double[] pos = freeCam.position();
                    freeCamLastX = pos[0];
                    freeCamLastY = pos[1];
                    freeCamLastZ = pos[2];
                }
                freezePlayerForFreeCam();
            } else if (freeCamWasActive) {
                freeCamWasActive = false;
            }

            if (freeLookActive) {
                if (!freeLookWasActive) {
                    freeLookWasActive = true;
                    freeLookBaselineYaw = freeLook.savedYaw();
                    freeLookBaselinePitch = freeLook.savedPitch();
                    freeLookCumYaw = 0.0f;
                    freeLookCumPitch = 0.0f;
                    freeLookViewYaw = freeLookBaselineYaw;
                    freeLookViewPitch = freeLookBaselinePitch;
                    resetPlayerView(freeLookBaselineYaw, freeLookBaselinePitch);
                }
                if (frame) {
                    float currentYaw = yaw();
                    float currentPitch = pitch();
                    float dy = wrapDegrees(currentYaw - freeLookBaselineYaw);
                    float dp = currentPitch - freeLookBaselinePitch;
                    if (Math.abs(dy) > 1.0e-4f || Math.abs(dp) > 1.0e-4f) {
                        freeLookCumYaw += dy;
                        freeLookCumPitch += dp;
                    }
                    float[] view = freeLook.onMouse(freeLookCumYaw, freeLookCumPitch, this);
                    if (view != null && view.length >= 2) {
                        freeLookViewYaw = view[0];
                        freeLookViewPitch = view[1];
                    }
                    resetPlayerView(freeLookBaselineYaw, freeLookBaselinePitch);
                }
            } else if (freeLookWasActive) {
                freeLookWasActive = false;
                resetPlayerView(freeLookBaselineYaw, freeLookBaselinePitch);
                freeLookCumYaw = 0.0f;
                freeLookCumPitch = 0.0f;
            }

            if (rearActive) {
                rearviewWasActive = true;
            } else if (rearviewWasActive) {
                rearviewWasActive = false;
            }

            int desired = CAMERA_NONE;
            if (freeCamActive) desired = CAMERA_FREECAM;
            else if (rearActive) desired = CAMERA_REARVIEW;
            else if (freeLookActive) desired = CAMERA_FREELOOK;
            else if (clearWater != null && clearWater.enabledForRender() && clearWater.affectFog()
                    && isInWaterMaterial(player)) {
                desired = CAMERA_CLEARWATER;
            }
            if (desired == CAMERA_NONE) {
                deactivateCameraState();
                return;
            }
            Object entity = ensureCameraEntity();
            if (entity == null) {
                deactivateCameraState();
                return;
            }
            applyCameraMode(desired, player, entity, freeCam, freeLook, rearview, clearWater, frame);
        } catch (Throwable failure) {
            warnCameraOnce("camera feature update failed: " + failure, failure);
            deactivateCameraState();
        }
    }

    private void applyCameraMode(int mode, Object player, Object entity,
                                 FreeCamModule freeCam, FreeLookModule freeLook, RearviewModule rearview,
                                 ClearWaterModule clearWater, boolean frame) {
        cameraMode = mode;
        double x, y, z, prevX, prevY, prevZ;
        float yaw, pitch, prevYawValue, prevPitchValue;
        double eye = eyeHeight(player);
        double camEye = 1.62;
        try {
            if (mEntityGetEyeHeight != null) {
                Object v = mEntityGetEyeHeight.invoke(entity);
                if (v instanceof Number) camEye = ((Number) v).floatValue();
            }
        } catch (Throwable ignored) {
        }
        if (mode == CAMERA_FREECAM) {
            double[] pos = freeCam.position();
            x = pos[0];
            y = pos[1];
            z = pos[2];
            prevX = freeCamPrevX;
            prevY = freeCamPrevY;
            prevZ = freeCamPrevZ;
            yaw = this.yaw();
            pitch = this.pitch();
            prevYawValue = prevYaw();
            prevPitchValue = prevPitch();
        } else if (mode == CAMERA_REARVIEW) {
            double[] offset = rearview.cameraOffset(yaw());
            double[] prevOffset = rearview.cameraOffset(prevYaw());
            x = playerX() + offset[0];
            y = playerY() + offset[1];
            z = playerZ() + offset[2];
            prevX = prevPlayerX() + prevOffset[0];
            prevY = prevPlayerY() + prevOffset[1];
            prevZ = prevPlayerZ() + prevOffset[2];
            yaw = rearview.cameraYaw(this.yaw());
            pitch = rearview.cameraPitch(this.pitch());
            prevYawValue = rearview.cameraYaw(prevYaw());
            prevPitchValue = rearview.cameraPitch(prevPitch());
        } else if (mode == CAMERA_FREELOOK) {
            double correction = eye - camEye;
            x = playerX();
            y = playerY() + correction;
            z = playerZ();
            prevX = prevPlayerX();
            prevY = prevPlayerY() + correction;
            prevZ = prevPlayerZ();
            yaw = freeLookViewYaw;
            pitch = freeLookViewPitch;
            prevYawValue = yaw;
            prevPitchValue = pitch;
        } else {
            double correction = eye - camEye;
            x = playerX();
            y = playerY() + correction;
            z = playerZ();
            prevX = prevPlayerX();
            prevY = prevPlayerY() + correction;
            prevZ = prevPlayerZ();
            yaw = this.yaw();
            pitch = this.pitch();
            prevYawValue = prevYaw();
            prevPitchValue = prevPitch();
        }
        setCameraPose(entity, x, y, z, prevX, prevY, prevZ, yaw, pitch, prevYawValue, prevPitchValue);
        viewCamX = x;
        viewCamY = y + camEye;
        viewCamZ = z;
        viewCamYaw = yaw;
        viewCamPitch = pitch;
        if (!frame) return;
        installCameraView(entity);
        boolean hide = thirdPersonView() == 0 && (mode == CAMERA_FREELOOK || mode == CAMERA_CLEARWATER
                || (mode == CAMERA_FREECAM && freeCam != null && !freeCam.showHand())
                || (mode == CAMERA_REARVIEW && rearview != null && !rearview.showHand()));
        setFramePlayerHidden(hide);
        if (mode == CAMERA_REARVIEW && rearview != null) {
            applyFrameFov(rearview.fov());
        } else {
            restoreFrameFov();
        }
        boolean clearPlumbing = clearWater != null && clearWater.enabledForRender();
        configureCameraPotion(entity, clearPlumbing);
        updateCameraChunks(x, z);
    }

    private void deactivateCameraState() {
        int previous = cameraMode;
        cameraMode = CAMERA_NONE;
        endCameraFrame();
        if (cameraEntity != null) configureCameraPotion(cameraEntity, false);
        if (previous != CAMERA_NONE) {
            if (inWorld() && player() != null) markChunksAround(playerX(), playerZ());
            cameraChunkX = Integer.MIN_VALUE;
            cameraChunkZ = Integer.MIN_VALUE;
        }
        resetViewToPlayer();
    }

    private void resetViewToPlayer() {
        Object player = player();
        if (player == null) {
            viewCamX = viewCamY = viewCamZ = 0.0;
            viewCamYaw = viewCamPitch = 0.0f;
            return;
        }
        ensurePlayer(player);
        viewCamX = playerX();
        viewCamY = playerY() + eyeHeight(player);
        viewCamZ = playerZ();
        viewCamYaw = yaw();
        viewCamPitch = pitch();
    }

    // ---- cape texture override ---------------------------------------------

    private void updateCape() {
        try {
            if (names == null || minecraft == null) return;
            if (!inWorld()) {
                restoreCape();
                return;
            }
            CapeModule cape = enabled(RootState.get().modules().get("cape"), CapeModule.class);
            if (cape == null || !cape.isEnabled(false) || !cape.isVisibleFor(false, true)) {
                restoreCape();
                return;
            }
            Object player = player();
            if (player == null) {
                restoreCape();
                return;
            }
            Object info = capePlayerInfo(player);
            if (info == null) {
                restoreCape();
                return;
            }
            if (capeInfo != info || capeInfoField == null) {
                restoreCape();
                String fieldName = names.fieldName("net/minecraft/client/network/NetworkPlayerInfo", "locationCape");
                Field field = fieldName == null ? null : findField(info.getClass(), fieldName);
                if (field == null) return;
                capeInfo = info;
                capeInfoField = field;
                try {
                    capeOriginalLocation = field.get(info);
                } catch (Throwable ignored) {
                    capeOriginalLocation = null;
                }
            }
            CapeModel.Cape type = cape.capeType();
            if (type == CapeModel.Cape.NONE) {
                restoreCape();
                return;
            }
            if (cape.keepExistingCape(capeOriginalLocation != null)) {
                setCapeLocation(capeOriginalLocation);
                capeActiveLocation = null;
                capeActiveUrl = null;
                return;
            }
            String url = cape.textureUrlForPlayer(playerName(player));
            if (url == null) url = "";
            url = url.trim();
            if (url.isEmpty() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
                restoreCape();
                return;
            }
            int tint = cape.color();
            Object location = capeTint.matches(url, tint) ? capeTextures.get(url) : null;
            if (location == null) {
                location = loadCapeTexture(url, tint);
                if (location != null) capeTextures.put(url, location);
            }
            if (location == null) {
                restoreCape();
                return;
            }
            setCapeLocation(location);
            capeActiveLocation = location;
            capeActiveUrl = url;
        } catch (Throwable ignored) {
        }
    }

    private void setCapeLocation(Object location) {
        try {
            if (capeInfoField != null && capeInfo != null) capeInfoField.set(capeInfo, location);
        } catch (Throwable ignored) {
        }
    }

    private void restoreCape() {
        try {
            if (capeInfoField != null && capeInfo != null) {
                capeInfoField.set(capeInfo, capeOriginalLocation);
            }
        } catch (Throwable ignored) {
        }
        capeInfo = null;
        capeInfoField = null;
        capeOriginalLocation = null;
        capeActiveLocation = null;
        capeActiveUrl = null;
    }

    private Object capePlayerInfo(Object player) {
        try {
            String method = names.methodName("net/minecraft/client/entity/AbstractClientPlayer",
                    "getPlayerInfo", "()Lnet/minecraft/client/network/NetworkPlayerInfo;");
            if (method != null) {
                Method m = findMethod(player.getClass(), method, new Class<?>[0]);
                if (m != null) {
                    Object info = m.invoke(player);
                    if (info != null) return info;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            String fieldName = names.fieldName("net/minecraft/client/entity/AbstractClientPlayer", "playerInfo");
            Field field = fieldName == null ? null : findField(player.getClass(), fieldName);
            return field == null ? null : field.get(player);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Object createCapeResourceLocation(String url) {
        try {
            Class<?> type = runtimeClass("net/minecraft/util/ResourceLocation");
            if (type == null) return null;
            Constructor<?> ctor = type.getConstructor(String.class, String.class);
            ctor.setAccessible(true);
            String hash = Integer.toHexString(url.hashCode()) + "_"
                    + Integer.toHexString((url + "#" + url.length()).hashCode());
            return ctor.newInstance("aac", "cape_" + hash);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static final class CapeDownload {
        volatile BufferedImage image;
        volatile boolean failed;
    }

    private Object loadCapeTexture(String url, int tint) {
        try {
            if (capeFailedUrls.contains(url)) return null;
            CapeDownload download = capeDownloads.get(url);
            if (download == null && capeTint.original(url) != null) {
                download = new CapeDownload();
                download.image = capeTint.original(url);
            }
            if (download == null) {
                download = new CapeDownload();
                capeDownloads.put(url, download);
                final String targetUrl = url;
                final CapeDownload task = download;
                Thread thread = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        downloadCapeImage(targetUrl, task);
                    }
                }, "AAC-Cape-Download");
                thread.setDaemon(true);
                thread.start();
                return null;
            }
            if (download.failed) {
                capeDownloads.remove(url);
                capeFailedUrls.add(url);
                return null;
            }
            BufferedImage image = download.image;
            if (image == null) return null;
            Object resource = createCapeResourceLocation(url);
            if (resource == null) return null;
            Method getManager = mcMethod("getTextureManager",
                    "()Lnet/minecraft/client/renderer/texture/TextureManager;");
            if (getManager == null) return null;
            Object manager = getManager.invoke(minecraft);
            if (manager == null) return null;
            Class<?> textureClass = runtimeClass("net/minecraft/client/renderer/texture/DynamicTexture");
            if (textureClass == null) return null;
            Constructor<?> ctor = textureClass.getConstructor(BufferedImage.class);
            ctor.setAccessible(true);
            Object texture = ctor.newInstance(CapeTint.apply(image, tint));
            String desc = "(Lnet/minecraft/util/ResourceLocation;"
                    + "Lnet/minecraft/client/renderer/texture/ITextureObject;)Z";
            String loadName = names.methodName("net/minecraft/client/renderer/texture/TextureManager",
                    "loadTexture", desc);
            Class<?>[] params = paramTypes(desc);
            if (loadName == null || params == null) return null;
            Method load = findMethod(manager.getClass(), loadName, params);
            if (load == null) return null;
            Object ok = load.invoke(manager, resource, texture);
            if (!Boolean.TRUE.equals(ok)) {
                capeDownloads.remove(url);
                capeFailedUrls.add(url);
                return null;
            }
            capeDownloads.remove(url);
            capeTint.uploaded(url, image, tint);
            return resource;
        } catch (Throwable ignored) {
            capeDownloads.remove(url);
            capeFailedUrls.add(url);
            return null;
        }
    }

    private static void downloadCapeImage(String url, CapeDownload task) {
        HttpURLConnection connection = null;
        InputStream stream = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");
            connection.setInstanceFollowRedirects(true);
            if (connection.getResponseCode() / 100 != 2) {
                task.failed = true;
                return;
            }
            stream = connection.getInputStream();
            BufferedImage image = ImageIO.read(stream);
            if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0
                    || image.getWidth() > 1024 || image.getHeight() > 1024) {
                task.failed = true;
                return;
            }
            task.image = image;
        } catch (Throwable ignored) {
            task.failed = true;
        } finally {
            try {
                if (stream != null) stream.close();
            } catch (Throwable ignored) {
            }
            if (connection != null) connection.disconnect();
        }
    }

    @Override
    public void onRenderEntity(Object entity) {
        if (entity == null) return;
        if (entity == player()) updateCape();
        applyClearWaterTint();
        collectEntity(entity);
        if (chamsFailed.get()) return;
        ChamsPass pass = chamsPass.get();
        try {
            ChamsModule module = enabled(RootState.get().modules().get("chams"), ChamsModule.class);
            if (module != null) {
                if (!chamsPlayerBound && names != null) {
                    chamsPlayer = runtimeClass(PLAYER);
                    chamsPlayerBound = true;
                }
                boolean isPlayer = chamsPlayer != null && chamsPlayer.isInstance(entity);
                boolean self = entity == player();
                boolean passes = module.renderVisiblePass() || module.renderHiddenPass();
                if (!passes || !module.shouldRender(isPlayer, entityInvisible(entity), self,
                        targetDistance(entity))) {
                    module = null;
                }
            }
            int hitColor = -1;
            if (!chamsPlayerBound && names != null) {
                chamsPlayer = runtimeClass(PLAYER);
                chamsPlayerBound = true;
            }
            boolean entityIsPlayer = chamsPlayer != null && chamsPlayer.isInstance(entity);
            HitColorModule hit = enabled(RootState.get().modules().get("hit_color"), HitColorModule.class);
            if (hit != null && hit.shouldApply(entityIsPlayer)) {
                int hurt = 0;
                String hf = names.fieldName(LIVING, "hurtTime");
                Field hurtField = hf == null ? null : findField(entity.getClass(), hf);
                if (hurtField != null) {
                    try {
                        hurt = hurtField.getInt(entity);
                    } catch (Throwable ignored) { }
                }
                hitColor = hit.colorFor(hurt > 0, hurt);
            }
            if (pass == null) {
                if (module == null && hitColor < 0) return;
                Class<?> gl = Class.forName("org.lwjgl.opengl.GL11", false, loader);
                pass = new ChamsPass(gl, this);
                chamsPass.set(pass);
            }
            pass.enter(entity, module, hitColor);
        } catch (Throwable failure) {
            disableChams(failure);
            finishChams();
        }
    }

    private void collectEntity(Object entity) {
        synchronized (renderedEntities) {
            int size = renderedEntities.size();
            if (size >= MAX_RENDERED_ENTITIES) return;
            for (int i = 0; i < size; i++) {
                if (renderedEntities.get(i) == entity) return;
            }
            renderedEntities.add(entity);
        }
    }

    private final ThreadLocal<ChamsPass> chamsPass = new ThreadLocal<>();
    private final AtomicBoolean chamsFailed = new AtomicBoolean();
    private Class<?> chamsPlayer;
    private boolean chamsPlayerBound;

    private void disableChams(Throwable failure) {
        if (chamsFailed.compareAndSet(false, true)) {
            Throwable cause = failure instanceof java.lang.reflect.InvocationTargetException
                    ? failure.getCause() : failure;
            AacLog.warn("Chams disabled for this bridge: " + cause);
        }
    }

    @Override
    public void onRenderEntityReturn(Object entity) {
        ChamsPass pass = chamsPass.get();
        if (entity == null || pass == null) return;
        try {
            pass.exit(entity);
        } catch (Throwable failure) {
            disableChams(failure);
            finishChams();
        }
    }

    // BEFORE_RETURN misses exceptional exits. Unwind on the same thread before HUD or tick.
    private void finishChams() {
        ChamsPass pass = chamsPass.get();
        if (pass == null) return;
        pass.overflow = 0;
        while (pass.depth > 0) {
            try {
                pass.pop();
            } catch (Throwable failure) {
                disableChams(failure);
            }
        }
    }

    /** Single visible pass. Depth testing, depth writes and blending are left to the game. */
    static final class ChamsPass {
        private static final int CURRENT_COLOR = 0x0B00, TEXTURE_2D = 0x0DE1, POLYGON_MODE = 0x0B40,
                LINE_WIDTH = 0x0B21;
        private static final int FRONT = 0x0404, BACK = 0x0405, BOTH = 0x0408, LINE = 0x1B01, FILL = 0x1B02;
        private static final String STATE = "net/minecraft/client/renderer/GlStateManager";
        private final Method getFloat, getInteger, isEnabled, enable, disable, color, polygon, lineWidth;
        private final Method cachedColor, cachedEnable, cachedDisable;
        private final Frame[] frames = new Frame[16];
        private int depth, overflow;

        private static final class Frame {
            Object entity;
            boolean saved, textured, lineWidthSaved;
            float savedLineWidth = 1.0f;
            // LWJGL 2 requires space for 16 values even for the 4- and 2-value queries.
            final FloatBuffer rgba = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder()).asFloatBuffer();
            final FloatBuffer widthBuf = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder()).asFloatBuffer();
            final IntBuffer modes = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder()).asIntBuffer();
        }

        ChamsPass(Class<?> gl, VanillaBridge bridge) throws NoSuchMethodException {
            getFloat = gl.getMethod("glGetFloat", int.class, FloatBuffer.class);
            getInteger = gl.getMethod("glGetInteger", int.class, IntBuffer.class);
            isEnabled = gl.getMethod("glIsEnabled", int.class);
            enable = gl.getMethod("glEnable", int.class);
            disable = gl.getMethod("glDisable", int.class);
            color = gl.getMethod("glColor4f", float.class, float.class, float.class, float.class);
            polygon = gl.getMethod("glPolygonMode", int.class, int.class);
            lineWidth = gl.getMethod("glLineWidth", float.class);
            cachedColor = bridge.mappedMethod(STATE, "color", "(FFFF)V");
            cachedEnable = bridge.mappedMethod(STATE, "enableTexture2D", "()V");
            cachedDisable = bridge.mappedMethod(STATE, "disableTexture2D", "()V");
        }

        void enter(Object entity, ChamsModule module, int hitColor) throws ReflectiveOperationException {
            if (depth == 0 && module == null && hitColor < 0) return;
            if (depth == frames.length) {
                overflow++;
                return;
            }
            Frame frame = frames[depth];
            if (frame == null) frames[depth] = frame = new Frame();
            depth++;
            frame.entity = entity;
            frame.saved = false;
            frame.lineWidthSaved = false;
            // Even a skipped nested call may render the very same object.
            if (module == null && hitColor < 0) return;
            if (module != null && !module.fill() && !module.outline()) return;
            getFloat.invoke(null, CURRENT_COLOR, frame.rgba);
            getInteger.invoke(null, POLYGON_MODE, frame.modes);
            frame.textured = (boolean) isEnabled.invoke(null, TEXTURE_2D);
            frame.saved = true;
            boolean textured = true;
            int argb;
            if (module != null) {
                ChamsModel.RenderType type = module.renderType();
                argb = module.renderVisiblePass() ? module.visibleColor() : module.hiddenColor();
                textured = ChamsModel.useTexture(type);
                boolean outlineMode = type == ChamsModel.RenderType.WIREFRAME || module.outline()
                        || !module.fill();
                if (outlineMode) {
                    frame.widthBuf.clear();
                    getFloat.invoke(null, LINE_WIDTH, frame.widthBuf);
                    frame.savedLineWidth = frame.widthBuf.get(0);
                    frame.lineWidthSaved = true;
                    float width = module.outlineWidth();
                    if (width > 0.0f) lineWidth.invoke(null, Float.valueOf(width));
                }
                polygon.invoke(null, BOTH, outlineMode ? LINE : FILL);
            } else {
                argb = hitColor;
                polygon.invoke(null, BOTH, FILL);
            }
            (textured ? enable : disable).invoke(null, TEXTURE_2D);
            color.invoke(null, (argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f,
                    (argb & 255) / 255f, (argb >>> 24) / 255f);
        }

        void exit(Object entity) throws ReflectiveOperationException {
            if (overflow > 0) {
                overflow--;
                return;
            }
            int index = depth - 1;
            while (index >= 0 && frames[index].entity != entity) index--;
            if (index < 0) return;
            while (depth > index) pop();
        }

        private void pop() throws ReflectiveOperationException {
            Frame frame = frames[--depth];
            frame.entity = null;
            if (!frame.saved) return;
            // Restore each part independently, including after a partially failed entry.
            try {
                polygon.invoke(null, FRONT, frame.modes.get(0));
                polygon.invoke(null, BACK, frame.modes.get(1));
            } finally {
                try {
                    (frame.textured ? enable : disable).invoke(null, TEXTURE_2D);
                    Method cached = frame.textured ? cachedEnable : cachedDisable;
                    if (cached != null) cached.invoke(null);
                } finally {
                    FloatBuffer c = frame.rgba;
                    color.invoke(null, c.get(0), c.get(1), c.get(2), c.get(3));
                    // The renderer may have changed Minecraft's cached values inside this pass.
                    if (cachedColor != null) cachedColor.invoke(null, c.get(0), c.get(1), c.get(2), c.get(3));
                    if (frame.lineWidthSaved) {
                        lineWidth.invoke(null, Float.valueOf(frame.savedLineWidth));
                    }
                }
            }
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
        finishChams();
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
        fPrevPosX = pf(ENTITY, "prevPosX");
        fPrevPosY = pf(ENTITY, "prevPosY");
        fPrevPosZ = pf(ENTITY, "prevPosZ");
        fPrevRotationYaw = pf(ENTITY, "prevRotationYaw");
        fPrevRotationPitch = pf(ENTITY, "prevRotationPitch");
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
        fServerSprintState = pf("net/minecraft/client/entity/EntityPlayerSP", "serverSprintState");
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
            kbLeft = gsField(gs, "keyBindLeft");
            kbRight = gsField(gs, "keyBindRight");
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
            FreeCamModule freeCam = enabled(RootState.get().modules().get("freecam"), FreeCamModule.class);
            if (freeCam != null && freeCam.isActive() && !freeCam.allowInteract()) return;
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
                FastBreakModule mine = enabled(RootState.get().modules().get("fastbreak"), FastBreakModule.class);
                if (mine != null && mine.onlyWhileHolding()) {
                    String held = heldRawItemName();
                    if (held == null || !matchesFilter(mine.toolFilter(), held)) mine = null;
                }
                if (mine != null && !mine.blockFilter().trim().isEmpty()) {
                    String blockId = inventoryActions().targetBlockId();
                    if (!matchesFilter(mine.blockFilter(), blockId)) mine = null;
                }
                boolean mining = target == null && mine != null && blockClick(false);
                if (mining && !mine.canMine(this)) return;
                NoClickDelayModule delay = enabled(RootState.get().modules().get("no_click_delay"),
                        NoClickDelayModule.class);
                if (delay != null && (!delay.shouldApply(attackKeyDown(),
                        forwardKeyDown() || isSprinting()) || !delay.shouldApplyFor(mining, false))) {
                    delay = null;
                }
                long now = 0L;
                if (delay != null) {
                    if (!gameplayFocused()) return;
                    now = nanoClock.getAsLong();
                    if (!delay.canClick(now)) return;
                }
                if (target == null) applyAutoTool(true);
                // Clear vanilla's counter only after all click gates have passed.
                if (fLeftClickCounter != null) fLeftClickCounter.setInt(minecraft, 0);
                mClickMouse.invoke(minecraft);
                lastLeftClickTick = tickCount();
                if (delay != null) delay.onClick(now);
                if (mining) mine.onMine(this);
                RootState.get().modules().dispatchAttack(this);
                applySprintReset();
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void rightClick() {
        try {
            FreeCamModule freeCam = enabled(RootState.get().modules().get("freecam"), FreeCamModule.class);
            if (freeCam != null && freeCam.isActive()
                    && (!freeCam.allowInteract() || !freeCam.allowPlacing())) return;
            if (mRightClickMouse != null) {
                FastPlaceModule place = enabled(RootState.get().modules().get("fast_place"), FastPlaceModule.class);
                boolean placing = place != null && blockClick(true);
                if (placing && !place.canPlace(this)) return;
                if (fRightClickDelayTimer != null) fRightClickDelayTimer.setInt(minecraft, 0);
                mRightClickMouse.invoke(minecraft);
                lastRightClickTick = tickCount();
                if (placing) place.onUse(this);
            }
        } catch (Throwable failure) {
            warnInventoryOnce("rightClickMouse", failure);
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

    private boolean pingBound;
    private Method mPingInfo, mPingValue;

    private void ensurePingBound() {
        if (pingBound || names == null) return;
        pingBound = true;
        try {
            if (playerClass == null) return;
            String info = names.methodName("net/minecraft/client/entity/AbstractClientPlayer",
                    "getPlayerInfo", "()Lnet/minecraft/client/network/NetworkPlayerInfo;");
            mPingInfo = info == null ? null : findMethod(playerClass, info, new Class<?>[0]);
            Class<?> infoType = runtimeClass("net/minecraft/client/network/NetworkPlayerInfo");
            String ping = names.methodName("net/minecraft/client/network/NetworkPlayerInfo",
                    "getResponseTime", "()I");
            if (infoType != null && ping != null) {
                mPingValue = findMethod(infoType, ping, new Class<?>[0]);
            }
        } catch (Throwable ignored) {
            mPingInfo = null;
            mPingValue = null;
        }
    }

    @Override
    public int ping() {
        try {
            Object p = player();
            if (p == null) return -1;
            ensurePlayer(p);
            ensurePingBound();
            if (mPingInfo == null || mPingValue == null) return -1;
            Object info = mPingInfo.invoke(p);
            if (info == null) return -1;
            Object value = mPingValue.invoke(info);
            if (!(value instanceof Number)) return -1;
            int ping = ((Number) value).intValue();
            return ping >= 0 ? ping : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }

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
            AntiDebuffModule anti = inWorld()
                    ? enabled(RootState.get().modules().get("anti_debuff"), AntiDebuffModule.class) : null;
            for (Object o : ((java.util.Map<?, ?>) map).values()) {
                if (o == null) continue;
                int id = (int) getDouble(findField(o.getClass(), names.fieldName("net/minecraft/potion/PotionEffect", "potionID")), o);
                int amp = (int) getDouble(findField(o.getClass(), names.fieldName("net/minecraft/potion/PotionEffect", "amplifier")), o);
                int dur = (int) getDouble(findField(o.getClass(), names.fieldName("net/minecraft/potion/PotionEffect", "duration")), o);
                boolean ambient = getBool(findField(o.getClass(), names.fieldName("net/minecraft/potion/PotionEffect", "isAmbient")), o);
                String name = potionName(id);
                // Only filter our text HUD. TINT needs per-effect color support in the renderer.
                if (anti != null && "HIDE".equals(anti.setting("mode").asModeName())
                        && anti.shouldHide(name, !negativeEffect(id))) continue;
                model.set(new dev.aac.core.modules.hud.PotionStatusModel.Effect(
                        name, amp, dur, ambient, potionColor(id)));
            }
        } catch (Throwable t) {
            AacLog.warn("potion hud read failed: " + t);
        }
    }

    // Negative 1.8.9 effects. Preserve unfamiliar/modded effects and never change the player's map.
    private static boolean negativeEffect(int id) {
        return debuffName(id) != null || id == 4 || id == 9 || id == 15 || id == 17;
    }

    private int potionColor(int id) {
        try {
            Field types = findField(runtimeClass("net/minecraft/potion/Potion"),
                    names.fieldName("net/minecraft/potion/Potion", "potionTypes"));
            Object arr = types == null ? null : types.get(null);
            if (arr != null && arr.getClass().isArray() && id >= 0 && id < java.lang.reflect.Array.getLength(arr)) {
                Object potion = java.lang.reflect.Array.get(arr, id);
                if (potion != null) {
                    Method liquid = findMethod(potion.getClass(),
                            names.methodName("net/minecraft/potion/Potion", "getLiquidColor", "()I"),
                            new Class<?>[0]);
                    if (liquid != null) {
                        Object value = liquid.invoke(potion);
                        if (value instanceof Number) {
                            return 0xFF000000 | (((Number) value).intValue() & 0xFFFFFF);
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return 0;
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
    public double targetDistance() {
        Object target = crosshairEntity();
        return target == null ? -1 : targetDistance(target);
    }

    @Override
    public double targetYaw() {
        Object target = crosshairEntity();
        if (target == null) return Double.NaN;
        double dx = getDouble(findField(target.getClass(), names.fieldName(ENTITY, "posX")), target) - eyeX();
        double dz = getDouble(findField(target.getClass(), names.fieldName(ENTITY, "posZ")), target) - eyeZ();
        return RenderFacts.yawTo(dx, dz);
    }

    @Override
    public boolean hasTarget() {
        return crosshairEntity() != null;
    }

    @Override
    public boolean targetIsPlayer() {
        Object e = crosshairEntity();
        Class<?> playerType = runtimeClass(PLAYER);
        return e != null && playerType != null && playerType.isInstance(e);
    }

    @Override
    public boolean targetIsLiving() {
        Object e = crosshairEntity();
        Class<?> living = runtimeClass(LIVING);
        return e != null && living != null && living.isInstance(e);
    }

    @Override
    public int targetHurtTime() {
        Object e = crosshairEntity();
        if (e == null) return 0;
        try {
            Field hurt = findField(e.getClass(), names.fieldName(LIVING, "hurtTime"));
            return hurt == null ? 0 : hurt.getInt(e);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    @Override
    public double targetDistanceSq() {
        Object e = crosshairEntity();
        if (e == null) return 0.0;
        double d = targetDistance(e);
        return d > 0.0 ? d * d : 0.0;
    }

    @Override
    public boolean targetFacingPlayer(float fov) {
        Object e = crosshairEntity();
        Object self = player();
        if (e == null || self == null) return true;
        try {
            Class<?> ec = e.getClass();
            double ex = getDouble(findField(ec, names.fieldName(ENTITY, "posX")), e);
            double ez = getDouble(findField(ec, names.fieldName(ENTITY, "posZ")), e);
            double toward = RenderFacts.yawTo(getDouble(fPosX, self) - ex, getDouble(fPosZ, self) - ez);
            if (Double.isNaN(toward)) return true;
            double delta = toward - getFloat(findField(ec, names.fieldName(ENTITY, "rotationYaw")), e);
            delta = ((delta % 360.0) + 540.0) % 360.0 - 180.0;
            return Math.abs(delta) <= fov;
        } catch (Throwable ignored) {
            return true;
        }
    }

    // Keep the extra observations local to this HUD snapshot. Missing members are
    // unknown, so they must not look like zero ticks, missing armor or missing ping.
    static final class EspPlayer {
        final EspTarget target;
        UUID uuid;
        int ticks = Integer.MAX_VALUE;
        boolean armor = true;
        boolean ping = true;
        boolean onGround = true;

        EspPlayer(EspTarget target) {
            this.target = target;
        }
    }

    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    private static final class BotMembers {
        final Field ticks, ground;
        final Method uuid, armor, info, responseTime;

        BotMembers(Class<?> type, NameResolver names) {
            ticks = findField(type, names.fieldName(ENTITY, "ticksExisted"));
            ground = findField(type, names.fieldName(ENTITY, "onGround"));
            uuid = findMethod(type, names.methodName(ENTITY, "getUniqueID", "()Ljava/util/UUID;"), new Class<?>[0]);
            armor = findMethod(type, names.methodName(LIVING, "getTotalArmorValue", "()I"), new Class<?>[0]);
            info = findMethod(type, names.methodName("net/minecraft/client/entity/AbstractClientPlayer",
                    "getPlayerInfo", "()Lnet/minecraft/client/network/NetworkPlayerInfo;"), new Class<?>[0]);
            responseTime = info == null ? null : findMethod(info.getReturnType(),
                    names.methodName("net/minecraft/client/network/NetworkPlayerInfo", "getResponseTime", "()I"),
                    new Class<?>[0]);
        }

        void observe(Object entity, EspPlayer player, String mode) {
            try {
                if (ticks != null) player.ticks = ticks.getInt(entity);
            } catch (Throwable ignored) { }
            if ("CUSTOM".equals(mode)) {
                try {
                    if (ground != null) player.onGround = ground.getBoolean(entity);
                } catch (Throwable ignored) { }
                return;
            }
            try {
                if (info != null) {
                    Object entry = info.invoke(entity);
                    player.ping = entry != null && (responseTime == null
                            || ((Number) responseTime.invoke(entry)).intValue() >= 0);
                }
            } catch (Throwable ignored) { }
            if (!"HYPIXEL_2".equals(mode)) return;
            try {
                if (uuid != null) player.uuid = (UUID) uuid.invoke(entity);
            } catch (Throwable ignored) { }
            try {
                if (armor != null) player.armor = ((Number) armor.invoke(entity)).intValue() > 0;
            } catch (Throwable ignored) { }
        }
    }

    private final ClassValue<BotMembers> botMembers = new ClassValue<BotMembers>() {
        @Override protected BotMembers computeValue(Class<?> type) {
            return new BotMembers(type, names);
        }
    };

    static List<EspTarget> filterBotTargets(AntiBotModule module, GameApi game, List<EspPlayer> players) {
        List<EspTarget> out = new ArrayList<>();
        if (players == null || players.isEmpty()) return out;
        // Compare the complete snapshot before filtering so both sides of a duplicate see it.
        Map<String, UUID> ids = new LinkedHashMap<>();
        Set<String> duplicates = new HashSet<>();
        for (EspPlayer p : players) {
            if (p == null || p.uuid == null || p.target == null || !p.target.player || p.target.name == null) continue;
            UUID first = ids.putIfAbsent(p.target.name, p.uuid);
            if (first != null && !first.equals(p.uuid)) duplicates.add(p.target.name);
        }
        for (EspPlayer p : players) {
            if (p == null || p.target == null) continue;
            EspTarget target = p.target;
            if (module != null && target.player && !target.self) {
                boolean duplicate = p.uuid != null && duplicates.contains(target.name);
                boolean valid = target.name == null || PLAYER_NAME.matcher(target.name).matches();
                // CUSTOM only_ground rejects a false movement fact.
                AntiBotModule.Candidate candidate = new AntiBotModule.Candidate(target.name, valid,
                        p.ticks, p.armor, p.ping, duplicate, p.onGround);
                try {
                    if (module.isBot(candidate, game)) continue;
                } catch (Throwable ignored) { }
            }
            out.add(target);
        }
        return out;
    }

    private final class RenderMembers {
        final Field x, y, z, width, height;
        final Method health, maxHealth, name, armor, held, display;

        RenderMembers(Class<?> type) {
            x = findField(type, names.fieldName(ENTITY, "posX"));
            y = findField(type, names.fieldName(ENTITY, "posY"));
            z = findField(type, names.fieldName(ENTITY, "posZ"));
            width = findField(type, names.fieldName(ENTITY, "width"));
            height = findField(type, names.fieldName(ENTITY, "height"));
            health = getter(type, LIVING, "getHealth", "()F");
            maxHealth = getter(type, LIVING, "getMaxHealth", "()F");
            name = getter(type, ENTITY, "getName", "()Ljava/lang/String;");
            armor = getter(type, LIVING, "getTotalArmorValue", "()I");
            held = getter(type, LIVING, "getHeldItem", "()Lnet/minecraft/item/ItemStack;");
            display = held == null ? null : getter(held.getReturnType(), STACK,
                    "getDisplayName", "()Ljava/lang/String;");
        }

        private Method getter(Class<?> type, String owner, String key, String descriptor) {
            return findMethod(type, names.methodName(owner, key, descriptor), new Class<?>[0]);
        }
    }

    private final ClassValue<RenderMembers> renderMembers = new ClassValue<RenderMembers>() {
        @Override protected RenderMembers computeValue(Class<?> type) {
            return new RenderMembers(type);
        }
    };

    @Override
    public List<EspTarget> espTargets() {
        return espTargets(RenderRequest.BASIC);
    }

    @Override
    public List<EspTarget> espTargets(RenderRequest request) {
        List<EspTarget> out = new ArrayList<>();
        AntiBotModule antiBot = null;
        List<EspPlayer> players = null;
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
            antiBot = enabled(RootState.get().modules().get("anti_bot"), AntiBotModule.class);
            String mode = antiBot == null ? null : antiBot.setting("mode").asModeName();
            if (antiBot != null) players = new ArrayList<>();
            boolean detached = cameraMode == CAMERA_FREECAM || cameraMode == CAMERA_REARVIEW;
            Object viewer = detached ? cameraEntity : self;
            double px = detached ? viewCamX : playerX();
            double py = detached ? viewCamY : playerY();
            double pz = detached ? viewCamZ : playerZ();
            ensureCameraBound();
            for (Object e : (Iterable<?>) raw) {
                boolean local = e == self;
                if (e == null || e == cameraEntity || (local && !(request.self && detached))) continue;
                Class<?> ec = e.getClass();
                RenderMembers r = renderMembers.get(ec);
                double x = getDouble(r.x, e), y = getDouble(r.y, e), z = getDouble(r.z, e);
                double wd = getDouble(r.width, e), ht = getDouble(r.height, e);
                double dist = Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz));
                boolean gear = !local && dist <= request.gearRange;
                int armor = gear && request.armor ? (int) RenderFacts.number(r.armor, e, -1) : -1;
                String item = gear && request.item ? invokeString(r.display, RenderFacts.read(r.held, e)) : null;
                boolean seen = !request.checkSight(dist) || RenderFacts.visible(mEntityCanSee, viewer, e);
                EspTarget target = EspTarget.living(x, y, z, wd > 0 ? wd : 0.6, ht > 0 ? ht : 1.8,
                        invokeString(r.name, e), RenderFacts.number(r.health, e, -1),
                        RenderFacts.number(r.maxHealth, e, 20), true, dist, seen,
                        entityInvisible(e), local, armor, item);
                if (players == null) {
                    out.add(target);
                } else {
                    EspPlayer player = new EspPlayer(target);
                    players.add(player);
                    try {
                        botMembers.get(ec).observe(e, player, mode);
                    } catch (Throwable ignored) { }
                }
            }
        } catch (Throwable ignored) {
            // A changing world can interrupt iteration. Still filter the snapshots already collected.
        }
        return players == null ? out : filterBotTargets(antiBot, this, players);
    }

    @Override
    public List<EspTarget> itemTargets() {
        return itemTargets(false);
    }

    @Override
    public List<EspTarget> itemTargets(boolean checkVisibility) {
        try {
            Object w = world();
            if (w == null) return new ArrayList<>();
            if (fLoadedEntities == null) {
                String field = names.fieldName(WORLD, "loadedEntityList");
                fLoadedEntities = field == null ? null : findField(w.getClass(), field);
            }
            Object raw = fLoadedEntities == null ? null : fLoadedEntities.get(w);
            if (checkVisibility) ensureCameraBound();
            Object viewer = checkVisibility ? (cameraMode == CAMERA_NONE ? player() : cameraEntity) : null;
            return itemTargetsFrom(raw, names,
                    checkVisibility ? entity -> RenderFacts.visible(mEntityCanSee, viewer, entity) : null);
        } catch (Throwable ignored) {
            return new ArrayList<>();
        }
    }

    @Override
    public List<EspTarget> storageTargets() {
        try {
            Object w = world();
            if (w == null) return new ArrayList<>();
            if (fLoadedTileEntities == null) {
                String field = names.fieldName(WORLD, "loadedTileEntityList");
                fLoadedTileEntities = field == null ? null : findField(w.getClass(), field);
            }
            Object raw = fLoadedTileEntities == null ? null : fLoadedTileEntities.get(w);
            return storageTargetsFrom(raw, names);
        } catch (Throwable ignored) {
            return new ArrayList<>();
        }
    }

    @Override
    public List<EspTarget> projectileTargets() {
        return projectileTargets(false);
    }

    @Override
    public List<EspTarget> projectileTargets(boolean checkVisibility) {
        try {
            Object w = world();
            if (w == null) return new ArrayList<>();
            if (fLoadedEntities == null) {
                String field = names.fieldName(WORLD, "loadedEntityList");
                fLoadedEntities = field == null ? null : findField(w.getClass(), field);
            }
            Object raw = fLoadedEntities == null ? null : fLoadedEntities.get(w);
            if (checkVisibility) ensureCameraBound();
            Object viewer = checkVisibility ? (cameraMode == CAMERA_NONE ? player() : cameraEntity) : null;
            return projectileTargetsFrom(raw, names, eyeX(), eyeY(), eyeZ(),
                    checkVisibility ? entity -> RenderFacts.visible(mEntityCanSee, viewer, entity) : null);
        } catch (Throwable ignored) {
            return new ArrayList<>();
        }
    }

    static List<EspTarget> projectileTargetsFrom(Object raw, NameResolver names) {
        return projectileTargetsFrom(raw, names, 0.0, 0.0, 0.0);
    }

    static List<EspTarget> projectileTargetsFrom(Object raw, NameResolver names,
                                                 double eyeX, double eyeY, double eyeZ) {
        return projectileTargetsFrom(raw, names, eyeX, eyeY, eyeZ, null);
    }

    private static List<EspTarget> projectileTargetsFrom(Object raw, NameResolver names,
                                                 double eyeX, double eyeY, double eyeZ,
            java.util.function.Predicate<Object> sight) {
        List<EspTarget> out = new ArrayList<>();
        if (!(raw instanceof Iterable) || names == null) return out;
        try {
            int inspected = 0;
            for (Object entity : (Iterable<?>) raw) {
                if (++inspected > 512) break;
                if (entity == null) continue;
                String label = projectileLabel(entity.getClass(), names);
                if (label == null) continue;
                Class<?> type = entity.getClass();
                double x = reflectedNumber(entity, type, names, ENTITY, "posX");
                double y = reflectedNumber(entity, type, names, ENTITY, "posY");
                double z = reflectedNumber(entity, type, names, ENTITY, "posZ");
                double width = reflectedNumber(entity, type, names, ENTITY, "width");
                double height = reflectedNumber(entity, type, names, ENTITY, "height");
                if (width <= 0.0) width = 0.5;
                if (height <= 0.0) height = 0.5;
                double dx = x - eyeX, dy = y + height * 0.5 - eyeY, dz = z - eyeZ;
                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                out.add(EspTarget.projectile(x, y, z, width, height, label, distance,
                        sight == null || sight.test(entity)));
            }
        } catch (Throwable ignored) {
            return new ArrayList<>();
        }
        return out;
    }

    private static String projectileLabel(Class<?> type, NameResolver names) {
        String fireball = names.className("net/minecraft/entity/projectile/EntityFireball");
        String arrow = names.className("net/minecraft/entity/projectile/EntityArrow");
        String snowball = names.className("net/minecraft/entity/projectile/EntitySnowball");
        String egg = names.className("net/minecraft/entity/projectile/EntityEgg");
        String pearl = names.className("net/minecraft/entity/item/EntityEnderPearl");
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            String runtime = c.getName().replace('.', '/');
            String simple = c.getSimpleName();
            if (runtime.equals(fireball) || simple.endsWith("Fireball")) return "Fireball";
            if (simple.endsWith("Trident")) return "Trident";
            if ((arrow != null && runtime.equals(arrow)) || simple.contains("Arrow")) return "Arrow";
            if ((snowball != null && runtime.equals(snowball)) || simple.contains("Snowball")) return "Snowball";
            if ((egg != null && runtime.equals(egg)) || simple.equals("EntityEgg")) return "Egg";
            if ((pearl != null && runtime.equals(pearl)) || simple.contains("EnderPearl")) return "Ender Pearl";
        }
        return null;
    }

    @Override
    public List<String> scoreboardLines() {
        try {
            ScoreboardModule module = enabled(RootState.get().modules().get("scoreboard"),
                    ScoreboardModule.class);
            if (module == null || !inWorld()) return new ArrayList<>();
            Object w = world();
            return scoreboardLinesFrom(w, names);
        } catch (Throwable ignored) {
            return new ArrayList<>();
        }
    }

    static List<String> scoreboardLinesFrom(Object world, NameResolver names) {
        List<String> out = new ArrayList<>();
        if (world == null || names == null) return out;
        try {
            Method getScoreboard = findMethod(world.getClass(),
                    names.methodName(WORLD, "getScoreboard", "()Lnet/minecraft/scoreboard/Scoreboard;"),
                    new Class<?>[0]);
            Object scoreboard = getScoreboard == null ? null : getScoreboard.invoke(world);
            if (scoreboard == null) return out;
            Method getObjective = findMethod(scoreboard.getClass(),
                    names.methodName("net/minecraft/scoreboard/Scoreboard",
                            "getObjectiveInDisplaySlot", "(I)Lnet/minecraft/scoreboard/ScoreObjective;"),
                    new Class<?>[]{int.class});
            if (getObjective == null) {
                getObjective = findMethod(scoreboard.getClass(), "getObjectiveInDisplaySlot",
                        new Class<?>[]{int.class});
            }
            if (getObjective == null) return out;
            Object objective = getObjective.invoke(scoreboard, Integer.valueOf(1));
            if (objective == null) return out;
            String title = null;
            Method displayName = findMethod(objective.getClass(),
                    names.methodName("net/minecraft/scoreboard/ScoreObjective",
                            "getDisplayName", "()Ljava/lang/String;"), new Class<?>[0]);
            if (displayName != null) {
                Object value = displayName.invoke(objective);
                if (value instanceof String) title = (String) value;
            }
            if (title != null && !title.trim().isEmpty()) out.add(title);
            Class<?> objectiveType = getObjective.getReturnType();
            Method sorted = findMethod(scoreboard.getClass(),
                    names.methodName("net/minecraft/scoreboard/Scoreboard",
                            "getSortedScores", "(Lnet/minecraft/scoreboard/ScoreObjective;)Ljava/util/Collection;"),
                    new Class<?>[]{objectiveType});
            if (sorted == null) {
                sorted = findMethod(scoreboard.getClass(), "getSortedScores",
                        new Class<?>[]{objectiveType});
            }
            if (sorted == null) return out;
            Object raw = sorted.invoke(scoreboard, objective);
            if (!(raw instanceof Iterable)) return out;
            List<ScoreLine> lines = new ArrayList<>();
            Method scoreName = null, scorePoints = null;
            for (Object score : (Iterable<?>) raw) {
                if (score == null) continue;
                if (scoreName == null) {
                    scoreName = findMethod(score.getClass(),
                            names.methodName("net/minecraft/scoreboard/Score",
                                    "getPlayerName", "()Ljava/lang/String;"), new Class<?>[0]);
                    scorePoints = findMethod(score.getClass(),
                            names.methodName("net/minecraft/scoreboard/Score",
                                    "getScorePoints", "()I"), new Class<?>[0]);
                }
                if (scoreName == null) break;
                String name = invokeString(scoreName, score);
                if (name == null) continue;
                int points = 0;
                if (scorePoints != null) {
                    Object value = scorePoints.invoke(score);
                    if (value instanceof Number) points = ((Number) value).intValue();
                }
                lines.add(new ScoreLine(name, points));
            }
            Collections.sort(lines, new java.util.Comparator<ScoreLine>() {
                @Override
                public int compare(ScoreLine left, ScoreLine right) {
                    return Integer.compare(right.points, left.points);
                }
            });
            for (ScoreLine line : lines) {
                out.add(line.name + ": " + line.points);
            }
        } catch (Throwable ignored) {
            return new ArrayList<>();
        }
        return out;
    }

    private static final class ScoreLine {
        final String name;
        final int points;

        ScoreLine(String name, int points) {
            this.name = name;
            this.points = points;
        }
    }

    static List<EspTarget> itemTargetsFrom(Object raw, NameResolver names) {
        return itemTargetsFrom(raw, names, null);
    }

    private static List<EspTarget> itemTargetsFrom(Object raw, NameResolver names,
            java.util.function.Predicate<Object> sight) {
        List<EspTarget> out = new ArrayList<>();
        if (!(raw instanceof Iterable) || names == null) return out;
        try {
            int inspected = 0;
            ItemIds ids = null;
            for (Object entity : (Iterable<?>) raw) {
                if (++inspected > 256) break;
                if (entity == null || !isEntityItem(entity.getClass(), names)) continue;
                Class<?> type = entity.getClass();
                double x = reflectedNumber(entity, type, names, ENTITY, "posX");
                double y = reflectedNumber(entity, type, names, ENTITY, "posY");
                double z = reflectedNumber(entity, type, names, ENTITY, "posZ");
                String label = null;
                Object stack = null;
                try {
                    String method = names.methodName("net/minecraft/entity/item/EntityItem", "getEntityItem",
                            "()Lnet/minecraft/item/ItemStack;");
                    Method getter = findMethod(type, method, new Class<?>[0]);
                    stack = getter == null ? null : getter.invoke(entity);
                    if (stack != null) {
                        String display = names.methodName(STACK, "getDisplayName", "()Ljava/lang/String;");
                        Method displayName = findMethod(stack.getClass(), display, new Class<?>[0]);
                        Object value = displayName == null ? null : displayName.invoke(stack);
                        if (value instanceof String) label = (String) value;
                    }
                } catch (Throwable ignored) { }
                if (label == null || label.trim().isEmpty()) label = "Item";
                if (stack != null && (ids == null || ids.type != stack.getClass())) {
                    ids = new ItemIds(stack.getClass(), names);
                }
                String itemId = ids == null ? "" : ids.itemRegistryId(stack);
                if (itemId.isEmpty()) itemId = dev.aac.core.modules.render.ItemEspModel.key(label);
                int count = RenderFacts.count(ids == null ? null : ids.count, stack);
                if (count == 0) continue;
                out.add(EspTarget.item(x, y, z, label, itemId, count,
                        sight == null || sight.test(entity)));
            }
        } catch (Throwable ignored) {
            return new ArrayList<>();
        }
        return out;
    }

    static List<EspTarget> storageTargetsFrom(Object raw, NameResolver names) {
        List<EspTarget> out = new ArrayList<>();
        if (!(raw instanceof Iterable) || names == null) return out;
        try {
            int inspected = 0;
            for (Object tile : (Iterable<?>) raw) {
                if (++inspected > 256) break;
                if (tile == null) continue;
                String typeName = storageType(tile.getClass(), names);
                if (typeName == null) continue;
                double[] pos = tilePosition(tile, names);
                if (pos == null) continue;
                String blockId = "minecraft:" + typeName.toLowerCase(Locale.ROOT).replace(' ', '_');
                boolean opened = false;
                if ("Chest".equals(typeName) || "Ender Chest".equals(typeName)) {
                    String owner = "net/minecraft/tileentity/TileEntity" + typeName.replace(" ", "");
                    opened = reflectedNumber(tile, tile.getClass(), names, owner, "numPlayersUsing") > 0
                            || reflectedNumber(tile, tile.getClass(), names, owner, "lidAngle") > 0;
                }
                out.add(EspTarget.storage(pos, typeName, blockId, opened));
            }
        } catch (Throwable ignored) {
            return new ArrayList<>();
        }
        return out;
    }

    /** Cache member lookups for a scan, without retaining a world or registry instance. */
    private static final class ItemIds {
        final Class<?> type;
        final NameResolver names;
        final Method getter;
        final Field item, count;
        private Class<?> itemType, registryType;
        private Field registry;
        private Method key;

        ItemIds(Class<?> type, NameResolver names) {
            this.type = type;
            this.names = names;
            getter = findMethod(type, names.methodName(STACK, "getItem", "()Lnet/minecraft/item/Item;"),
                    new Class<?>[0]);
            item = findField(type, names.fieldName(STACK, "item"));
            count = findField(type, names.fieldName(STACK, "stackSize"));
        }

        String itemRegistryId(Object stack) {
            if (stack == null) return "";
            try {
                Object value = null;
                if (getter != null) {
                    try {
                        value = getter.invoke(stack);
                    } catch (ReflectiveOperationException ignored) { }
                }
                if (value == null && item != null) value = item.get(stack);
                if (value == null) return "";
                // Subclasses can hide short obfuscated field names. Prefer the declared Item type.
                Class<?> owner = item != null && item.getType() != Object.class
                        && item.getType().isInstance(value) ? item.getType() : value.getClass();
                if (owner != itemType) {
                    itemType = owner;
                    registry = findField(owner, names.fieldName(ITEM, "itemRegistry"));
                }
                if (registry == null || !Modifier.isStatic(registry.getModifiers())) return "";
                Object table = registry.get(null);
                if (table == null) return "";
                if (table.getClass() != registryType) {
                    registryType = table.getClass();
                    String method = names.methodName("net/minecraft/util/RegistryNamespaced",
                            "getNameForObject", "(Ljava/lang/Object;)Ljava/lang/Object;");
                    key = findMethod(registryType, method, new Class<?>[]{Object.class});
                }
                if (key == null || Modifier.isStatic(key.getModifiers())) return "";
                Object id = key.invoke(table, value);
                return id == null ? "" : dev.aac.core.modules.render.ItemEspModel.key(id.toString());
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                return "";
            }
        }
    }

    private static boolean isEntityItem(Class<?> type, NameResolver names) {
        String mapped = names.className("net/minecraft/entity/item/EntityItem");
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            if (c.getSimpleName().contains("EntityItem") || c.getName().replace('.', '/').equals(mapped)) return true;
        }
        return false;
    }

    private static String storageType(Class<?> type, NameResolver names) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            String name = c.getSimpleName();
            String runtimeName = c.getName().replace('.', '/');
            if (matchesTileClass(runtimeName, name, names, "TileEntityEnderChest")) return "Ender Chest";
            if (matchesTileClass(runtimeName, name, names, "TileEntityChest")) return "Chest";
            if (matchesTileClass(runtimeName, name, names, "TileEntityFurnace")) return "Furnace";
            if (matchesTileClass(runtimeName, name, names, "TileEntityHopper")) return "Hopper";
            if (matchesTileClass(runtimeName, name, names, "TileEntityDispenser")) return "Dispenser";
            if (matchesTileClass(runtimeName, name, names, "TileEntityDropper")) return "Dropper";
            if (matchesTileClass(runtimeName, name, names, "TileEntityBrewingStand")) return "Brewing Stand";
        }
        return null;
    }

    private static boolean matchesTileClass(String runtimeName, String simpleName,
                                            NameResolver names, String mcpSimpleName) {
        if (simpleName.contains(mcpSimpleName)) return true;
        String owner = "net/minecraft/tileentity/" + mcpSimpleName;
        String mapped = names.className(owner);
        return mapped != null && runtimeName.equals(mapped);
    }

    private static double[] tilePosition(Object tile, NameResolver names) {
        try {
            Class<?> type = tile.getClass();
            String posName = names.fieldName("net/minecraft/tileentity/TileEntity", "pos");
            Field posField = posName == null ? null : findField(type, posName);
            Object pos = posField == null ? null : posField.get(tile);
            if (pos != null) {
                String owner = "net/minecraft/util/Vec3i";
                Method mx = findMethod(pos.getClass(), names.methodName(owner, "getX", "()I"), new Class<?>[0]);
                Method my = findMethod(pos.getClass(), names.methodName(owner, "getY", "()I"), new Class<?>[0]);
                Method mz = findMethod(pos.getClass(), names.methodName(owner, "getZ", "()I"), new Class<?>[0]);
                if (mx != null && my != null && mz != null) {
                    return new double[]{((Number) mx.invoke(pos)).doubleValue(),
                            ((Number) my.invoke(pos)).doubleValue(), ((Number) mz.invoke(pos)).doubleValue()};
                }
            }
            Field fx = findField(type, names.fieldName("net/minecraft/tileentity/TileEntity", "xCoord"));
            Field fy = findField(type, names.fieldName("net/minecraft/tileentity/TileEntity", "yCoord"));
            Field fz = findField(type, names.fieldName("net/minecraft/tileentity/TileEntity", "zCoord"));
            if (fx == null) fx = findField(type, "xCoord");
            if (fy == null) fy = findField(type, "yCoord");
            if (fz == null) fz = findField(type, "zCoord");
            if (fx == null || fy == null || fz == null) return null;
            return new double[]{((Number) fx.get(tile)).doubleValue(), ((Number) fy.get(tile)).doubleValue(),
                    ((Number) fz.get(tile)).doubleValue()};
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static double reflectedNumber(Object target, Class<?> type, NameResolver names,
                                          String owner, String fieldName) {
        try {
            Field field = findField(type, names.fieldName(owner, fieldName));
            return field == null ? 0.0 : ((Number) field.get(target)).doubleValue();
        } catch (Throwable ignored) { return 0.0; }
    }

    @Override
    public double eyeX() { return cameraMode != CAMERA_NONE ? viewCamX : playerX(); }

    @Override
    public double eyeY() {
        if (cameraMode != CAMERA_NONE) return viewCamY;
        Object p = player();
        return playerY() + (p == null ? 1.62 : eyeHeight(p));
    }

    @Override
    public double eyeZ() { return cameraMode != CAMERA_NONE ? viewCamZ : playerZ(); }

    @Override
    public float cameraYaw() { return cameraMode != CAMERA_NONE ? viewCamYaw : yaw(); }

    @Override
    public float cameraPitch() { return cameraMode != CAMERA_NONE ? viewCamPitch : pitch(); }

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
                + " hurt=" + (fHurtTime != null) + " chat=" + (ctChatText != null)
                + packets.describe() + " blinkPending=" + blinkPending + " blinkDue=" + blinkDue
                + " lagDecisions=" + lagDecisions + " lastLagMillis=" + lastLagMillis
                + " delayedPackets=" + delayed.size();
    }
}
