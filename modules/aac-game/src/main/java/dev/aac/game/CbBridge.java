package dev.aac.game;

import javax.imageio.ImageIO;
import java.net.URL;
import java.net.HttpURLConnection;
import java.io.InputStream;
import java.awt.image.BufferedImage;
import dev.aac.core.modules.hud.CapeModel;
import dev.aac.core.modules.CapeModule;
import dev.aac.api.Environment;
import dev.aac.api.Namespace;
import dev.aac.core.AacLog;
import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;
import dev.aac.core.human.StrafeMath;
import dev.aac.core.modules.AimAssistModule;
import dev.aac.core.modules.AntiDebuffModule;
import dev.aac.core.modules.AntiAfkModule;
import dev.aac.core.modules.AntiBotModule;
import dev.aac.core.modules.AntiFireballModule;
import dev.aac.core.modules.AutoReconnectModule;
import dev.aac.core.modules.AutoRespawnModule;
import dev.aac.core.modules.AntiVoidModule;
import dev.aac.core.modules.ArmorSwitchModule;
import dev.aac.core.modules.AutoArmorModule;
import dev.aac.core.modules.AutoBlockModule;
import dev.aac.core.modules.AutoEatModule;
import dev.aac.core.modules.AutoGapModule;
import dev.aac.core.modules.AutoHealModule;
import dev.aac.core.modules.AutoItemModule;
import dev.aac.core.modules.AutoPearlModule;
import dev.aac.core.modules.AutoToolModule;
import dev.aac.core.modules.AutoWeaponModule;
import dev.aac.core.modules.BacktrackModule;
import dev.aac.core.modules.BlinkModule;
import dev.aac.core.modules.BlockOverlayModule;
import dev.aac.core.modules.ScaffoldModule;
import dev.aac.core.modules.BlockInModule;
import dev.aac.core.modules.BridgeAssistModule;
import dev.aac.core.modules.ChamsModule;
import dev.aac.core.modules.ChatFilterModule;
import dev.aac.core.modules.ChatSpammerModule;
import dev.aac.core.modules.ChestStealerModule;
import dev.aac.core.modules.FakeLagModule;
import dev.aac.core.modules.FastBreakModule;
import dev.aac.core.modules.RearviewModule;
import dev.aac.core.modules.FreeLookModule;
import dev.aac.core.modules.FreeCamModule;
import dev.aac.core.modules.FastPlaceModule;
import dev.aac.core.modules.HitColorModule;
import dev.aac.core.modules.HitSelectModule;
import dev.aac.core.modules.HitboxesModule;
import dev.aac.core.modules.InventoryCleanerModule;
import dev.aac.core.modules.InventoryManagerModule;
import dev.aac.core.modules.ItemEspModule;
import dev.aac.core.modules.JumpResetModule;
import dev.aac.core.modules.LagRangeModule;
import dev.aac.core.modules.MLGModule;
import dev.aac.core.modules.MacrosModule;
import dev.aac.core.modules.NoClickDelayModule;
import dev.aac.core.modules.NoFallModule;
import dev.aac.core.modules.NoHitDelayModule;
import dev.aac.core.modules.NoJumpDelayModule;
import dev.aac.core.modules.NoSlowModule;
import dev.aac.core.modules.PitchLockModule;
import dev.aac.core.modules.ProjectilesModule;
import dev.aac.core.modules.ReachModule;
import dev.aac.core.modules.RefillModule;
import dev.aac.core.modules.RightClickerModule;
import dev.aac.core.modules.SafeWalkModule;
import dev.aac.core.modules.ScoreboardModule;
import dev.aac.core.modules.SilentAuraModule;
import dev.aac.core.modules.SprintResetModule;
import dev.aac.core.modules.StorageEspModule;
import dev.aac.core.modules.StrafeModule;
import dev.aac.core.modules.ThrowDebuffModule;
import dev.aac.core.modules.ThrowPotModule;
import dev.aac.core.modules.TimeChangerModule;
import dev.aac.core.modules.TimerModule;
import dev.aac.core.modules.TrajectoriesModule;
import dev.aac.core.modules.TriggerBotModule;
import dev.aac.core.modules.VelocityModule;
import dev.aac.core.modules.WeatherChangerModule;
import dev.aac.core.modules.WTapModule;
import dev.aac.core.modules.XrayModule;
import dev.aac.core.modules.inventory.InventoryCleanerModel;
import dev.aac.core.modules.inventory.InventorySortModel;
import dev.aac.core.modules.render.CameraMath;
import dev.aac.core.modules.render.SilentAuraModel;
import dev.aac.core.modules.render.XrayModel;
import dev.aac.core.state.AacModule;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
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
    /** Names of the running CB build (2026.11.0 or 2026.12.3), chosen at install. */
    private CbNames n;
    private static CbNames namesOf(Object minecraft) {
        return minecraft == null ? CbNames.V_2026_12_3
                : CbNames.forMinecraftClass(minecraft.getClass().getName());
    }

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
    private Method mBlockCollisions, mPhysicalKey, mUnPressAllKeys;
    private Field fInventory, fCurrentItem, fMainInventory, fStackSize, fItem, fDamage;
    private Field fArmor, fTag, fCursor, fController, fOpenContainer, fPlayerContainer, fWindowId;
    private Field fIsHittingBlock;
    private Field fLeftClickCounter, fRightClickDelayTimer, fBlockHitDelay;
    private Field fTimer, fTimerSpeed;
    private Class<?> blockItemClass;
    private int previousUseDelay, previousMineDelay;
    private long lastRightClickTick;
    private Method mDisplayName, mMaxDamage, mMaxStackSize, mDamage, mDamageable, mWindowClick;
    private boolean chatBound;
    private Method mAddChatMessage, mChatSend;
    private Constructor<?> ctChatText;
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private Field fHitResult, fHitKind, fBlockHit, fSideHit, fPlayers, fActiveEffects;
    private Class<?> stackClass;
    private Field fLocationCape;
    private Method mGetTextureManager;
    private Object capeInfo, capeOriginalLocation, capeActiveLocation;
    private String capeActiveUrl;
    private final CapeTint capeTint = new CapeTint();
    private final Map<String, Object> capeTextures = new LinkedHashMap<String, Object>();
    private final Map<String, CapeDownload> capeDownloads = new LinkedHashMap<String, CapeDownload>();
    private final Set<String> capeFailedUrls = new HashSet<String>();
    private Field fRenderViewEntity, fPrevPosX, fPrevPosY, fPrevPosZ, fPrevRotationYaw, fPrevRotationPitch;
    private Constructor<?> ctCameraEntity;
    private boolean cameraEntityFailed;
    private Object cameraEntity, cameraEntityWorld;
    private boolean cameraViewInstalled;
    private int cameraMode;
    private boolean freeCamWasActive, freeLookWasActive, rearviewWasActive;
    private double freeCamLastX, freeCamLastY, freeCamLastZ, freeCamPrevX, freeCamPrevY, freeCamPrevZ;
    private float freeLookBaselineYaw, freeLookBaselinePitch, freeLookCumYaw, freeLookCumPitch;
    private float freeLookViewYaw, freeLookViewPitch;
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
    private Field fBackKey, fLeftKey, fRightKey;
    // World tracked-entity list, declared on World.
    private Field fWorldEntities;
    // Optional combat, motion, weather and screen bindings (guarded when absent).
    private Field fMotionX, fMotionY, fMotionZ, fFallDistance, fHeight, fWidth, fInGameHasFocus;
    private Field fServerSprintState;
    private final WtapSilentPacket wtapSilent = new WtapSilentPacket();
    private boolean wtapSilentBound;
    private Field fMoveInputA, fMoveInputB;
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
    // Reach getMouseOver override helpers.
    private boolean rayBound;
    private Constructor<?> ctVec3, ctEntityHit;
    private Field fRayKind;
    private Field fGammaSetting;
    private boolean gammaBound;
    private float originalGamma = Float.NaN;
    private Field fMouseSensitivity;
    private Method mIsInvisible, mAttackEntity, mGetWorldTime, mSetWorldTime,
            mSetRainStrength, mSetThunderStrength;
    private Class<?> fireballType;
    private int lastHurtForVelocity;
    private boolean aimWired;
    private int swapBackToolSlot = -1;
    private Object trackedScreen;
    private long screenOpened;
    private boolean screenClicked, reconnectPending;
    private String pendingJoinCommand;

    // Item, storage, projectile and scoreboard bindings.
    private boolean espBound;
    private Class<?> entityItemType, arrowType, snowballType, eggType, enderPearlType;
    private Class<?> tileChestType, tileEnderChestType, tileFurnaceType, tileHopperType;
    private Class<?> tileDispenserType, tileDropperType, tileBrewingStandType, tileBeaconType;
    private Field fLoadedTileEntities, fTileEntityPos, fWorldScoreboard, fItemRegistry;
    private Method mGetEntityItem, mGetItem, mRegistryName;
    private Method mGetObjectiveInDisplaySlot, mGetSortedScores, mObjectiveDisplayName;
    private Method mScorePlayerName, mScorePoints;

    // Network, chat packet, block state and exact entity age bindings.
    private Field fNetManager, fPlayerInfoMap, fChatComponent, fTicksExisted;
    private Method mNetSendPacket, mNetIsOpen, mGetNetHandler, mGetResponseTime;
    private Method mChatGetComponent, mChatUnformatted;
    private Class<?> packetType, entityPlayerType;
    private final Map<Class<?>, Method[]> posMethodCache = new ConcurrentHashMap<Class<?>, Method[]>();
    private volatile Method cachedStateGetBlock, cachedBlockName;
    private volatile Class<?> cachedStateType, cachedBlockType;

    // Network observation and Blink/FakeLag queue.
    private final PacketObservations packets = new PacketObservations();
    private static final int MAX_DELAYED_PACKETS = 512;
    private final ArrayDeque<DelayedPacket> delayed = new ArrayDeque<DelayedPacket>(MAX_DELAYED_PACKETS);
    private final LongSupplier nanoClock;
    private volatile Thread clientThread;
    private Object packetWorld, packetManager;
    private BlinkModule packetBlink;
    private boolean flushing, packetWarning;
    private int blinkPending;
    private long lastLeftClickTick;

    // World render snapshots, block records and chams state.
    private final CbBlockRecords blocks = new CbBlockRecords();
    private static final int MAX_RENDERED_ENTITIES = 128;
    private final List<Object> renderedEntities = new ArrayList<Object>(MAX_RENDERED_ENTITIES);
    private final ThreadLocal<CbChamsPass> chamsPass = new ThreadLocal<CbChamsPass>();
    private final AtomicBoolean chamsFailed = new AtomicBoolean();
    private final AtomicBoolean worldGlFailed = new AtomicBoolean();
    private volatile Class<?> chamsPlayerClass;
    private WorldGl worldGl;
    private static volatile Constructor<?> blockRecordCtor;

    private OverlayRenderer overlay;

    public CbBridge() {
        this(System::nanoTime);
    }

    CbBridge(LongSupplier nanoClock) {
        this.nanoClock = nanoClock;
    }

    @Override
    public void install(Object minecraft) {
        try {
            this.minecraft = minecraft;
            this.mcClass = minecraft.getClass();
            this.n = namesOf(minecraft);
            this.loader = mcClass.getClassLoader() != null ? mcClass.getClassLoader() : CbBridge.class.getClassLoader();
            bind();
            installRuntimeHooks();
            if (Boolean.getBoolean("aac.cbprobe")) probeFields("install");
            overlay = new OverlayRenderer(minecraft, mcClass, loader, new NameResolver(NameResolver.Mode.CB, null), this);
            RootState.get().setEnvironment(Environment.CHEATBREAKER);
            RootState.get().setGameApi(this);
            RootState.get().start();
            wireModules();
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
        fPlayer = field(mcClass, n.fieldPlayer);
        fWorld = field(mcClass, n.fieldWorld);
        fScreen = field(mcClass, n.fieldScreen);
        fFpsCounter = field(mcClass, n.fieldFps);
        fSettings = field(mcClass, n.fieldSettings);
        if (fSettings != null) {
            fGammaSetting = field(fSettings.getType(), n.fieldGammaSetting);
            fMouseSensitivity = field(fSettings.getType(), n.fieldMouseSensitivity);
        }
        fLeftClickCounter = field(mcClass, n.fieldLeftClickCounter);
        fRenderViewEntity = field(mcClass, n.fieldRenderViewEntity);
        Class<?> cameraClass = classFor(n.entityOtherPlayerClass);
        if (cameraClass != null) {
            for (Constructor<?> ctor : cameraClass.getDeclaredConstructors()) {
                Class<?>[] params = ctor.getParameterTypes();
                if (params.length == 2 && params[0].getName().contains("World")) {
                    try { ctor.setAccessible(true); ctCameraEntity = ctor; break; } catch (Throwable ignored) { }
                }
            }
        }
        Class<?> cameraEntityClass = classFor(n.entityClass);
        fPrevPosX = field(cameraEntityClass, n.fieldPrevPosX);
        fPrevPosY = field(cameraEntityClass, n.fieldPrevPosY);
        fPrevPosZ = field(cameraEntityClass, n.fieldPrevPosZ);
        fPrevRotationYaw = field(cameraEntityClass, n.fieldPrevRotationYaw);
        fPrevRotationPitch = field(cameraEntityClass, n.fieldPrevRotationPitch);
        fRightClickDelayTimer = field(mcClass, n.fieldRightClickDelayTimer);
        fTimer = field(mcClass, n.fieldTimer);
        if (fTimer != null) fTimerSpeed = field(fTimer.getType(), n.fieldTimerSpeed);
        mClickMouse = method(mcClass, n.methodClickMouse);
        mRightClickMouse = method(mcClass, n.methodRightClickMouse);
        mGetTextureManager = method(mcClass, n.methodGetTextureManager);
        Class<?> npiClass = classFor(n.networkPlayerInfoClass);
        if (npiClass != null) fLocationCape = field(npiClass, n.fieldLocationCape);
        targetBinding = null;
        nextTargetScan = 0;
        Class<?> entity = classFor(n.entityClass);
        entityType = entity;
        if (entity != null) {
            fPosX = field(entity, n.fieldPosX);
            fPosY = field(entity, n.fieldPosY);
            fPosZ = field(entity, n.fieldPosZ);
            fYaw = field(entity, n.fieldYaw);
            fPitch = field(entity, n.fieldPitch);
            fOnGround = field(entity, n.fieldOnGround);
            fMotionX = field(entity, n.fieldMotionX);
            fMotionY = field(entity, n.fieldMotionY);
            fMotionZ = field(entity, n.fieldMotionZ);
            fFallDistance = field(entity, n.fieldFallDistance);
            fHeight = field(entity, n.fieldHeight);
            fWidth = field(entity, n.fieldWidth);
            mIsInvisible = method(entity, n.methodIsInvisible);
            mIsSprinting = method(entity, n.methodIsSprinting);
            mSetSprinting = methodWith(entity, n.methodSetSprinting, boolean.class);
            mGetEntityName = methodWith(entity, n.methodEntityName, null);
        }
        Class<?> kb = classFor(n.keyBindingClass);
        if (kb != null) {
            fPressed = field(kb, n.fieldPressed);
            mKeyCode = methodWith(kb, n.methodKeyCode, null);
            mPhysicalKey = methodWith(classFor(n.settingsClass), n.methodPhysicalKey, kb);
            mUnPressAllKeys = method(kb, n.methodUnPressAllKeys);
        }
        Class<?> player = classFor(n.livingBaseClass);
        if (player != null) {
            fHurtTime = field(player, n.fieldHurtTime);
            fHealthData = field(player, n.fieldDataWatcher);
            mHealthGetter = methodWith(player, n.methodHealth, null);
            mJump = method(player, n.methodJump);
            mSwing = method(player, n.methodSwing);
        }
        bindActions();
        bindKeys();
        bindHooks();
        bindEsp();
    }

    private void bindEsp() {
        if (espBound) return;
        espBound = true;
        try {
            entityItemType = classFor(n.entityItemClass);
            if (entityItemType != null) {
                mGetEntityItem = methodWith(entityItemType, n.methodGetEntityItem, null);
            }
            arrowType = classFor(n.entityArrowClass);
            snowballType = classFor(n.entitySnowballClass);
            eggType = classFor(n.entityEggClass);
            enderPearlType = classFor(n.entityEnderPearlClass);
            tileChestType = classFor(n.tileEntityChestClass);
            tileEnderChestType = classFor(n.tileEntityEnderChestClass);
            tileFurnaceType = classFor(n.tileEntityFurnaceClass);
            tileHopperType = classFor(n.tileEntityHopperClass);
            tileDispenserType = classFor(n.tileEntityDispenserClass);
            tileDropperType = classFor(n.tileEntityDropperClass);
            tileBrewingStandType = classFor(n.tileEntityBrewingStandClass);
            tileBeaconType = classFor(n.tileEntityBeaconClass);
            Class<?> tileEntity = classFor(n.tileEntityClass);
            if (tileEntity != null) fTileEntityPos = field(tileEntity, n.fieldTileEntityPos);
            if (fWorld != null) {
                fLoadedTileEntities = field(fWorld.getType(), n.fieldLoadedTileEntities);
                fWorldScoreboard = field(fWorld.getType(), n.fieldWorldScoreboard);
            }
            mGetItem = methodWith(classFor(n.itemStackClass), n.methodGetItem, null);
            if (fItem != null) {
                fItemRegistry = field(fItem.getType(), n.fieldItemRegistry);
                if (fItemRegistry != null && Modifier.isStatic(fItemRegistry.getModifiers())) {
                    Object table = fItemRegistry.get(null);
                    if (table != null) {
                        mRegistryName = methodWith(table.getClass(), n.methodRegistryName, Object.class);
                    }
                }
            }
            Class<?> scoreboard = classFor(n.scoreboardClass);
            Class<?> objective = classFor(n.scoreObjectiveClass);
            Class<?> score = classFor(n.scoreClass);
            if (scoreboard != null) {
                mGetObjectiveInDisplaySlot = methodWith(scoreboard,
                        n.methodGetObjectiveInDisplaySlot, int.class);
                if (objective != null) {
                    mGetSortedScores = methodWith(scoreboard, n.methodGetSortedScores, objective);
                }
            }
            if (objective != null) mObjectiveDisplayName = method(objective, n.methodObjectiveDisplayName);
            if (score != null) {
                mScorePlayerName = method(score, n.methodScorePlayerName);
                mScorePoints = method(score, n.methodScorePoints);
            }
        } catch (Throwable t) {
            warnOnce("esp bindings", t);
        }
    }

    private void bindHooks() {
        packetType = classFor(n.packetClass);
        Class<?> nm = classFor(n.networkManagerClass);
        fNetManager = field(mcClass, n.fieldNetManager);
        if (nm != null && packetType != null) {
            mNetSendPacket = methodWith(nm, n.methodNetSendPacket, packetType);
            if (mNetSendPacket != null && mNetSendPacket.getReturnType() != void.class) mNetSendPacket = null;
            mNetIsOpen = methodWith(nm, n.methodNetIsOpen, null);
            if (mNetIsOpen != null && mNetIsOpen.getReturnType() != boolean.class) mNetIsOpen = null;
        }
        mGetNetHandler = methodWith(mcClass, n.methodGetNetHandler, null);
        Class<?> nh = classFor(n.netHandlerClass);
        fPlayerInfoMap = field(nh, n.fieldPlayerInfoMap);
        Class<?> npi = classFor(n.networkPlayerInfoClass);
        mGetResponseTime = npi == null ? null : methodWith(npi, n.methodGetResponseTime, null);
        Class<?> chatPacket = classFor(n.chatPacketClass);
        mChatGetComponent = chatPacket == null ? null : methodWith(chatPacket, n.methodChatGetComponent, null);
        fChatComponent = field(chatPacket, n.fieldChatComponent);
        mChatUnformatted = methodWith(classFor(n.chatComponentClass()), n.methodChatUnformatted, null);
        Class<?> entity = classFor(n.entityClass);
        fTicksExisted = field(entity, n.fieldTicksExisted);
        entityPlayerType = classFor(n.entityPlayerClass);
    }

    private static String propertyKey(int[] codes) {
        char[] chars = new char[codes.length];
        for (int i = 0; i < codes.length; i++) chars[i] = (char) codes[i];
        return new String(chars);
    }

    private static final String PACKET_SEND_KEY = propertyKey(new int[]{97, 97, 99, 46, 112, 97, 99, 107, 101, 116, 83, 101, 110, 100});
    private static final String PACKET_CANCEL_KEY = propertyKey(new int[]{97, 97, 99, 46, 112, 97, 99, 107, 101, 116, 67, 97, 110, 99, 101, 108});
    private static final String PACKET_RECEIVE_KEY = propertyKey(new int[]{97, 97, 99, 46, 112, 97, 99, 107, 101, 116, 82, 101, 99, 101, 105, 118, 101});
    private static final String CHAT_RECEIVE_KEY = propertyKey(new int[]{97, 97, 99, 46, 99, 104, 97, 116, 82, 101, 99, 101, 105, 118, 101});
    private static final String BLOCK_CANCEL_KEY = propertyKey(new int[]{97, 97, 99, 46, 98, 108, 111, 99, 107, 67, 97, 110, 99, 101, 108});

    /**
     * Registers the CB network, chat and block-render decision callbacks. CoreBridge skips these
     * properties for CB because its reflection names are vanilla-only; guard on bound class
     * fields so fake test Minecraft objects without CB fields stay inert.
     */
    private void installRuntimeHooks() {
        if (fPlayer == null || fWorld == null) return;
        try {
            Properties properties = System.getProperties();
            BiConsumer<Object, Object> sendListener = new BiConsumer<Object, Object>() {
                @Override public void accept(Object name, Object packet) {
                    if ("packetSend".equals(name)) CoreBridge.packetSend(packet);
                }
            };
            BiConsumer<Object, Object> receiveListener = new BiConsumer<Object, Object>() {
                @Override public void accept(Object name, Object packet) {
                    if ("packetReceive".equals(name)) CoreBridge.packetReceive(packet);
                }
            };
            Function<Object, Boolean> cancel = new Function<Object, Boolean>() {
                @Override public Boolean apply(Object packet) {
                    return Boolean.valueOf(CoreBridge.cancelPacketSend(packet));
                }
            };
            Function<Object, Boolean> chatFilter = new Function<Object, Boolean>() {
                @Override public Boolean apply(Object packet) {
                    return Boolean.valueOf(CoreBridge.filterReceivedChat(packet));
                }
            };
            Function<Object, Boolean> blockCancel = new Function<Object, Boolean>() {
                @Override public Boolean apply(Object state) {
                    return Boolean.valueOf(shouldCancelBlockRender(state));
                }
            };
            properties.putIfAbsent(PACKET_SEND_KEY, sendListener);
            properties.putIfAbsent(PACKET_RECEIVE_KEY, receiveListener);
            properties.putIfAbsent(PACKET_CANCEL_KEY, cancel);
            properties.putIfAbsent(CHAT_RECEIVE_KEY, chatFilter);
            properties.putIfAbsent(BLOCK_CANCEL_KEY, blockCancel);
        } catch (Throwable t) {
            warnOnce("runtime hooks", t);
        }
    }

    private void bindActions() {
        Class<?> player = classFor(n.entityPlayerClass);
        mUsingItem = method(player, n.methodUsingItem);
        mFoodStats = method(player, n.methodFoodStats);
        if (mFoodStats != null) mFoodLevel = method(mFoodStats.getReturnType(), n.methodFoodLevel);
        if (fWorld != null) {
            Class<?> wc = fWorld.getType();
            mGetWorldTime = methodWith(wc, n.methodGetWorldTime, null);
            mSetWorldTime = methodWith(wc, n.methodSetWorldTime, long.class);
            mSetRainStrength = methodWith(wc, n.methodSetRainStrength, float.class);
            mSetThunderStrength = methodWith(wc, n.methodSetThunderStrength, float.class);
        }
        fireballType = classFor(n.entityFireballClass);
        Class<?> stack = classFor(n.itemStackClass);
        stackClass = stack;
        bindInventory(player, stack);
        bindMining(stack);
        Class<?> living = classFor(n.livingBaseClass);
        fActiveEffects = field(living, n.fieldActivePotions);
        if (fWorld != null) fPlayers = field(fWorld.getType(), n.fieldPlayers);
        mSpectator = method(player, n.methodSpectator);
        if (living != null) mTeammate = methodWith(living, n.methodTeammate, living);
        if (entityType != null) mVisible = methodWith(living, n.methodVisible, entityType);
        foodType = classFor(n.itemFoodClass);
        if (stack != null) mEffects = methodWith(classFor(n.itemPotionClass), n.methodGetEffects, stack);
        mEffectId = method(classFor(n.potionEffectClass), n.methodEffectId);

        Class<?> box = classFor(n.aabbClass);
        if (box != null && fWorld != null) {
            try {
                boundingBox = box.getConstructor(double.class, double.class, double.class,
                        double.class, double.class, double.class);
                mBlockCollisions = methodWith(fWorld.getType(), n.methodCollidingBoxes, box);
            } catch (Throwable t) {
                warnOnce("safe_walk collision binding", t);
            }
        }
    }

    private void bindInventory(Class<?> player, Class<?> stack) {
        // ItemStack.getItem is mapped for the item registry path; the existing item field stays
        // the primary accessor for hotbar and inventory operations.
        fInventory = field(player, n.fieldInventory);
        if (fInventory != null) {
            Class<?> inv = fInventory.getType();
            fCurrentItem = field(inv, n.fieldCurrentItem);
            fMainInventory = field(inv, n.fieldMainInventory);
            fArmor = field(inv, n.fieldArmorInventory);
            fCursor = field(inv, n.fieldCursor);
        }
        fStackSize = field(stack, n.fieldStackSize);
        fDamage = field(stack, n.fieldDamage);
        fItem = field(stack, n.fieldItem);
        fTag = field(stack, n.fieldTag);
        if (fItem != null) mItemId = methodWith(fItem.getType(), n.methodGetIdFromItem, fItem.getType());
        mDisplayName = method(stack, n.methodDisplayName);
        mMaxDamage = method(stack, n.methodMaxDamage);
        mMaxStackSize = method(stack, n.methodMaxStackSize);
        mDamage = method(stack, n.methodItemDamage);
        mDamageable = method(stack, n.methodDamageable);

        fController = field(mcClass, n.fieldController);
        if (fController != null) {
            fIsHittingBlock = field(fController.getType(), n.fieldIsHittingBlock);
            fBlockHitDelay = field(fController.getType(), n.fieldBlockHitDelay);
        }
        blockItemClass = classFor(n.blockItemClass);
        fOpenContainer = field(player, n.fieldOpenContainer);
        fPlayerContainer = field(player, n.fieldPlayerContainer);
        if (fOpenContainer != null) fWindowId = field(fOpenContainer.getType(), n.fieldWindowId);
        if (fController != null && player != null && stack != null) {
            try {
                Method click = fController.getType().getDeclaredMethod(n.methodWindowClick,
                        int.class, int.class, int.class, int.class, player);
                if (click.getReturnType() == stack) {
                    click.setAccessible(true);
                    mWindowClick = click;
                }
            } catch (Throwable t) {
                warnOnce("window click binding", t);
            }
        }
        Class<?> playerType = classFor(n.entityPlayerClass);
        if (fController != null && playerType != null && entityType != null) {
            mAttackEntity = methodWithParams(fController.getType(), n.methodAttackEntity,
                    playerType, entityType);
        }
        fInGameHasFocus = field(mcClass, n.fieldInGameHasFocus);
    }

    private void bindMining(Class<?> stack) {
        fHitResult = field(mcClass, n.fieldHitResult);
        if (fHitResult == null || fWorld == null) return;
        fHitKind = field(fHitResult.getType(), n.fieldTypeOfHit);
        if (fHitKind != null) fBlockHit = field(fHitKind.getType(), n.fieldHitTypeBlock);
        for (Field f : allFields(fHitResult.getType())) {
            if (!f.getType().isEnum()) continue;
            Object[] constants = f.getType().getEnumConstants();
            if (constants == null) continue;
            boolean up = false, down = false;
            for (Object c : constants) {
                String name = ((Enum<?>) c).name();
                if ("UP".equals(name)) up = true;
                else if ("DOWN".equals(name)) down = true;
            }
            if (up && down) { f.setAccessible(true); fSideHit = f; break; }
        }
        mHitPos = method(fHitResult.getType(), n.methodGetBlockPos);
        if (mHitPos != null) mStateAt = methodWith(fWorld.getType(), n.methodGetBlockState, mHitPos.getReturnType());
        if (mStateAt != null) mBlock = method(mStateAt.getReturnType(), n.methodStateGetBlock);
        if (mBlock == null) return;
        Class<?> block = mBlock.getReturnType();
        mMaterial = method(block, n.methodGetMaterial);
        if (mMaterial != null) mToolOptional = method(mMaterial.getReturnType(), n.methodToolNotRequired);
        mSpeed = methodWith(stack, n.methodGetStrVsBlock, block);
        mHarvest = methodWith(stack, n.methodCanHarvestBlock, block);
    }

    private void bindKeys() {
        if (fSettings == null) return;
        try {
            // The settings instance may still be null when the bridge is installed.
            Class<?> gsClass = fSettings.getType();
            fAttackKey = field(gsClass, n.fieldAttackKey);
            fUseKey = field(gsClass, n.fieldUseKey);
            fForwardKey = field(gsClass, n.fieldForwardKey);
            fJumpKey = field(gsClass, n.fieldJumpKey);
            fSneakKey = field(gsClass, n.fieldSneakKey);
            if (fForwardKey == null || fJumpKey == null || fBackKey == null
                    || fLeftKey == null || fRightKey == null) {
                Object gs = fSettings.get(minecraft);
                if (gs != null) bindMovementKeys(gs);
            }
        } catch (Throwable t) {
            AacLog.warn("cb key bindings unavailable: " + t);
        }
    }

    /** Finds forward (W=17) and jump (SPACE=57) bindings by key code among GameSettings fields. */
    private void bindMovementKeys(Object gs) {
        Class<?> kb = classFor(n.keyBindingClass);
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
                if (code == 31 && fBackKey == null) fBackKey = f;
                if (code == 30 && fLeftKey == null) fLeftKey = f;
                if (code == 32 && fRightKey == null) fRightKey = f;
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
        clientThread = Thread.currentThread();
        finishChams();
        endCameraFrame();
        updateCameraFeatures(false);
        applyFullbright();
        applyCape();
        blocks.nextTick();
        synchronized (renderedEntities) {
            renderedEntities.clear();
        }
        // runTick processes queued input even without focus. Let the menu consume it first.
        if (overlay != null) overlay.pollCbInput();
        if (OverlayRenderer.menuOpen) {
            if (fInGameHasFocus != null) {
                try {
                    fInGameHasFocus.setBoolean(minecraft, false);
                } catch (Throwable ignored) {
                }
            }
            releaseMenuKeys();
            return;
        }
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
        try {
            applyWtapSilent();
        } catch (Throwable t) {
            warnOnce("w_tap silent", t);
        }
        try {
            applyScreenActions();
        } catch (Throwable t) {
            warnOnce("screen actions", t);
        }
        try {
            applySilentAura();
        } catch (Throwable t) {
            warnOnce("silent_aura", t);
        }
        try {
            applyTriggerBot();
        } catch (Throwable t) {
            warnOnce("triggerbot", t);
        }
        try {
            applyCrosshairCombat();
        } catch (Throwable t) {
            warnOnce("crosshair_combat", t);
        }
        try {
            flushPackets();
        } catch (Throwable t) {
            warnOnce("packet flush", t);
        }
        try {
            applyVelocity();
        } catch (Throwable t) {
            warnOnce("velocity", t);
        }
        try {
            applyWorldTweaks();
        } catch (Throwable t) {
            warnOnce("world tweaks", t);
        }
        try {
            applyBlockDelays();
        } catch (Throwable t) {
            warnOnce("block delays", t);
        }
        boolean active = inWorld() && mcField(fScreen) == null && focused();
        try {
            applyBlockPlace(active);
        } catch (Throwable t) {
            warnOnce("block place", t);
        }
        try {
            applySafeWalk(active);
        } catch (Throwable t) {
            warnOnce("safe_walk", t);
            releaseSneak();
        }
        try {
            applyBridgeAssist(active);
        } catch (Throwable t) {
            warnOnce("bridge_assist", t);
        }
        try {
            applyNoJumpDelay(active);
        } catch (Throwable t) {
            warnOnce("no_jump_delay", t);
        }
        try {
            applyJumpReset(active);
        } catch (Throwable t) {
            warnOnce("jump_reset", t);
        }
        try {
            applyBacktrack(active);
        } catch (Throwable t) {
            warnOnce("backtrack", t);
        }
        try {
            applyPitchLock(active);
        } catch (Throwable t) {
            warnOnce("pitch_lock", t);
        }
        try {
            applyStrafe(active);
        } catch (Throwable t) {
            warnOnce("strafe", t);
        }
        try {
            if (applyMLG(active)) {
                // Water placement consumed this tick; skip conflicting hotbar actions below.
            }
        } catch (Throwable t) {
            warnOnce("mlg", t);
        }
        try {
            applyNoFall(active);
        } catch (Throwable t) {
            warnOnce("no_fall", t);
        }
        try {
            applyAntiVoid(active);
        } catch (Throwable t) {
            warnOnce("anti_void", t);
        }
        try {
            applyAutoBlock(active);
        } catch (Throwable t) {
            warnOnce("auto_block", t);
        }
        try {
            applyHotbar(active);
        } catch (Throwable t) {
            warnOnce("hotbar", t);
            releaseUse();
        }
        try {
            applyInventoryManagement();
        } catch (Throwable t) {
            warnOnce("inventory management", t);
        }
        try {
            applyChestStealer();
        } catch (Throwable t) {
            warnOnce("chest stealer", t);
        }
        if (inWorld()) {
            try {
                applyChatSpammer();
            } catch (Throwable t) {
                warnOnce("chat_spammer", t);
            }
        }
        if (!active) return;
        try {
            applyNoSlow();
        } catch (Throwable t) {
            warnOnce("no_slow", t);
        }
        try {
            applyAntiAfk();
        } catch (Throwable t) {
            warnOnce("anti_afk", t);
        }
        // Scaffold needs a verified placeable stack and a supporting face under the crosshair.
        // shouldPlace() and a collision query alone cannot tell what rightClick() would use.
    }

    private void wireModules() {
        if (aimWired) return;
        aimWired = true;
        try {
            AacModule aim = RootState.get().modules().get("aim_assist");
            if (aim instanceof AimAssistModule) {
                final AimAssistModule assist = (AimAssistModule) aim;
                assist.setTargetProvider(new AimAssistModule.TargetProvider() {
                    @Override public double[] target(GameApi game) {
                        return aimAssistTarget(assist, game);
                    }
                });
            }
        } catch (Throwable t) {
            warnOnce("aim wiring", t);
        }
    }

    private boolean focused() {
        if (fInGameHasFocus == null) return true;
        try {
            return fInGameHasFocus.getBoolean(minecraft);
        } catch (Throwable t) {
            return true;
        }
    }

    private boolean gameplayActive() {
        return inWorld() && mcField(fScreen) == null && focused();
    }

    private double[] aimAssistTarget(AimAssistModule aim, GameApi game) {
        if (aim == null || !gameplayActive() || player() == null) return null;
        Object self = player();
        if (aim.isWeaponOnly() && !heldWeapon()) return null;
        double ex = eyeX(), ey = eyeY(), ez = eyeZ();
        Object cross = currentTarget();
        if (cross != null && cross != self && aimTargetAllowed(aim, self, cross)) {
            double[] angles = anglesTo(cross, self, ex, ey, ez, 0.0);
            if (angles != null && angularError(game, angles[0], angles[1]) <= 2.0) return angles;
        }
        Object candidate = nearestAimCandidate(aim, self, ex, ey, ez, game);
        return candidate == null ? null : anglesTo(candidate, self, ex, ey, ez, 0.0);
    }

    private Object nearestAimCandidate(AimAssistModule aim, Object self, double ex, double ey,
                                       double ez, GameApi game) {
        ensureWorld();
        Iterable<?> raw = null;
        if (fPlayers != null) {
            try {
                Object value = fPlayers.get(mcField(fWorld));
                if (value instanceof Iterable) raw = (Iterable<?>) value;
            } catch (Throwable ignored) {
            }
        }
        if (raw == null && fWorldEntities != null) {
            try {
                Object value = fWorldEntities.get(mcField(fWorld));
                if (value instanceof Iterable) raw = (Iterable<?>) value;
            } catch (Throwable ignored) {
            }
        }
        if (raw == null) return null;
        Object best = null;
        double bestError = 180.0;
        for (Object entity : raw) {
            if (entity == null || entity == self || !aimTargetAllowed(aim, self, entity)) continue;
            double[] angles = anglesTo(entity, self, ex, ey, ez, 8.0);
            if (angles == null) continue;
            double error = angularError(game, angles[0], angles[1]);
            if (error <= bestError) {
                bestError = error;
                best = entity;
            }
        }
        return best;
    }

    private boolean aimTargetAllowed(AimAssistModule aim, Object self, Object target) {
        if (target == null || target == self) return false;
        if (entityDead(target)) return false;
        boolean isPlayer = entityPlayerType != null && entityPlayerType.isInstance(target);
        if (isPlayer && aim.ignoresTeams() && isTeammate(self, target)) return false;
        if (!aim.aimsInvisible() && entityInvisible(target)) return false;
        if (!aim.aimsThroughWalls() && !entitySeen(self, target)) return false;
        return !aim.isWeaponOnly() || heldWeapon();
    }

    private boolean entityDead(Object entity) {
        return readHealth(entity, 20f) <= 0f;
    }

    private boolean entityInvisible(Object entity) {
        if (mIsInvisible == null || entity == null) return false;
        try {
            if (!mIsInvisible.getDeclaringClass().isInstance(entity)) return false;
            return Boolean.TRUE.equals(mIsInvisible.invoke(entity));
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean entitySeen(Object self, Object target) {
        if (mVisible == null || self == null || target == null) return true;
        try {
            if (!mVisible.getDeclaringClass().isInstance(self)) return true;
            return Boolean.TRUE.equals(mVisible.invoke(self, target));
        } catch (Throwable t) {
            return true;
        }
    }

    private boolean isTeammate(Object self, Object target) {
        if (mTeammate == null || self == null || target == null) return false;
        try {
            if (!mTeammate.getDeclaringClass().isInstance(self)) return false;
            return Boolean.TRUE.equals(mTeammate.invoke(self, target));
        } catch (Throwable t) {
            return false;
        }
    }

    private double eyeHeight(Object entity) {
        if (entity != null && entityPlayerType != null && entityPlayerType.isInstance(entity)) return 1.62;
        float h = fHeight == null ? 1.8f : readFloat(fHeight, entity);
        if (!(h > 0) || !Float.isFinite(h)) h = 1.8f;
        return h * 0.85;
    }

    private double[] anglesTo(Object entity, Object self, double px, double py, double pz, double maxBlocks) {
        if (entity == null || entity == self || fPosX == null || fPosY == null || fPosZ == null) return null;
        double ex = readDouble(fPosX, entity), ey = readDouble(fPosY, entity), ez = readDouble(fPosZ, entity);
        double dx = ex - px, dy = ey + eyeHeight(entity) - py, dz = ez - pz;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (maxBlocks > 0.0 && Math.sqrt(horizontal * horizontal + dy * dy) > maxBlocks) return null;
        if (horizontal < 1.0e-4 && Math.abs(dy) < 1.0e-4) return null;
        double yaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
        while (yaw <= -180.0) yaw += 360.0;
        while (yaw > 180.0) yaw -= 360.0;
        double pitch = -Math.toDegrees(Math.atan2(dy, horizontal));
        return new double[]{yaw, pitch};
    }

    private double angularError(GameApi game, double yaw, double pitch) {
        double dy = yaw - game.yaw();
        while (dy <= -180.0) dy += 360.0;
        while (dy > 180.0) dy -= 360.0;
        double dp = pitch - game.pitch();
        return Math.sqrt(dy * dy + dp * dp);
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

    private int heldItemId() {
        try {
            Object self = player();
            if (self == null || fInventory == null || fCurrentItem == null || fMainInventory == null
                    || fItem == null || mItemId == null) return -1;
            Object inventory = fInventory.get(self);
            if (inventory == null) return -1;
            int slot = fCurrentItem.getInt(inventory);
            Object raw = fMainInventory.get(inventory);
            if (slot < 0 || slot > 8 || !(raw instanceof Object[]) || slot >= ((Object[]) raw).length) return -1;
            Object stack = ((Object[]) raw)[slot];
            if (stack == null || (fStackSize != null && fStackSize.getInt(stack) <= 0)) return -1;
            Object item = fItem.get(stack);
            if (item == null) return -1;
            Object value = mItemId.invoke(null, item);
            return value instanceof Number ? ((Number) value).intValue() : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    static boolean isWeaponId(int id) {
        switch (id) {
            case 267: case 268: case 272: case 276: case 283: // swords
            case 258: case 271: case 275: case 279: case 286: // axes
                return true;
            default:
                return false;
        }
    }

    private static boolean isSwordId(int id) {
        switch (id) {
            case 267: case 268: case 272: case 276: case 283:
                return true;
            default:
                return false;
        }
    }

    @Override
    public boolean holdingWeapon() {
        return heldWeapon();
    }

    @Override
    public float mouseSensitivity() {
        try {
            if (fSettings != null && fMouseSensitivity != null) {
                Object gs = fSettings.get(minecraft);
                if (gs != null) {
                    return dev.aac.core.human.MouseSensitivity.clampSensitivity(
                            fMouseSensitivity.getFloat(gs));
                }
            }
        } catch (Throwable ignored) {
        }
        return -1f;
    }

    @Override
    public boolean holdingBlock() {
        try {
            if (blockItemClass == null || fInventory == null || fCurrentItem == null
                    || fMainInventory == null || fItem == null) return false;
            Object self = player();
            if (self == null) return false;
            Object inventory = fInventory.get(self);
            if (inventory == null) return false;
            int slot = fCurrentItem.getInt(inventory);
            Object raw = fMainInventory.get(inventory);
            if (slot < 0 || slot > 8 || !(raw instanceof Object[])
                    || slot >= ((Object[]) raw).length) return false;
            Object stack = ((Object[]) raw)[slot];
            if (stack == null || (fStackSize != null && fStackSize.getInt(stack) <= 0)) return false;
            Object item = fItem.get(stack);
            return item != null && blockItemClass.isInstance(item);
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public boolean breakingBlock() {
        try {
            Object controller = fController == null ? null : fController.get(minecraft);
            return controller != null && fIsHittingBlock != null
                    && fIsHittingBlock.getBoolean(controller);
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public boolean containerOpen() {
        try {
            Object screen = mcField(fScreen);
            if (screen == null || fOpenContainer == null) return false;
            Object self = player();
            if (self == null) return false;
            Object container = fOpenContainer.get(self);
            return container != null && screenShowsContainer(screen, container);
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean heldWeapon() {
        return isWeaponId(heldItemId());
    }

    private boolean heldSword() {
        return isSwordId(heldItemId());
    }

    private void applyNoSlow() {
        NoSlowModule slow = enabled("no_slow", NoSlowModule.class);
        if (slow == null) return;
        String category = heldItemCategory();
        boolean using = usingItemSafe() || useKeyDown();
        if (!isSprinting() && slow.shouldKeepSprinting(using, forwardKeyDown(), category, this)) {
            setSprinting(true);
        }
        if (slow.isNcpMode()) {
            boolean moving = forwardKeyDown() || backKeyDown() || isSprinting();
            if (slow.shouldSendNcp(usingItemSafe(), moving, category, this)
                    && lastNcpTick != tickCount()) {
                lastNcpTick = tickCount();
                bindNoSlowPackets();
                Object release = noSlowPackets.releaseUse();
                if (release != null) sendNoSlowPacket(release);
                Object refresh = noSlowPackets.emptyUse();
                if (refresh != null) sendNoSlowPacket(refresh);
            }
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

    private String heldRawItemName() {
        try {
            Object stack = heldStack();
            if (stack == null) return null;
            return itemName(stack, itemId(stack));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private boolean fastPlaceAllows(FastPlaceModule place) {
        if (place == null || !inWorld()) return false;
        boolean block = holdingBlock();
        String apply = place.applyTo();
        if ("BLOCKS".equalsIgnoreCase(apply) && !block) return false;
        if ("PROJECTILES".equalsIgnoreCase(apply) && block) return false;
        if (place.blocksOnly() && !block) return false;
        if (!place.itemFilter().trim().isEmpty()) {
            String held = heldRawItemName();
            if (!matchesFilter(held, place.itemFilter())) return false;
        }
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

    private String targetBlockId() {
        try {
            if (fHitResult == null || mHitPos == null || mStateAt == null) return null;
            Object hit = mcField(fHitResult);
            if (hit == null) return null;
            Object pos = mHitPos.invoke(hit);
            if (pos == null) return null;
            Object state = mStateAt.invoke(mcField(fWorld), pos);
            return state == null ? null : stateName(state);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private boolean fastBreakAllows(FastBreakModule mine) {
        if (mine == null || !inWorld()) return false;
        if (mine.onlyWhileMining() && !attackKeyDown()) return false;
        String held = heldRawItemName();
        if (mine.onlyWhileHolding()) {
            if (held == null || !matchesFilter(held, mine.toolFilter())) return false;
        } else if (!mine.toolFilter().trim().isEmpty() && !matchesFilter(held, mine.toolFilter())) {
            return false;
        }
        if (!mine.blockFilter().trim().isEmpty()) {
            if (!matchesFilter(targetBlockId(), mine.blockFilter())) return false;
        }
        if (mine.startDelayTicks() > 0) {
            if (fastBreakActiveSinceTick == Long.MIN_VALUE
                    || tickCount() - fastBreakActiveSinceTick < mine.startDelayTicks()) return false;
        }
        return true;
    }

    private int findSwordSlot() {
        try {
            Object self = player();
            if (self == null || fInventory == null || fMainInventory == null || fItem == null
                    || mItemId == null) return -1;
            Object inv = fInventory.get(self);
            if (inv == null) return -1;
            Object raw = fMainInventory.get(inv);
            if (!(raw instanceof Object[])) return -1;
            Object[] stacks = (Object[]) raw;
            for (int slot = 0; slot < 9 && slot < stacks.length; slot++) {
                Object stack = stacks[slot];
                if (stack == null || (fStackSize != null && fStackSize.getInt(stack) <= 0)) continue;
                Object item = fItem.get(stack);
                if (item == null) continue;
                Object id = mItemId.invoke(null, item);
                if (id instanceof Number && isSwordId(((Number) id).intValue())) return slot;
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    private void applyAutoBlockDecision(AutoBlockModule ab, Object target, double distance,
                                        boolean holdingSword) {
        if (ab == null || target == null) return;
        if (ab.isPlayersOnly()
                && (entityPlayerType == null || !entityPlayerType.isInstance(target))) return;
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
            if (fCurBlockDamage == null && fController != null) {
                fCurBlockDamage = field(fController.getType(), n.fieldCurBlockDamage);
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
            AutoBlockModule ab = enabled("auto_block", AutoBlockModule.class);
            if (ab == null || target == null) return;
            applyAutoBlockDecision(ab, target, distance, heldSword());
        } catch (Throwable ignored) {
        }
    }

    private void bindSilentRotation() {
        if (silentRotationBound) return;
        silentRotationBound = true;
        silentRotation.bind(classFor(n.c03PacketClass), classFor(n.c05PacketClass));
    }

    private void sendSilentRotationPacket(Object packet) {
        if (packet == null) return;
        boolean previousFlush = flushing;
        boolean previousInject = injectingNoSlow;
        try {
            if (!checkPacketConnection() || mNetSendPacket == null) return;
            flushing = true;
            injectingNoSlow = true;
            mNetSendPacket.invoke(packetManager, packet);
        } catch (Throwable ignored) {
        } finally {
            flushing = previousFlush;
            injectingNoSlow = previousInject;
        }
    }

    private boolean usingItemSafe() {
        try {
            return usingItem();
        } catch (Throwable t) {
            return false;
        }
    }

    private void applyAntiAfk() {
        AntiAfkModule afk = enabled("anti_afk", AntiAfkModule.class);
        if (afk == null) return;
        releaseAntiAfkMove();
        if (!afk.shouldAct(System.nanoTime(), this)) return;
        if (afk.setting("rotate").asNumber() > 0) {
            setYaw(afk.nextYaw(yaw()));
            setPitch(afk.nextPitch(pitch()));
        }
        if (afk.setting("swing").asBool()) swing();
        if (afk.setting("jump").asBool() && onGround(player())) jump();
        if (afk.setting("swap_slot").asBool()) setSelectedSlot((selectedSlot() + 1) % 9);
        if (afk.moveEnabled()) pressAntiAfkMove();
    }

    private void pressAntiAfkMove() {
        try {
            if (fSettings == null || fForwardKey == null || fPressed == null) return;
            Object settings = fSettings.get(minecraft);
            Object forward = settings == null ? null : fForwardKey.get(settings);
            if (forward != null) {
                fPressed.setBoolean(forward, true);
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
            if (fSettings == null || fForwardKey == null || fPressed == null) return;
            Object settings = fSettings.get(minecraft);
            Object forward = settings == null ? null : fForwardKey.get(settings);
            if (forward != null) fPressed.setBoolean(forward, false);
        } catch (Throwable ignored) {
        }
    }

    private boolean onGround(Object entity) {
        if (fOnGround == null || entity == null) return false;
        try {
            return fOnGround.getBoolean(entity);
        } catch (Throwable t) {
            return false;
        }
    }

    private void applyScreenActions() {
        AutoRespawnModule respawn = enabled("auto_respawn", AutoRespawnModule.class);
        AutoReconnectModule reconnect = enabled("auto_reconnect", AutoReconnectModule.class);
        boolean playing = inWorld();
        if (playing && reconnectPending && reconnect != null) {
            reconnect.onReconnected();
            reconnectPending = false;
            if (pendingJoinCommand != null && !pendingJoinCommand.trim().isEmpty()) {
                sendChat(pendingJoinCommand);
            }
            pendingJoinCommand = null;
        }
        boolean watching = playing ? respawn != null : reconnect != null;
        Object screen = watching ? mcField(fScreen) : null;
        if (trackedScreen != screen) {
            trackedScreen = screen;
            screenOpened = tickCount();
            screenClicked = false;
        }
        if (screen == null || screenClicked) return;
        try {
            boolean disconnected = !playing && inGame() && mcField(fWorld) == null;
            if (playing && respawn == null) return;
            if (!playing && (reconnect == null || !disconnected)) return;
            Object button = findScreenButton(screen, playing);
            if (button == null) return;
            boolean approved;
            if (playing) {
                approved = respawn.shouldRespawn(true, screenOpened, this);
            } else {
                if (reconnect.onlyTimeout() && !screenTextContains(screen,
                        "timeout", "timed out", "超时")) return;
                boolean kicked = screenTextContains(screen, "kicked", "kick", "banned",
                        "ban", "被踢", "踢出", "封禁");
                approved = reconnect.shouldReconnect(true, kicked, nanoClock.getAsLong());
            }
            if (approved && mcField(fScreen) == screen && inWorld() == playing) {
                screenClicked = true;
                if (!playing) {
                    reconnectPending = true;
                    pendingJoinCommand = reconnect.onJoinCommand();
                    if (reconnect.notifyOnRetry()) notify("Reconnecting...");
                }
                clickScreenButton(screen, button);
            }
        } catch (Throwable t) {
            warnOnce("screen action", t);
        }
    }

    private Object findScreenButton(Object screen, boolean death) throws ReflectiveOperationException {
        for (Field field : allFields(screen.getClass())) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            field.setAccessible(true);
            Object value = field.get(screen);
            if (!(value instanceof Iterable)) continue;
            Object match = null;
            for (Object button : (Iterable<?>) value) {
                if (button == null || !buttonVisible(button)) continue;
                String text = buttonLabel(button);
                if (text == null) continue;
                text = text.trim();
                boolean matches = death
                        ? "Respawn".equalsIgnoreCase(text) || "重生".equals(text)
                        : "Reconnect".equalsIgnoreCase(text) || "重新连接".equals(text)
                        || "重连".equals(text);
                if (!matches) continue;
                if (match != null) return null;
                match = button;
            }
            if (match != null) return match;
        }
        return null;
    }

    private static String buttonLabel(Object button) {
        for (Field f : allFields(button.getClass())) {
            if (f.getType() != String.class || Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(button);
                if (v instanceof String) return (String) v;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static boolean buttonVisible(Object button) {
        for (Field f : allFields(button.getClass())) {
            if (f.getType() != boolean.class || Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                if (!f.getBoolean(button)) return false;
            } catch (Throwable ignored) {
            }
        }
        return true;
    }

    private static void clickScreenButton(Object screen, Object button) throws ReflectiveOperationException {
        for (Class<?> type = screen.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                Class<?>[] params = method.getParameterTypes();
                if (params.length != 1 || method.getReturnType() != void.class) continue;
                if (!params[0].isAssignableFrom(button.getClass())) continue;
                method.setAccessible(true);
                method.invoke(screen, button);
                return;
            }
        }
    }

    private boolean screenTextContains(Object screen, String... needles) {
        StringBuilder text = new StringBuilder();
        for (Field field : allFields(screen.getClass())) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            try {
                field.setAccessible(true);
                if (field.getType() == String.class) {
                    Object value = field.get(screen);
                    if (value instanceof String) text.append(' ').append(value);
                    continue;
                }
                if (field.getType().isPrimitive() || field.getType().isEnum()
                        || Iterable.class.isAssignableFrom(field.getType())
                        || java.util.Map.class.isAssignableFrom(field.getType())) continue;
                Object value = field.get(screen);
                if (value == null) continue;
                if (mChatUnformatted != null && mChatUnformatted.getDeclaringClass().isInstance(value)) {
                    Object plain = mChatUnformatted.invoke(value);
                    if (plain instanceof String) text.append(' ').append(plain);
                }
            } catch (Throwable ignored) {
            }
        }
        String haystack = text.toString().toLowerCase(Locale.ROOT);
        for (String needle : needles) {
            if (needle != null && haystack.contains(needle.toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }

    private Object currentRenderViewEntity() {
        try {
            return fRenderViewEntity == null ? null : fRenderViewEntity.get(minecraft);
        } catch (Throwable t) {
            return null;
        }
    }

    private void setRenderViewEntity(Object entity) {
        try {
            if (fRenderViewEntity != null) fRenderViewEntity.set(minecraft, entity);
        } catch (Throwable ignored) {
        }
    }

    private void endCameraFrame() {
        if (!cameraViewInstalled) return;
        cameraViewInstalled = false;
        setRenderViewEntity(player());
    }

    private void deactivateCameraState() {
        cameraMode = 0;
        if (cameraViewInstalled) {
            cameraViewInstalled = false;
            setRenderViewEntity(player());
        }
    }

    private Object localGameProfile() {
        Object info = localPlayerInfo();
        if (info == null) return null;
        for (Field f : allFields(info.getClass())) {
            if (f.getType().getName().equals("com.mojang.authlib.GameProfile")) {
                try {
                    f.setAccessible(true);
                    Object value = f.get(info);
                    if (value != null) return value;
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    private Object ensureCameraEntity() {
        Object world = mcField(fWorld);
        Object player = player();
        if (world == null || player == null || ctCameraEntity == null || cameraEntityFailed) return null;
        if (cameraEntity != null && cameraEntityWorld == world) return cameraEntity;
        try {
            Object profile = localGameProfile();
            if (profile == null) { cameraEntityFailed = true; return null; }
            Object entity = ctCameraEntity.newInstance(world, profile);
            cameraEntity = entity;
            cameraEntityWorld = world;
            return entity;
        } catch (Throwable t) {
            cameraEntityFailed = true;
            warnOnce("camera entity", t);
            return null;
        }
    }

    private void setCameraPose(Object entity, double x, double y, double z,
                               double prevX, double prevY, double prevZ,
                               float yaw, float pitch, float prevYaw, float prevPitch) {
        try {
            if (fPosX != null) fPosX.setDouble(entity, x);
            if (fPosY != null) fPosY.setDouble(entity, y);
            if (fPosZ != null) fPosZ.setDouble(entity, z);
            if (fPrevPosX != null) fPrevPosX.setDouble(entity, prevX);
            if (fPrevPosY != null) fPrevPosY.setDouble(entity, prevY);
            if (fPrevPosZ != null) fPrevPosZ.setDouble(entity, prevZ);
            if (fYaw != null) fYaw.setFloat(entity, yaw);
            if (fPitch != null) fPitch.setFloat(entity, pitch);
            if (fPrevRotationYaw != null) fPrevRotationYaw.setFloat(entity, prevYaw);
            if (fPrevRotationPitch != null) fPrevRotationPitch.setFloat(entity, prevPitch);
        } catch (Throwable ignored) {
        }
    }

    private static float wrapDegrees(float angle) {
        float wrapped = angle % 360.0f;
        if (wrapped > 180.0f) wrapped -= 360.0f;
        if (wrapped <= -180.0f) wrapped += 360.0f;
        return wrapped;
    }

    private void resetPlayerView(float yaw, float pitch) {
        setYaw(yaw);
        setPitch(pitch);
        try {
            Object self = player();
            if (self != null && fPrevRotationYaw != null && fPrevRotationPitch != null) {
                fPrevRotationYaw.setFloat(self, yaw);
                fPrevRotationPitch.setFloat(self, pitch);
            }
        } catch (Throwable ignored) {
        }
    }

    private void updateCameraFeatures(boolean frame) {
        try {
            if (!inWorld()) {
                if (cameraMode != 0 || cameraViewInstalled) deactivateCameraState();
                freeCamWasActive = freeLookWasActive = rearviewWasActive = false;
                return;
            }
            Object player = player();
            if (player == null) return;
            FreeCamModule freeCam = enabled("freecam", FreeCamModule.class);
            FreeLookModule freeLook = enabled("freelook", FreeLookModule.class);
            RearviewModule rearview = enabled("rearview", RearviewModule.class);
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
                    double ex = playerX(), ey = playerY(), ez = playerZ();
                    freeCam.setPosition(ex, ey, ez);
                    freeCamLastX = freeCamPrevX = ex;
                    freeCamLastY = freeCamPrevY = ey;
                    freeCamLastZ = freeCamPrevZ = ez;
                }
                if (!frame && !OverlayRenderer.menuOpen) {
                    double forward = (pressed(fForwardKey) ? 1.0 : 0.0) - (pressed(fBackKey) ? 1.0 : 0.0);
                    double strafe = (pressed(fRightKey) ? 1.0 : 0.0) - (pressed(fLeftKey) ? 1.0 : 0.0);
                    double vertical = (pressed(fJumpKey) ? 1.0 : 0.0) - (pressed(fSneakKey) ? 1.0 : 0.0);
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
                freeLookCumYaw = freeLookCumPitch = 0.0f;
            }
            if (rearActive) rearviewWasActive = true;
            else if (rearviewWasActive) rearviewWasActive = false;
            int desired = 0;
            if (freeCamActive) desired = 1;
            else if (rearActive) desired = 2;
            else if (freeLookActive) desired = 3;
            if (desired == 0) {
                deactivateCameraState();
                return;
            }
            Object entity = ensureCameraEntity();
            if (entity == null) {
                deactivateCameraState();
                return;
            }
            cameraMode = desired;
            double x, y, z, prevX, prevY, prevZ;
            float camYaw, camPitch, prevYawValue, prevPitchValue;
            if (desired == 1) {
                double[] pos = freeCam.position();
                x = pos[0]; y = pos[1]; z = pos[2];
                prevX = freeCamPrevX; prevY = freeCamPrevY; prevZ = freeCamPrevZ;
                camYaw = yaw(); camPitch = pitch();
                prevYawValue = camYaw; prevPitchValue = camPitch;
            } else if (desired == 2) {
                double[] offset = rearview.cameraOffset(yaw());
                x = playerX() + offset[0];
                y = playerY() + offset[1];
                z = playerZ() + offset[2];
                prevX = x; prevY = y; prevZ = z;
                camYaw = rearview.cameraYaw(yaw());
                camPitch = rearview.cameraPitch(pitch());
                prevYawValue = camYaw; prevPitchValue = camPitch;
            } else {
                x = playerX(); y = playerY(); z = playerZ();
                prevX = x; prevY = y; prevZ = z;
                camYaw = freeLookViewYaw; camPitch = freeLookViewPitch;
                prevYawValue = camYaw; prevPitchValue = camPitch;
            }
            setCameraPose(entity, x, y, z, prevX, prevY, prevZ, camYaw, camPitch, prevYawValue, prevPitchValue);
            if (!frame) return;
            if (!cameraViewInstalled || currentRenderViewEntity() != entity) {
                setRenderViewEntity(entity);
                cameraViewInstalled = true;
            }
        } catch (Throwable t) {
            warnOnce("camera features", t);
            deactivateCameraState();
        }
    }

    private void freezePlayerForFreeCam() {
        setKey(fForwardKey, false);
        setKey(fBackKey, false);
        setKey(fLeftKey, false);
        setKey(fRightKey, false);
        setKey(fJumpKey, false);
        setKey(fSneakKey, false);
        setKey(fAttackKey, false);
        setKey(fUseKey, false);
    }

    /** Applies the Cape module's texture override to the local NetworkPlayerInfo entry. */
    private void applyCape() {
        try {
            if (!inWorld()) {
                restoreCape();
                return;
            }
            CapeModule cape = enabled("cape", CapeModule.class);
            if (cape == null || !cape.isEnabled(false) || !cape.isVisibleFor(false, true)) {
                restoreCape();
                return;
            }
            Object player = player();
            if (player == null || fLocationCape == null) {
                restoreCape();
                return;
            }
            Object info = localPlayerInfo();
            if (info == null) {
                restoreCape();
                return;
            }
            if (capeInfo != info) {
                restoreCape();
                capeInfo = info;
                try {
                    capeOriginalLocation = fLocationCape.get(info);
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
                fLocationCape.set(info, capeOriginalLocation);
                capeActiveLocation = null;
                capeActiveUrl = null;
                return;
            }
            String url = cape.textureUrlForPlayer(entityName(player));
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
            fLocationCape.set(info, location);
            capeActiveLocation = location;
            capeActiveUrl = url;
        } catch (Throwable t) {
            warnOnce("cape", t);
        }
    }

    private Object localPlayerInfo() {
        try {
            if (mGetNetHandler == null || fPlayerInfoMap == null) return null;
            Object self = player();
            if (self == null) return null;
            Method uuidMethod = UUID_METHODS.get(self.getClass()).method;
            if (uuidMethod == null) return null;
            Object uuid = uuidMethod.invoke(self);
            if (!(uuid instanceof UUID)) return null;
            Object handler = mGetNetHandler.invoke(minecraft);
            if (handler == null) return null;
            Object raw = fPlayerInfoMap.get(handler);
            if (!(raw instanceof Map)) return null;
            return ((Map<?, ?>) raw).get(uuid);
        } catch (Throwable t) {
            return null;
        }
    }

    private void restoreCape() {
        try {
            if (fLocationCape != null && capeInfo != null) fLocationCape.set(capeInfo, capeOriginalLocation);
        } catch (Throwable ignored) {
        }
        capeInfo = null;
        capeOriginalLocation = null;
        capeActiveLocation = null;
        capeActiveUrl = null;
    }

    private Object createCapeResourceLocation(String url) {
        try {
            Class<?> type = classFor(n.resourceLocationClass);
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
            Object manager = mGetTextureManager == null ? null : mGetTextureManager.invoke(minecraft);
            if (manager == null) return null;
            Class<?> textureClass = classFor(n.dynamicTextureClass);
            if (textureClass == null) return null;
            Constructor<?> ctor = textureClass.getConstructor(BufferedImage.class);
            ctor.setAccessible(true);
            Object texture = ctor.newInstance(CapeTint.apply(image, tint));
            Method load = null;
            for (Method candidate : manager.getClass().getMethods()) {
                if (!candidate.getName().equals(n.methodLoadTexture)) continue;
                Class<?>[] params = candidate.getParameterTypes();
                if (params.length == 2 && candidate.getReturnType() == boolean.class
                        && params[0].isInstance(resource) && params[1].isInstance(texture)) {
                    candidate.setAccessible(true);
                    load = candidate;
                    break;
                }
            }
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
        } catch (Throwable t) {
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

    /** Writes the Fullbright module's gamma into CB GameSettings and restores it on disable. */
    private void applyFullbright() {
        try {
            if (!gammaBound) {
                gammaBound = true;
                if (fGammaSetting == null && fSettings != null) {
                    fGammaSetting = field(fSettings.getType(), n.fieldGammaSetting);
                }
            }
            if (fGammaSetting == null || fSettings == null) return;
            Object gs = fSettings.get(minecraft);
            if (gs == null) return;
            dev.aac.core.state.AacModule fb = RootState.get().modules().get("fullbright");
            if (!(fb instanceof dev.aac.core.modules.FullbrightModule)) return;
            dev.aac.core.modules.FullbrightModule full = (dev.aac.core.modules.FullbrightModule) fb;
            float cur = fGammaSetting.getFloat(gs);
            if (Float.isNaN(originalGamma)) originalGamma = cur;
            if (full.isEnabled()) {
                float next = full.smoothGamma()
                        ? full.applySmoothGamma(cur, originalGamma)
                        : full.gammaToApply(originalGamma);
                fGammaSetting.setFloat(gs, next);
            } else if (full.restoreGamma() && cur != originalGamma) {
                fGammaSetting.setFloat(gs, originalGamma);
            }
        } catch (Throwable t) {
            warnOnce("fullbright gamma", t);
        }
    }

    private void applyVelocity() {
        VelocityModule velocity = enabled("velocity", VelocityModule.class);
        Object self = player();
        if (self == null) {
            lastHurtForVelocity = 0;
            return;
        }
        int hurt = playerHurtTime();
        boolean increased = hurt > lastHurtForVelocity && hurt > 0;
        lastHurtForVelocity = hurt;
        if (!increased || velocity == null || !velocity.shouldModify(this)) return;
        if (velocity.isOnlyWhileTargeting() && !hasTarget()) return;
        if (fMotionX == null || fMotionY == null || fMotionZ == null) return;
        try {
            double mx = fMotionX.getDouble(self), my = fMotionY.getDouble(self), mz = fMotionZ.getDouble(self);
            double[] out = velocity.modify(mx, mz, my);
            if (out == null || out.length < 3) return;
            if (Double.isFinite(out[0])) fMotionX.setDouble(self, out[0]);
            if (Double.isFinite(out[1])) fMotionZ.setDouble(self, out[1]);
            if (Double.isFinite(out[2])) fMotionY.setDouble(self, out[2]);
        } catch (Throwable t) {
            warnOnce("velocity motion", t);
        }
    }

    private void applyWorldTweaks() {
        AacModule tm = RootState.get().modules().get("timer");
        if (tm instanceof TimerModule && fTimer != null && fTimerSpeed != null) {
            try {
                Object timerObj = fTimer.get(minecraft);
                if (timerObj != null) {
                    TimerModule timer = (TimerModule) tm;
                    float mult = timer.isEnabled() ? timer.speedMultiplier(this) : 1.0f;
                    ScaffoldModule scaffold = enabled("scaffold", ScaffoldModule.class);
                    if (scaffold != null) mult *= scaffold.timerSpeed();
                    if (mult <= 0f) mult = 1.0f;
                    fTimerSpeed.setFloat(timerObj, mult);
                }
            } catch (Throwable t) {
                warnOnce("timer speed", t);
            }
        }
        Object world = mcField(fWorld);
        if (world == null) return;
        TimeChangerModule time = enabled("time_changer", TimeChangerModule.class);
        if (time != null && time.overridesTime() && (!time.onlyInWorld() || inWorld())) {
            int ticks = time.worldTime();
            if (ticks >= 0 && mSetWorldTime != null) {
                try {
                    mSetWorldTime.invoke(world, Long.valueOf(ticks));
                } catch (Throwable t) {
                    warnOnce("setWorldTime", t);
                }
            }
        }
        WeatherChangerModule weather = enabled("weather_changer", WeatherChangerModule.class);
        if (weather != null && weather.overridesWeather() && (!weather.onlyInWorld() || inWorld())) {
            int strength = weather.rainStrength();
            float rain = strength <= 0 ? 0f : (strength >= 20 ? 1f : 0.6f);
            float thunder = strength >= 20 ? 1f : 0f;
            try {
                if (mSetRainStrength != null) mSetRainStrength.invoke(world, Float.valueOf(rain));
                if (mSetThunderStrength != null) mSetThunderStrength.invoke(world, Float.valueOf(thunder));
            } catch (Throwable t) {
                warnOnce("weather strength", t);
            }
        }
    }

    private void applyTriggerBot() {
        TriggerBotModule trigger = enabled("triggerbot", TriggerBotModule.class);
        if (trigger == null || !gameplayActive()) return;
        Object target = currentTarget();
        if (target != null && trigger.isPlayersOnly()
                && (entityPlayerType == null || !entityPlayerType.isInstance(target))) {
            target = null;
        }
        if (target != null && trigger.isWeaponOnly() && !heldWeapon()) target = null;
        double distance = 0.0;
        if (target != null) {
            try {
                distance = distanceBetween(player(), target);
            } catch (Throwable t) {
                target = null;
            }
        }
        trigger.onTarget(target != null, distance, RootState.get().ticks());
        if (trigger.isEnabled() && lastLeftClickTick != tickCount() && trigger.shouldAttack(this)) {
            leftClick();
        }
    }

    private void applySilentAura() {
        SilentAuraModule aura = enabled("silent_aura", SilentAuraModule.class);
        if (aura == null) {
            silentAttackGate.reset();
            return;
        }
        if (!gameplayActive()) return;
        Object self = player();
        Object world = mcField(fWorld);
        if (self == null || world == null) return;
        boolean playersOnly = aura.setting("players_only") != null && aura.setting("players_only").asBool();
        Iterable<?> raw = null;
        if (playersOnly && fPlayers != null) {
            try {
                Object value = fPlayers.get(world);
                if (value instanceof Iterable) raw = (Iterable<?>) value;
            } catch (Throwable ignored) {
            }
        }
        if (raw == null) {
            ensureWorld();
            if (fWorldEntities != null) {
                try {
                    Object value = fWorldEntities.get(world);
                    if (value instanceof Iterable) raw = (Iterable<?>) value;
                } catch (Throwable ignored) {
                }
            }
        }
        if (raw == null) return;
        Class<?> living = classFor(n.livingBaseClass);
        double ex = eyeX(), ey = eyeY(), ez = eyeZ();
        List<SilentAuraModel.Target> picks = new ArrayList<SilentAuraModel.Target>();
        List<Object> entities = new ArrayList<Object>();
        for (Object entity : raw) {
            if (entity == null || entity == self) continue;
            if (living != null && !living.isInstance(entity)) continue;
            boolean isPlayer = entityPlayerType != null && entityPlayerType.isInstance(entity);
            if (playersOnly && !isPlayer) continue;
            if (entityDead(entity)) continue;
            if (!aura.aimsInvisible() && entityInvisible(entity)) continue;
            if (!aura.hitsThroughWalls() && !entitySeen(self, entity)) continue;
            double x = readDouble(fPosX, entity);
            double y = readDouble(fPosY, entity);
            double z = readDouble(fPosZ, entity);
            double height = fHeight == null ? 1.8 : readFloat(fHeight, entity);
            if (!(height > 0) || !Float.isFinite((float) height)) height = 1.8;
            double health = readHealth(entity, 20f);
            picks.add(new SilentAuraModel.Target(entityName(entity), x, y + height * 0.5, z,
                    health, isPlayer));
            entities.add(entity);
        }
        if (picks.isEmpty()) return;
        SilentAuraModel.Target[] arr = picks.toArray(new SilentAuraModel.Target[0]);
        double range = aura.setting("range").asNumber();
        double fov = aura.setting("fov").asNumber();
        SilentAuraModel.Target best = SilentAuraModel.pick(arr, ex, ey, ez, yaw(), pitch(), range, fov);
        if (best == null) return;
        int index = 0;
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] == best) {
                index = i;
                break;
            }
        }
        Object target = entities.get(index);
        if (mAttackEntity == null) return;
        try {
            double dx = best.x - ex, dy = best.y - ey, dz = best.z - ez;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (!aura.shouldAttack(best.name, best.x, best.y, best.z, best.health, best.player,
                    ex, ey, ez, yaw(), pitch(), this)) return;
            long attackTick = tickCount();
            if (!silentAttackGate.ready(attackTick)) return;
            silentAttackGate.accept(attackTick, aura.attackDelayTicks());
            Object controller = fController == null ? null : fController.get(minecraft);
            if (controller == null) return;
            Object look = null;
            if (aura.rotationSilent()) {
                float[] rot = aura.aimRotation(best.x, best.y, best.z, ex, ey, ez, yaw(), pitch(), this);
                bindSilentRotation();
                boolean onGround = fOnGround != null && onGround(self);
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
                    lastLeftClickTick = tickCount();
                }
            });
            silentAuraBurst.tick(new PacketBurstQueue.PacketSender() {
                @Override public void send(Object packet) { sendSilentRotationPacket(packet); }
            });
            applySilentAutoBlock(target, distance);
        } catch (Throwable t) {
            warnOnce("silent_aura attack", t);
        }
    }

    private void applyCrosshairCombat() {
        AntiFireballModule fireball = enabled("anti_fireball", AntiFireballModule.class);
        SilentAuraModule aura = enabled("silent_aura", SilentAuraModule.class);
        if ((fireball == null && aura == null) || !gameplayActive()
                || lastLeftClickTick == tickCount()) return;
        Object self = player();
        Object target = currentTarget();
        if (self == null || target == null || target == self) return;
        if (entityDead(target)) return;
        if (fireball != null && fireballType != null && fireballType.isInstance(target)) {
            if (fireball.isWeaponOnly() && !heldWeapon()) return;
            if (!fireball.hitsThroughWalls() && !entitySeen(self, target)) return;
            if (fMotionX == null || fMotionY == null || fMotionZ == null) return;
            try {
                double tx = readDouble(fPosX, target);
                double ty = readDouble(fPosY, target);
                double tz = readDouble(fPosZ, target);
                double vx = fMotionX.getDouble(target), vy = fMotionY.getDouble(target),
                        vz = fMotionZ.getDouble(target);
                double dx = eyeX() - tx, dy = eyeY() - ty, dz = eyeZ() - tz;
                if (!(dx * vx + dy * vy + dz * vz > 0)) return;
                double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (fireball.shouldAttack(distance, speed, this) && currentTarget() == target) {
                    leftClick();
                }
            } catch (Throwable t) {
                warnOnce("anti_fireball", t);
            }
            return;
        }
        if (aura == null || mAttackEntity != null) return;
        if (!aura.aimsInvisible() && entityInvisible(target)) return;
        if (!aura.hitsThroughWalls() && !entitySeen(self, target)) return;
        boolean isPlayer = entityPlayerType != null && entityPlayerType.isInstance(target);
        double health = readHealth(target, -1f);
        if (!(health > 0)) return;
        try {
            if (isPlayer && !(enemyDistance(target) > 0)) return;
            double tx = readDouble(fPosX, target), ty = readDouble(fPosY, target),
                    tz = readDouble(fPosZ, target);
            double height = fHeight == null ? 1.8 : readFloat(fHeight, target);
            if (!(height > 0) || !Float.isFinite((float) height)) height = 1.8;
            if (aura.shouldAttack(entityName(target), tx, ty + height * 0.5, tz, health, isPlayer,
                    eyeX(), eyeY(), eyeZ(), yaw(), pitch(), this) && currentTarget() == target) {
                leftClick();
            }
        } catch (Throwable t) {
            warnOnce("crosshair combat", t);
        }
    }

    private void applyBridgeAssist(boolean active) {
        BridgeAssistModule assist = active ? enabled("bridge_assist", BridgeAssistModule.class) : null;
        if (assist == null) return;
        if (!assist.shouldSneak(onGround(player()), backKeyDown(), forwardKeyDown(), this)) return;
        if (!isSneaking()) {
            setSneaking(true);
            autoSneaking = isSneaking();
        }
    }

    private void applyNoJumpDelay(boolean active) {
        NoJumpDelayModule module = active ? enabled("no_jump_delay", NoJumpDelayModule.class) : null;
        if (module == null || !jumpKeyDown() || !module.canJump(this)) return;
        jump();
    }

    private void applyJumpReset(boolean active) {
        JumpResetModule module = active ? enabled("jump_reset", JumpResetModule.class) : null;
        if (module == null || fHurtTime == null || fOnGround == null || player() == null) return;
        int hurt = playerHurtTime();
        if (hurt > 0 && hurt >= 9
                && module.shouldJump(forwardKeyDown(), onGround(player()), this)) {
            jump();
        }
    }

    private void applyBacktrack(boolean active) {
        BacktrackModule module = active ? enabled("backtrack", BacktrackModule.class) : null;
        if (module == null) return;
        if (module.isOnlyWhileTargeting() && currentTarget() == null) return;
        if (module.isWeaponOnly() && !heldWeapon()) return;
        Object target = currentTarget();
        if (target == null) return;
        module.record(nanoClock.getAsLong(), readDouble(fPosX, target), readDouble(fPosY, target),
                readDouble(fPosZ, target));
    }

    private void applyPitchLock(boolean active) {
        PitchLockModule module = active ? enabled("pitch_lock", PitchLockModule.class) : null;
        if (module == null) return;
        float current = pitch();
        float locked = module.applyPitch(current);
        if (locked != current) setPitch(locked);
    }

    private void applyStrafe(boolean active) {
        StrafeModule strafe = active ? enabled("strafe", StrafeModule.class) : null;
        if (strafe == null) return;
        if (fOnGround == null || fYaw == null || fMotionX == null || fMotionZ == null
                || fForwardKey == null || fBackKey == null || fLeftKey == null || fRightKey == null) return;
        Object self = player();
        if (self == null || onGround(self)) return;
        if (fSneakKey != null && pressed(fSneakKey)) return;
        int forward = Boolean.compare(pressed(fForwardKey), pressed(fBackKey));
        int side = Boolean.compare(pressed(fLeftKey), pressed(fRightKey));
        if (forward == 0 && side == 0) return;
        double[] input = strafe.adjustMotion(forward, side);
        if (input == null || input.length < 2 || (input[0] == forward && input[1] == side)) return;
        try {
            float yawValue = fYaw.getFloat(self);
            if (!Float.isFinite(yawValue)) return;
            double base = 0.02; // vanilla default jumpMovementFactor
            double[] motion = StrafeMath.accelerate(fMotionX.getDouble(self), fMotionZ.getDouble(self),
                    input[0] - forward, input[1] - side, yawValue, 1.0, base / Math.hypot(forward, side));
            if (motion == null || motion.length < 2 || !Double.isFinite(motion[0]) || !Double.isFinite(motion[1])) return;
            fMotionX.setDouble(self, motion[0]);
            fMotionZ.setDouble(self, motion[1]);
        } catch (Throwable t) {
            warnOnce("strafe motion", t);
        }
    }

    /** Scaffold / BlockIn: click the aimed block face when it creates a target placement. */
    private boolean applyBlockPlace(boolean active) throws ReflectiveOperationException {
        if (!active || OverlayRenderer.menuOpen || mcField(fScreen) != null) return false;
        ScaffoldModule scaffold = enabled("scaffold", ScaffoldModule.class);
        BlockInModule surround = enabled("block_in", BlockInModule.class);
        if (scaffold == null && surround == null) return false;
        if (lastRightClickTick == tickCount() || attackKeyDown() || useKeyDown()) return false;
        if (usingItem()) return false;
        if (blockOverlayTarget() == null) return false;
        int[] dest = placementDestination();
        if (dest == null) return false;
        double x = playerX(), y = playerY(), z = playerZ();
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return false;
        int[] below = ScaffoldModule.blockBelow(x, y, z);
        int dx = dest[0] - below[0];
        int dy = dest[1] - below[1];
        int dz = dest[2] - below[2];
        boolean under = scaffold != null && dy == 0;
        if (under && (dx != 0 || dz != 0)) {
            under = matchesOffset(dx, dz, ScaffoldModule.expandOffsets(scaffold.setting("expand").asInt()));
        }
        int[] around = surround == null ? null : surround.orderedOffsets();
        boolean beside = around != null && dy == 1 && matchesOffset(dx, dz, around);
        if (!under && !beside) return false;
        boolean useScaffold = under && scaffold.shouldPlace(this);
        if (useScaffold && scaffold.isTowerMode() && !scaffold.towerEnabled()) return false;
        if (!useScaffold && !(beside && surround.shouldPlace(this))) return false;
        boolean autoSwitch = useScaffold ? scaffold.autoSwitch()
                : surround != null && surround.autoSwitch();
        int slot;
        if (!autoSwitch) {
            if (!holdingBlock()) return false;
            slot = selectedSlot();
        } else {
            slot = findHotbarBlockSlot();
        }
        if (slot < 0) return false;
        if (useScaffold && scaffold.rotationStatic()) {
            double[] face = ScaffoldModule.facingYawPitch(x, y, z, dest[0], dest[1], dest[2]);
            setPitch((float) face[1]);
        }
        if (selectedSlot() != slot) setSelectedSlot(slot);
        if (fInventory != null && fCurrentItem != null) {
            Object inv = fInventory.get(player());
            if (inv == null || fCurrentItem.getInt(inv) != slot) return false;
        }
        rightClick();
        boolean placed = lastRightClickTick == tickCount();
        if (placed && useScaffold && scaffold.swingEnabled()) swing();
        return placed;
    }

    private int[] placementDestination() {
        if (fSideHit == null || mHitPos == null || fHitResult == null) return null;
        try {
            Object hit = mcField(fHitResult);
            if (hit == null) return null;
            Object pos = mHitPos.invoke(hit);
            int[] base = blockPos(pos);
            if (base == null) return null;
            Object side = fSideHit.get(hit);
            if (!(side instanceof Enum)) return null;
            String name = ((Enum<?>) side).name();
            if ("UP".equals(name)) base[1]++;
            else if ("DOWN".equals(name)) base[1]--;
            else if ("NORTH".equals(name)) base[2]--;
            else if ("SOUTH".equals(name)) base[2]++;
            else if ("WEST".equals(name)) base[0]--;
            else if ("EAST".equals(name)) base[0]++;
            else return null;
            return base;
        } catch (Throwable t) {
            return null;
        }
    }

    private int findHotbarBlockSlot() {
        try {
            if (blockItemClass == null || fInventory == null || fMainInventory == null || fItem == null) return -1;
            Object self = player();
            if (self == null) return -1;
            Object inventory = fInventory.get(self);
            if (inventory == null) return -1;
            Object raw = fMainInventory.get(inventory);
            if (!(raw instanceof Object[])) return -1;
            Object[] stacks = (Object[]) raw;
            for (int slot = 0; slot < 9 && slot < stacks.length; slot++) {
                Object stack = stacks[slot];
                if (stack == null || (fStackSize != null && fStackSize.getInt(stack) <= 0)) continue;
                Object item = fItem.get(stack);
                if (item != null && blockItemClass.isInstance(item)) return slot;
            }
        } catch (Throwable t) {
            return -1;
        }
        return -1;
    }

    private static boolean matchesOffset(int dx, int dz, int[] offsets) {
        if (offsets == null) return false;
        for (int i = 0; i + 1 < offsets.length; i += 2) {
            if (offsets[i] == dx && offsets[i + 1] == dz) return true;
        }
        return false;
    }

    /** MLG: switch to a water bucket and place it on the block directly below while falling. */
    private boolean applyMLG(boolean active) {
        if (!active || OverlayRenderer.menuOpen || mcField(fScreen) != null) return false;
        MLGModule mlg = enabled("mlg", MLGModule.class);
        if (mlg == null || lastRightClickTick == tickCount()) return false;
        Object self = player();
        if (self == null || fOnGround == null || fFallDistance == null || fMotionY == null) return false;
        if (onGround(self)) {
            if (mlgPickupPending) {
                mlgPickupPending = false;
                rightClick();
            }
            return false;
        }
        double fall = readNumeric(fFallDistance, self);
        double vy = readNumeric(fMotionY, self);
        if (!Double.isFinite(fall) || fall < mlg.setting("min_fall").asNumber()) return false;
        if (!Double.isFinite(vy) || vy >= 0) return false;
        if (useKeyDown() || attackKeyDown()) return false;
        int[] target = blockOverlayTarget();
        if (target == null) return false;
        double px = playerX(), py = playerY(), pz = playerZ();
        if (!Double.isFinite(px) || !Double.isFinite(py) || !Double.isFinite(pz)) return false;
        if (target[0] != Math.floor(px) || target[2] != Math.floor(pz)
                || target[1] >= Math.floor(py)) return false;
        if (fInventory == null || fMainInventory == null || fCurrentItem == null
                || fStackSize == null || fItem == null || mItemId == null) return false;
        try {
            Object inventory = fInventory.get(self);
            if (inventory == null) return false;
            Object raw = fMainInventory.get(inventory);
            if (!(raw instanceof Object[]) || ((Object[]) raw).length < 9) return false;
            Object[] stacks = (Object[]) raw;
            for (int slot = 0; slot < 9; slot++) {
                if (!mlg.autoSwitch() && slot != selectedSlot()) continue;
                Object stack = stacks[slot];
                if (stack == null || fStackSize.getInt(stack) <= 0) continue;
                Object item = fItem.get(stack);
                if (item == null) continue;
                Object id = mItemId.invoke(null, item);
                if (!(id instanceof Number) || ((Number) id).intValue() != 326) continue;
                if (!mlg.shouldMLG(false, fall, true, this)) return false;
                int previous = selectedSlot();
                float previousPitch = pitch();
                boolean straightForward = forwardKeyDown() && !backKeyDown();
                float aimPitch = mlg.nextAimPitch(straightForward);
                Object silentLook = null;
                if (mlg.silentAim()) {
                    bindSilentRotation();
                    silentLook = silentRotation.look(yaw(), aimPitch, onGround(self));
                } else if (aimPitch >= 60.0f && aimPitch <= 90.0f && fPitch != null) {
                    setPitch(aimPitch);
                }
                boolean placed = false;
                try {
                    if (silentLook != null) sendSilentRotationPacket(silentLook);
                    if (selectedSlot() != slot) setSelectedSlot(slot);
                    if (fCurrentItem.getInt(inventory) != slot) return false;
                    rightClick();
                    placed = lastRightClickTick == tickCount();
                    if (placed && mlg.pickupWater()) mlgPickupPending = true;
                } finally {
                    if (!mlg.silentAim()
                            && (mlg.restoreRotation() || !mlg.staticMode()) && fPitch != null) {
                        setPitch(previousPitch);
                    }
                    if (player() == self && selectedSlot() == slot
                            && (!placed || !mlg.pickupWater())) setSelectedSlot(previous);
                }
                return placed;
            }
        } catch (Throwable t) {
            warnOnce("mlg bucket", t);
        }
        return false;
    }

    private static double readNumeric(Field f, Object on) {
        try {
            Object v = f == null || on == null ? null : f.get(on);
            return v instanceof Number ? ((Number) v).doubleValue() : 0.0;
        } catch (Throwable t) {
            return 0.0;
        }
    }

    private void applyNoFall(boolean active) {
        NoFallModule module = active ? enabled("no_fall", NoFallModule.class) : null;
        Object self = player();
        if (module == null || self == null || fFallDistance == null || fOnGround == null) return;
        try {
            double fall = fFallDistance.getDouble(self);
            if (module.shouldReset(onGround(self), fall, this)) {
                fFallDistance.setDouble(self, 0.0);
            }
        } catch (Throwable t) {
            warnOnce("no_fall reset", t);
        }
    }

    private void applyAntiVoid(boolean active) {
        AntiVoidModule module = active ? enabled("anti_void", AntiVoidModule.class) : null;
        Object self = player();
        if (module == null || self == null || fOnGround == null) return;
        double vy = fMotionY == null ? 0.0 : readDouble(fMotionY, self);
        if (module.shouldSave(onGround(self), playerY(), vy, this)) jump();
    }

    private void applyAutoBlock(boolean active) {
        AutoBlockModule module = active ? enabled("auto_block", AutoBlockModule.class) : null;
        tickAutoBlockState(module);
        if (module == null || tickCount() < nextUseTick) return;
        Object target = currentTarget();
        double distance = 0.0;
        if (target != null && target != player()) {
            if (module.isPlayersOnly()
                    && (entityPlayerType == null || !entityPlayerType.isInstance(target))) {
                target = null;
            } else {
                try {
                    distance = distanceBetween(player(), target);
                } catch (Throwable t) {
                    distance = 0.0;
                }
            }
        }
        applyAutoBlockDecision(module, target, distance, heldSword());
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

    void releaseMenuKeys() {
        releaseSneak();
        releaseUse();
        // These releases can restore physical keys. Clear both held and queued presses last.
        if (mUnPressAllKeys != null) {
            try {
                mUnPressAllKeys.invoke(null);
            } catch (ReflectiveOperationException e) {
                warnOnce("menu key release", e);
            }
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
        AutoWeaponModule weapon = enabled("auto_weapon", AutoWeaponModule.class);
        boolean consume = gap != null || heal != null || pot != null || eat != null
                || itemUse != null || debuff != null || pearl != null;
        if (tool == null && swapBackToolSlot >= 0) restoreToolSwapBack();
        if ((!consume && weapon == null && tool == null) || tickCount() < nextUseTick || useKeyDown()) return;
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
        String[] names = new String[9];
        int[] kinds = weapon == null ? null : new int[9];
        double[] damage = weapon == null ? null : new double[9];
        String gappleFilter = gap == null ? "" : gap.gappleFilter();
        String foodFilter = eat == null ? "" : eat.foodFilter();
        String potionFilter = pot == null ? "" : pot.potionFilter();
        boolean preferSaturated = eat != null && eat.preferSaturated();
        double bestSaturation = -1.0;
        // Prefer the held stack. Only AutoItem matches arbitrary display text.
        for (int i = 0; (consume || weapon != null || tool != null) && i < 9; i++) {
            int slot = (current + i) % 9;
            Object stack = stacks[slot];
            if (stack == null || fStackSize.getInt(stack) <= 0) continue;
            Object item = fItem.get(stack);
            int id = (Integer) mItemId.invoke(null, item);
            names[slot] = itemName(stack, id);
            if (id == 322) {
                if ((gap != null || heal != null) && matchesFilter(names[slot], gappleFilter)
                        && apple < 0) {
                    apple = slot;
                }
            } else if (id == 368 && pearl != null) {
                if (pearlSlot < 0) pearlSlot = slot;
                pearls += fStackSize.getInt(stack);
            } else if (id == 373) {
                if (heal == null && pot == null && debuff == null) continue;
                int effect = singleEffect(item, stack);
                boolean throwable = fDamage != null && (fDamage.getInt(stack) & 0x4000) != 0;
                String effectName = potionEffectName(effect);
                if (isHealingPotionEffect(effect)) {
                    if (heal != null && potion < 0) potion = slot;
                    if (pot != null && throwable && splash < 0
                            && matchesFilter(names[slot] + " " + effectName, potionFilter)) {
                        splash = slot;
                    }
                } else if (debuff != null && throwable && debuffSlot < 0 && debuffName(effect) != null) {
                    debuffSlot = slot;
                    debuffName = debuffName(effect);
                }
            } else if (eat != null && foodType != null && foodType.isInstance(item)) {
                if (!matchesFilter(names[slot], foodFilter)) continue;
                double saturation = foodSaturation(id);
                if (food < 0 || (preferSaturated && saturation > bestSaturation)) {
                    food = slot;
                    bestSaturation = saturation;
                }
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
            if (gap != null && apple >= 0 && gap.shouldEat(health, apples, this)) {
                useSlot(gap, apple);
                return;
            }
            if (heal != null) {
                int potionMode = heal.setting("mode").asMode();
                int primary = potionMode == 0 ? potion : apple;
                int fallback = potionMode == 0 ? apple : potion;
                int primaryCount = potionMode == 0 ? potions : apples;
                int fallbackCount = potionMode == 0 ? apples : potions;
                int minCount = heal.setting("min_count").asInt();
                if (heal.shouldHeal(health, potions, apples, this)) {
                    int chosen;
                    if (primary >= 0 && primaryCount >= minCount) {
                        chosen = primary;
                    } else if (heal.allowFallback() && fallback >= 0 && fallbackCount >= minCount) {
                        chosen = fallback;
                    } else {
                        chosen = -1;
                    }
                    if (chosen >= 0) {
                        useSlot(heal, chosen);
                        return;
                    }
                }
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
                if (slot < 0) {
                    String fallbackKeyword = itemUse.fallbackItem();
                    if (fallbackKeyword != null && !fallbackKeyword.trim().isEmpty()) {
                        slot = findMatchingHotbarSlot(names, fallbackKeyword);
                    }
                }
                boolean heldPrimary = matchesItem(names[current], keyword);
                boolean heldFallback = slot >= 0 && names[slot] != null
                        && matchesItem(names[current], itemUse.fallbackItem());
                if (slot >= 0 && !heldPrimary && !heldFallback
                        && itemUse.shouldUse(names[current], health, true, this)) {
                    useSlot(itemUse, slot);
                    return;
                }
            }
            if (debuffSlot >= 0 && shouldDebuff(debuff, debuffName, health)) {
                if (!debuff.onlyWhenHolding() || debuffSlot == current) {
                    useSlot(debuff, debuffSlot);
                    return;
                }
            }
            if (pearlSlot >= 0 && shouldPearl(pearl, pearls)) {
                if (pearl.autoSwitch() || pearlSlot == current) {
                    useSlot(pearl, pearlSlot);
                    return;
                }
            }
        }
        if (tool != null && selectTool(tool, stacks, current, names)) return;
        if (weapon != null) {
            if (weapon.isOnlyWhileTargeting() && !hasTarget()) return;
            int best = weapon.bestSlot(kinds, damage, current);
            if (weapon.shouldSwitch(best, current, this)) setSelectedSlot(best);
        }
    }

    static boolean matchesFilter(String name, String filter) {
        if (filter == null || filter.trim().isEmpty()) return true;
        String normalized = normalizeItem(name);
        String raw = name == null ? "" : name.toLowerCase(Locale.ROOT);
        for (String token : filter.toLowerCase(Locale.ROOT).split("[,\\s]+")) {
            String wanted = normalizeItem(token);
            if (wanted.isEmpty() || "_".equals(wanted)) continue;
            if (normalized.contains(wanted) || raw.contains(token)) return true;
        }
        return false;
    }

    private static boolean isHealingPotionEffect(int effect) {
        return effect == 6 || effect == 10;
    }

    static String potionEffectName(int effect) {
        switch (effect) {
            case 1: return "speed swiftness";
            case 2: return "slowness";
            case 3: return "haste";
            case 4: return "mining_fatigue";
            case 5: return "strength";
            case 6: return "healing instant_health";
            case 7: return "harming";
            case 8: return "jump_boost";
            case 9: return "nausea";
            case 10: return "regeneration";
            case 11: return "resistance";
            case 12: return "fire_resistance";
            case 13: return "water_breathing";
            case 14: return "invisibility";
            case 15: return "blindness";
            case 16: return "night_vision";
            case 17: return "hunger";
            case 18: return "weakness";
            case 19: return "poison";
            case 20: return "wither";
            case 21: return "health_boost";
            case 22: return "absorption";
            case 23: return "saturation";
            default: return "";
        }
    }

    static double foodSaturation(int id) {
        switch (id) {
            case 260: return 2.4;
            case 282: return 7.2;
            case 297: return 6.0;
            case 319: return 1.8;
            case 320: return 12.8;
            case 349: return 0.4;
            case 350: return 6.0;
            case 355: return 0.4;
            case 360: return 1.2;
            case 363: return 1.8;
            case 364: return 12.8;
            case 365: return 1.2;
            case 366: return 7.2;
            case 367: return 0.8;
            case 375: return 3.2;
            case 391: return 3.6;
            case 392: return 0.6;
            case 393: return 6.0;
            case 400: return 4.8;
            default: return 0.0;
        }
    }

    private void applyChestStealer() throws ReflectiveOperationException {
        ChestStealerModule chest = enabled("chest_stealer", ChestStealerModule.class);
        if (chest == null || !inWorld()) return;
        Object self = player();
        Object screen = mcField(fScreen);
        if (self == null || screen == null || stackClass == null) return;
        if (fInventory == null || fController == null || fWindowId == null
                || fPlayerContainer == null || mWindowClick == null) return;
        Object container = screenContainer(screen);
        if (container == null || container == fPlayerContainer.get(self)) return;
        Object controller = fController.get(minecraft);
        Object inventory = fInventory.get(self);
        if (controller == null || inventory == null) return;
        List<?> slots = containerSlots(container);
        if (slots == null || slots.isEmpty()) return;
        Method getStack = slotStackMethod(slots.get(0).getClass());
        if (getStack == null) return;
        int windowId = fWindowId.getInt(container);
        int[] values = new int[slots.size()];
        for (int i = 0; i < slots.size(); i++) {
            Object slot = slots.get(i);
            if (slot == null || slotReferences(slot, inventory)) continue;
            Object stack = getStack.invoke(slot);
            if (stack == null || (fStackSize != null && fStackSize.getInt(stack) <= 0)) continue;
            int id = itemId(stack);
            String name = itemName(stack, id);
            if (!matchesFilter(name, chest.itemFilter())) continue;
            String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
            values[i] = lower.contains("diamond") || lower.contains("iron_") || lower.contains("gold_")
                    || lower.contains("golden_apple") || lower.contains("ender_pearl")
                    || lower.contains("emerald") || lower.contains("potion") ? 10 : 1;
        }
        int slot = chest.nextSlot(values, 0, this);
        if (slot < 0 || slot >= slots.size() || values[slot] <= 0) return;
        mWindowClick.invoke(controller, windowId, slot, 0, 1, self);
    }

    private Object screenContainer(Object screen) {
        if (screen == null || fOpenContainer == null) return null;
        Class<?> containerType = fOpenContainer.getType();
        for (Field f : allFields(screen.getClass())) {
            if (Modifier.isStatic(f.getModifiers()) || !containerType.isAssignableFrom(f.getType())) continue;
            try {
                f.setAccessible(true);
                Object value = f.get(screen);
                if (value != null) return value;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private List<?> containerSlots(Object container) {
        if (container == null || stackClass == null) return null;
        for (Field f : allFields(container.getClass())) {
            if (Modifier.isStatic(f.getModifiers()) || !java.util.List.class.isAssignableFrom(f.getType())) continue;
            try {
                f.setAccessible(true);
                Object list = f.get(container);
                if (!(list instanceof List) || ((List<?>) list).isEmpty()) continue;
                Object first = ((List<?>) list).get(0);
                if (first != null && slotStackMethod(first.getClass()) != null) return (List<?>) list;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private Method slotStackMethod(Class<?> slotClass) {
        if (slotClass == null || stackClass == null) return null;
        for (Class<?> c = slotClass; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                for (Method m : c.getDeclaredMethods()) {
                    if (m.getParameterTypes().length == 0 && m.getReturnType() == stackClass) {
                        m.setAccessible(true);
                        return m;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static boolean slotReferences(Object slot, Object inventory) {
        for (Field f : allFields(slot.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                if (f.get(slot) == inventory) return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private void applyInventoryManagement() {
        if (!inWorld()) return;
        AutoArmorModule armor = enabled("auto_armor", AutoArmorModule.class);
        ArmorSwitchModule swap = enabled("armor_switch", ArmorSwitchModule.class);
        RefillModule refill = enabled("refill", RefillModule.class);
        InventoryManagerModule manager = enabled("inventory_manager", InventoryManagerModule.class);
        InventoryCleanerModule cleaner = enabled("inventory_cleaner", InventoryCleanerModule.class);
        if (armor == null && swap == null && refill == null && manager == null && cleaner == null) return;
        Object self = player();
        Object screen = mcField(fScreen);
        if (self == null || screen == null) return;
        if (fInventory == null || fMainInventory == null || fOpenContainer == null
                || fPlayerContainer == null || fWindowId == null || mWindowClick == null
                || fController == null) return;
        try {
            Object container = fOpenContainer.get(self);
            if (container == null || container != fPlayerContainer.get(self)
                    || !screenShowsContainer(screen, container)) return;
            Object inventory = fInventory.get(self);
            if (inventory == null) return;
            Object raw = fMainInventory.get(inventory);
            if (!(raw instanceof Object[]) || ((Object[]) raw).length < 36) return;
            manageInventory(inventory, (Object[]) raw, armor, swap, refill, manager, cleaner);
        } catch (Throwable t) {
            warnOnce("inventory access", t);
        }
    }

    private boolean screenShowsContainer(Object screen, Object container) {
        for (Field f : allFields(screen.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            try {
                if (!f.getType().isInstance(container)) continue;
                f.setAccessible(true);
                if (f.get(screen) == container) return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    // CB 2026.11.0's controller method is (windowId, slot, button, mode, player), and its
    // player container uses vanilla 1.8.9 slots: armor 5-8, inventory 9-35, hotbar 36-44.
    // Only touch the player's own container while a GUI showing it is open.
    private boolean manageInventory(Object inventory, Object[] stacks,
                                    AutoArmorModule armor, ArmorSwitchModule swap,
                                    RefillModule refill, InventoryManagerModule manager,
                                    InventoryCleanerModule cleaner) {
        if (armor == null && swap == null && refill == null && manager == null && cleaner == null) {
            return false;
        }
        if (inventory == null || stacks == null || stacks.length < 36
                || fStackSize == null || fItem == null || mItemId == null
                || fOpenContainer == null || fPlayerContainer == null || fWindowId == null
                || mWindowClick == null || fController == null || fInventory == null) return false;
        Object self = player();
        Object screen = mcField(fScreen);
        if (self == null || screen == null) return false;
        try {
            Object container = fOpenContainer.get(self);
            if (container == null || container != fPlayerContainer.get(self)
                    || !screenShowsContainer(screen, container)
                    || fInventory.get(self) != inventory) return false;
            Object controller = fController.get(minecraft);
            if (controller == null) return false;
            int windowId = fWindowId.getInt(container);
            Object rawArmor = fArmor == null ? null : fArmor.get(inventory);
            if ((armor != null || swap != null) && rawArmor instanceof Object[]
                    && ((Object[]) rawArmor).length >= 4) {
                if (equipArmor(screen, windowId, self, container, controller, inventory,
                        stacks, (Object[]) rawArmor, armor, swap)) return true;
            }
            if (refill != null && refillHotbar(screen, windowId, self, container, controller,
                    inventory, stacks, refill)) return true;
            if (cleaner != null && cleanInventoryModule(screen, windowId, self, container,
                    controller, inventory, stacks, cleaner)) return true;
            if (manager != null && manageInventoryModule(screen, windowId, self, container,
                    controller, inventory, stacks, manager)) return true;
        } catch (Throwable t) {
            warnOnce("inventory click", t);
        }
        return false;
    }

    private boolean equipArmor(Object screen, int windowId, Object self, Object container,
                               Object controller, Object inventory, Object[] stacks,
                               Object[] equipped, AutoArmorModule armor, ArmorSwitchModule swap)
            throws ReflectiveOperationException {
        // Find the best candidate for a slot before consulting the module cooldown,
        // otherwise the first weaker candidate could consume it.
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
                    bestContainerSlot = containerSlotForInventoryIndex(i);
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
            if (clickWindow(screen, windowId, bestContainerSlot, 0, 1, self, container,
                    controller, inventory, true)) return true;
        }
        return false;
    }

    private boolean refillHotbar(Object screen, int windowId, Object self, Object container,
                                 Object controller, Object inventory, Object[] stacks,
                                 RefillModule module) throws ReflectiveOperationException {
        if (fDamage == null || fTag == null) {
            warnOnce("refill stack comparison", null);
            return false;
        }
        if (!windowStateValid(screen, windowId, self, container, controller, inventory, true)) {
            return false;
        }
        int threshold = module.setting("threshold").asInt();
        String itemFilter = module.itemFilter();
        String blacklist = module.blacklist();
        boolean preferFull = module.preferFullStacks();
        for (int key = 0; key < 9; key++) {
            Object held = stacks[key];
            if (held == null || !stackable(held)) continue;
            String heldName = itemName(held, itemId(held));
            if (!matchesFilter(heldName, itemFilter)) continue;
            if (blacklist != null && !blacklist.trim().isEmpty() && matchesFilter(heldName, blacklist)) continue;
            int size = fStackSize.getInt(held);
            if (size <= 0 || size >= threshold) continue;
            int[] counts = new int[36];
            int best = -1;
            for (int i = 9; i < 36; i++) {
                Object other = stacks[i];
                if (other == null) continue;
                int count = fStackSize.getInt(other);
                if (count > size && sameStack(held, other)) {
                    counts[i] = count;
                    if (best < 0 || (preferFull && count > counts[best])) best = i;
                }
            }
            if (best < 0 || !module.shouldRefill(size, this)) continue;
            int next = module.nextSlot(counts, "SMART".equals(module.mode()) ? best : 9, this);
            if (next < 9 || next >= 36 || counts[next] <= size) return false;
            if (clickWindow(screen, windowId, containerSlotForInventoryIndex(next), key, 2,
                    self, container, controller, inventory, true)) return true;
            return false;
        }
        return false;
    }

    private boolean stackable(Object stack) throws ReflectiveOperationException {
        if (mMaxStackSize != null && ((Number) mMaxStackSize.invoke(stack)).intValue() <= 1) {
            return false;
        }
        return !(mDamageable != null && (Boolean) mDamageable.invoke(stack)
                && fDamage != null && fDamage.getInt(stack) > 0);
    }

    private boolean sameStack(Object a, Object b) throws ReflectiveOperationException {
        if (a == null || b == null) return false;
        Object ia = fItem.get(a);
        Object ib = fItem.get(b);
        if (ia == null || ia != ib) return false;
        if (fDamage != null && fDamage.getInt(a) != fDamage.getInt(b)) return false;
        return fTag == null || Objects.equals(fTag.get(a), fTag.get(b));
    }

    private boolean manageInventoryModule(Object screen, int windowId, Object self,
            Object container, Object controller, Object inventory, Object[] stacks,
            InventoryManagerModule module) throws ReflectiveOperationException {
        long now = tickCount();
        if (!module.ready(now)) return false;
        for (int i = 9; i < 36; i++) {
            Object stack = stacks[i];
            if (stack == null) continue;
            int count = fStackSize.getInt(stack);
            if (count <= 0) continue;
            int id = itemId(stack);
            String name = normalizeItem(itemName(stack, id));
            double durability = durabilityPercent(stack);
            if (!module.shouldDrop(name, count, durability)) continue;
            if (clickWindow(screen, windowId, containerSlotForInventoryIndex(i), 1, 4,
                    self, container, controller, inventory, true)) {
                module.markAction(now);
                return true;
            }
            return false;
        }
        if (!module.shouldSort()) return false;
        List<SortEntry> entries = new ArrayList<SortEntry>();
        for (int i = 9; i < 36; i++) {
            Object stack = stacks[i];
            if (stack == null) continue;
            int count = fStackSize.getInt(stack);
            if (count <= 0) continue;
            int id = itemId(stack);
            String name = normalizeItem(itemName(stack, id));
            double durability = durabilityPercent(stack);
            String category = sortCategory(name, count, durability, module);
            entries.add(new SortEntry(i, new InventorySortModel.Item(name, category, count, durability)));
        }
        if (entries.size() < 2) return false;
        List<SortEntry> desired = new ArrayList<SortEntry>(entries);
        final String sortMode = module.sortMode();
        Collections.sort(desired, new Comparator<SortEntry>() {
            @Override public int compare(SortEntry left, SortEntry right) {
                if ("NAME".equals(sortMode)) {
                    int c = left.item.name.compareTo(right.item.name);
                    if (c != 0) return c;
                    return Integer.compare(right.item.count, left.item.count);
                }
                if ("COUNT".equals(sortMode)) {
                    int c = Integer.compare(right.item.count, left.item.count);
                    if (c != 0) return c;
                    return left.item.name.compareTo(right.item.name);
                }
                return InventorySortModel.compare(left.item, right.item);
            }
        });
        for (int i = 0; i < desired.size(); i++) {
            SortEntry target = desired.get(i);
            if (target.slot == entries.get(i).slot) continue;
            int slotA = containerSlotForInventoryIndex(entries.get(i).slot);
            int slotB = containerSlotForInventoryIndex(target.slot);
            if (swapSlots(screen, windowId, self, container, controller, inventory, slotA, slotB)) {
                module.markAction(now);
                return true;
            }
            return false;
        }
        return false;
    }

    private boolean cleanInventoryModule(Object screen, int windowId, Object self,
            Object container, Object controller, Object inventory, Object[] stacks,
            InventoryCleanerModule module) throws ReflectiveOperationException {
        List<InventoryCleanerModel.Entry> entries = new ArrayList<InventoryCleanerModel.Entry>();
        for (int i = 9; i < 36; i++) {
            Object stack = stacks[i];
            if (stack == null || fStackSize.getInt(stack) <= 0) continue;
            if (fTag != null && fTag.get(stack) != null) continue;
            if (!stackable(stack)) continue;
            int id = itemId(stack);
            String name = itemName(stack, id);
            entries.add(new InventoryCleanerModel.Entry(i, name, fStackSize.getInt(stack), false, false));
        }
        int[] drops = module.slotsToDrop(entries);
        if (drops == null || drops.length == 0) return false;
        int slot = drops[0];
        if (slot < 9 || slot >= 36) return false;
        return clickWindow(screen, windowId, containerSlotForInventoryIndex(slot), 1, 4,
                self, container, controller, inventory, true);
    }

    private double durabilityPercent(Object stack) throws ReflectiveOperationException {
        if (stack == null) return -1.0;
        if (mDamageable != null && !(Boolean) mDamageable.invoke(stack)) return -1.0;
        if (mMaxDamage == null) return -1.0;
        Object value = mMaxDamage.invoke(stack);
        int max = value instanceof Number ? ((Number) value).intValue() : 0;
        if (max <= 0) return -1.0;
        int damage = fDamage == null ? 0 : fDamage.getInt(stack);
        return remaining(max, damage) * 100.0 / max;
    }

    private static String sortCategory(String name, int count, double durability,
                                       InventoryManagerModule module) {
        String key = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (key.contains("sword") || key.contains("axe") || key.contains("bow")) return "weapon";
        if (key.contains("helmet") || key.contains("chestplate") || key.contains("leggings")
                || key.contains("boots")) return "armor";
        if (module != null && module.shouldDrop(name, count, durability)) return "junk";
        return "other";
    }

    private static final class SortEntry {
        final int slot;
        final InventorySortModel.Item item;

        SortEntry(int slot, InventorySortModel.Item item) {
            this.slot = slot;
            this.item = item;
        }
    }

    static int containerSlotForInventoryIndex(int index) {
        return index < 9 ? 36 + index : index;
    }

    private boolean windowStateValid(Object screen, int windowId, Object self, Object container,
            Object controller, Object inventory, boolean requireEmptyCursor)
            throws ReflectiveOperationException {
        if (!inWorld() || player() != self || mcField(fScreen) != screen) return false;
        if (fOpenContainer.get(self) != container || fPlayerContainer.get(self) != container) {
            return false;
        }
        if (fWindowId.getInt(container) != windowId) return false;
        if (fController.get(minecraft) != controller || fInventory.get(self) != inventory) {
            return false;
        }
        return !requireEmptyCursor || fCursor == null || fCursor.get(inventory) == null;
    }

    private boolean clickWindow(Object screen, int windowId, int slot, int button, int mode,
            Object self, Object container, Object controller, Object inventory,
            boolean requireEmptyCursor) throws ReflectiveOperationException {
        if (!windowStateValid(screen, windowId, self, container, controller, inventory,
                requireEmptyCursor)) return false;
        mWindowClick.invoke(controller, windowId, slot, button, mode, self);
        return true;
    }

    private boolean swapSlots(Object screen, int windowId, Object self, Object container,
            Object controller, Object inventory, int slotA, int slotB)
            throws ReflectiveOperationException {
        if (slotA == slotB) return false;
        if (!windowStateValid(screen, windowId, self, container, controller, inventory, true)) {
            return false;
        }
        mWindowClick.invoke(controller, windowId, slotA, 0, 0, self);
        mWindowClick.invoke(controller, windowId, slotB, 0, 0, self);
        mWindowClick.invoke(controller, windowId, slotA, 0, 0, self);
        return true;
    }

    private int itemId(Object stack) throws ReflectiveOperationException {
        if (stack == null) return -1;
        Object item = fItem.get(stack);
        return item == null ? -1 : ((Number) mItemId.invoke(null, item)).intValue();
    }

    /** Vanilla 1.8.9 armor item ids, ordered helmet/chest/legs/boots per material. */
    private static final int[][] ARMOR_DEFENSE = {{1, 3, 2, 1}, {2, 5, 4, 1}, {2, 6, 5, 2},
            {3, 8, 6, 3}, {2, 5, 3, 1}};

    static int armorDefense(int id, int armorSlot) {
        if (id < 298 || id > 317) return -1;
        int within = (id - 298) % 4;
        return 3 - within == armorSlot ? ARMOR_DEFENSE[(id - 298) / 4][within] : -1;
    }

    private ArmorStats armorStats(Object stack, int id, int armorSlot) {
        int defense = armorDefense(id, armorSlot);
        if (defense < 0) return null;
        int max = invokeInt(stack, n.methodMaxDamage);
        int damage = invokeInt(stack, n.methodItemDamage);
        int maxDurability = Math.max(1, max);
        int durability = max > 0 ? remaining(max, damage) : 1;
        String name = invokeString(stack, n.methodDisplayName);
        int tier = (id - 298) / 4;
        return new ArmorStats(name == null ? "" : name, tier, defense,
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

    private void restoreToolSwapBack() {
        if (swapBackToolSlot >= 0) {
            setSelectedSlot(swapBackToolSlot);
            swapBackToolSlot = -1;
        }
    }

    private boolean selectTool(AutoToolModule tool, Object[] stacks, int current, String[] names) {
        try {
            if (tool.setting("only_while_mining").asBool() && !attackKeyDown()) {
                restoreToolSwapBack();
                return false;
            }
            if (fHitKind == null || fBlockHit == null || mToolOptional == null || mSpeed == null
                    || mHarvest == null || mMaxDamage == null || mDamage == null) {
                warnOnce("auto_tool bindings", null);
                return false;
            }
            Object hit = mcField(fHitResult);
            if (hit == null || fHitKind.get(hit) != fBlockHit.get(null)) {
                restoreToolSwapBack();
                return false;
            }
            Object pos = mHitPos.invoke(hit);
            if (pos == null) {
                restoreToolSwapBack();
                return false;
            }
            Object block = mBlock.invoke(mStateAt.invoke(mcField(fWorld), pos));
            boolean optional = (Boolean) mToolOptional.invoke(mMaterial.invoke(block));
            String allowedTypes = tool.toolTypes();
            // Use CB's actual mining speed as the tier, then let AutoTool break ties by durability.
            int[] tiers = new int[9], durability = new int[9];
            int fastest = 101;
            for (int i = 0; i < 9; i++) {
                if (!matchesFilter(names == null ? null : names[i], allowedTypes)) continue;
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
            if (tool.shouldSwitch(best, current, this)) {
                if (tool.swapBack()) {
                    if (swapBackToolSlot < 0) swapBackToolSlot = current;
                } else {
                    swapBackToolSlot = -1;
                }
                setSelectedSlot(best);
            }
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
                        if (cf.getType().getName().equals(n.entityClass)) {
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
                    Field hm = field(p2.getClass(), n.fieldActivePotions);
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
    @Override public boolean backKeyDown() { return pressed(fBackKey); }

    @Override
    public long worldTime() {
        Object world = mcField(fWorld);
        if (world == null || mGetWorldTime == null) return -1L;
        try {
            Object value = mGetWorldTime.invoke(world);
            return value instanceof Number ? ((Number) value).longValue() : -1L;
        } catch (Throwable t) {
            warnOnce("world time", t);
            return -1L;
        }
    }

    @Override
    public void setWorldTime(long time) {
        Object world = mcField(fWorld);
        if (world == null || mSetWorldTime == null) return;
        try {
            mSetWorldTime.invoke(world, Long.valueOf(time));
        } catch (Throwable t) {
            warnOnce("set world time", t);
        }
    }

    @Override
    public void leftClick() {
        if (OverlayRenderer.menuOpen || !inWorld() || mcField(fScreen) != null) return;
        try {
            FreeCamModule camera = enabled("freecam", FreeCamModule.class);
            if (camera != null && camera.isActive() && !camera.allowInteract()) return;
            HitSelectModule hitSelect = enabled("hit_select", HitSelectModule.class);
            if (hitSelect != null && !hitSelect.shouldAttack(this)) {
                if (hitSelect.usesFakeSwing()) swing();
                return;
            }
            Object target = currentTarget();
            double distance = target == null ? 0.0 : targetDistance();
            NoHitDelayModule noHit = enabled("no_hit_delay", NoHitDelayModule.class);
            if (noHit != null
                    && (!noHit.isOnlyWhileTargeting() || target != null)
                    && (!noHit.isWeaponOnly() || heldWeapon())
                    && !noHit.canAttack(this)) {
                return;
            }
            if (target != null) {
                boolean weapon = heldWeapon();
                boolean seen = entitySeen(player(), target);
                ReachModule reach = enabled("reach", ReachModule.class);
                if (reach != null
                        && (!reach.isWeaponOnly() || weapon)
                        && (reach.reachesThroughWalls() || seen)
                        && !reach.canReach(distance, this)) {
                    return;
                }
                LagRangeModule lag = enabled("lag_range", LagRangeModule.class);
                if (lag != null
                        && (!lag.isOnlyWhileTargeting() || target != null)
                        && (!lag.isWeaponOnly() || weapon)
                        && (lag.reachesThroughWalls() || seen)
                        && !lag.canHit(distance, this)) {
                    return;
                }
            }
            NoClickDelayModule clickDelay = enabled("no_click_delay", NoClickDelayModule.class);
            long now = 0L;
            if (clickDelay != null) {
                boolean holding = attackKeyDown();
                boolean moving = forwardKeyDown() || isSprinting();
                if (!clickDelay.shouldApply(holding, moving)
                        || !clickDelay.shouldApplyFor(false, false)) {
                    clickDelay = null;
                } else {
                    now = nanoClock.getAsLong();
                    if (!clickDelay.canClick(now)) return;
                }
            }
            if (mClickMouse != null) {
                if (fLeftClickCounter != null) fLeftClickCounter.setInt(minecraft, 0);
                mClickMouse.invoke(minecraft);
                lastLeftClickTick = tickCount();
                if (clickDelay != null) clickDelay.onClick(now);
                RootState.get().modules().dispatchAttack(this);
                SprintResetModule sprintReset = enabled("sprint_reset", SprintResetModule.class);
                if (sprintReset != null) {
                    boolean applies = (!sprintReset.isOnlyWhileTargeting() || currentTarget() != null)
                            && (!sprintReset.isWeaponOnly() || heldWeapon());
                    if (applies && sprintReset.shouldReset(isSprinting(), forwardKeyDown(), true, this)) {
                        setSprinting(false);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void applyBlockDelays() throws IllegalAccessException {
        FastPlaceModule place = enabled("fast_place", FastPlaceModule.class);
        FastBreakModule mine = enabled("fastbreak", FastBreakModule.class);
        tickBlockModuleTimers(place, mine);
        if (place == null && mine == null) {
            previousUseDelay = previousMineDelay = 0;
            return;
        }
        if (!inWorld() || mcField(fScreen) != null || !hitIsBlock()) {
            previousUseDelay = previousMineDelay = 0;
            return;
        }
        if (place != null && useKeyDown() && fRightClickDelayTimer != null
                && fastPlaceAllows(place)) {
            int delay = fRightClickDelayTimer.getInt(minecraft);
            if (delay > previousUseDelay && lastRightClickTick != tickCount()) place.onUse(this);
            if (delay > 0 && place.canPlace(this)) {
                fRightClickDelayTimer.setInt(minecraft, 0);
                delay = 0;
            }
            previousUseDelay = delay;
        } else {
            previousUseDelay = 0;
        }
        if (mine != null && attackKeyDown() && fBlockHitDelay != null && fController != null
                && fastBreakAllows(mine)) {
            Object control = fController.get(minecraft);
            if (control == null) return;
            int delay = fBlockHitDelay.getInt(control);
            if (delay > previousMineDelay && lastLeftClickTick != tickCount()) mine.onMine(this);
            if (delay > 0 && mine.canMine(this)) {
                fBlockHitDelay.setInt(control, 0);
                delay = 0;
                applyBreakDamage(control, mine.breakDamage());
            }
            previousMineDelay = delay;
        } else {
            previousMineDelay = 0;
        }
    }

    private boolean hitIsBlock() {
        try {
            Object hit = mcField(fHitResult);
            return hit != null && fHitKind != null && fBlockHit != null
                    && fHitKind.get(hit) == fBlockHit.get(null);
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void rightClick() {
        if (OverlayRenderer.menuOpen || !inWorld() || mcField(fScreen) != null) return;
        try {
            FreeCamModule camera = enabled("freecam", FreeCamModule.class);
            if (camera != null && camera.isActive() && (!camera.allowInteract() || !camera.allowPlacing())) return;
            RightClickerModule rightClicker = enabled("right_clicker", RightClickerModule.class);
            if (rightClicker != null && rightClicker.isBlocksOnly() && useKeyDown() && !hitIsBlock()) return;
            if (mRightClickMouse != null) {
                if (fRightClickDelayTimer != null) fRightClickDelayTimer.setInt(minecraft, 0);
                // Match CB's four-tick rightClickDelayTimer, including other users of GameApi.
                nextUseTick = tickCount() + 4;
                lastRightClickTick = tickCount();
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

    private void applyChatSpammer() {
        ChatSpammerModule spammer = enabled("chat_spammer", ChatSpammerModule.class);
        if (spammer == null) return;
        String line = spammer.nextMessage(System.nanoTime());
        if (line != null && !line.isEmpty()) sendChat(line);
    }

    private void ensureChatBindings(Object player) {
        if (chatBound || player == null) return;
        chatBound = true;
        try {
            Class<?> component = classFor(n.chatComponentClass());
            Class<?> text = classFor(n.chatTextClass());
            if (text != null) {
                Constructor<?> ctor = text.getConstructor(String.class);
                ctor.setAccessible(true);
                ctChatText = ctor;
            }
            if (component != null) {
                mAddChatMessage = methodWith(player.getClass(), n.methodAddChatMessage(), component);
            }
            mChatSend = methodWith(player.getClass(), n.methodChatSend, String.class);
        } catch (Throwable t) {
            warnOnce("chat bindings", t);
        }
    }

    private boolean expandingChat;

    @Override
    public void sendChat(String text) {
        if (text == null) return;
        FreeCamModule camera = enabled("freecam", FreeCamModule.class);
        if (camera != null && camera.isActive() && !camera.allowChatting()) return;
        if (!expandingChat) {
            MacrosModule macros = enabled("macros", MacrosModule.class);
            if (macros != null) {
                try {
                    List<String> lines = macros.expand(text);
                    if (lines != null && !(lines.size() == 1 && text.equals(lines.get(0)))) {
                        expandingChat = true;
                        try {
                            for (String line : lines) {
                                if (line != null && !line.isEmpty()) sendChatRaw(line);
                            }
                        } finally {
                            expandingChat = false;
                        }
                        return;
                    }
                } catch (Throwable t) {
                    warnOnce("macros", t);
                }
            }
        }
        sendChatRaw(text);
    }

    private void sendChatRaw(String text) {
        if (text == null) return;
        Object p = player();
        if (p == null || mcField(fWorld) == null) return;
        ensureChatBindings(p);
        try {
            if (mChatSend != null) mChatSend.invoke(p, text);
            else warnOnce("chat send", null);
        } catch (Throwable t) {
            warnOnce("chat send", t);
        }
    }

    @Override
    public void chat(String text) {
        if (text == null) return;
        Object p = player();
        if (p == null || mcField(fWorld) == null) return;
        ensureChatBindings(p);
        try {
            if (ctChatText != null && mAddChatMessage != null) {
                mAddChatMessage.invoke(p, ctChatText.newInstance(text));
            } else {
                warnOnce("chat output", null);
            }
        } catch (Throwable t) {
            warnOnce("chat output", t);
        }
    }

    @Override public void notify(String text) { chat(text); }

    // ---- network callbacks and Blink/FakeLag ------------------------------

    private static final class PacketObservations {
        private final Map<String, Long> counts = new LinkedHashMap<String, Long>();

        synchronized void record(String type, boolean outbound) {
            String direction = outbound ? "send:" : "receive:";
            String key = direction + type;
            if (counts.size() >= 256 && !counts.containsKey(key)) key = direction + "other";
            counts.put(key, counts.getOrDefault(key, 0L) + 1L);
        }

        synchronized String describe() {
            return " packetEntries=" + counts;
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
    public void onMoveInput(Object movementInput) {
        try {
            NoSlowModule slow = enabled("no_slow", NoSlowModule.class);
            if (slow == null || movementInput == null || !inWorld()) return;
            if (!usingItemSafe()) return;
            if (fMoveInputA == null) bindMoveInputFields(movementInput);
            double factor = slow.slowdownFactor(true, heldItemCategory(), this);
            if (factor < 0.0) return;
            float pre = (float) (factor / 0.2);
            scaleMoveInput(movementInput, fMoveInputA, pre);
            scaleMoveInput(movementInput, fMoveInputB, pre);
        } catch (Throwable ignored) {
        }
    }

    private void bindMoveInputFields(Object movementInput) {
        for (Field f : movementInput.getClass().getDeclaredFields()) {
            if (f.getType() != float.class) continue;
            try {
                f.setAccessible(true);
            } catch (Throwable ignored) {
            }
            if (fMoveInputA == null) fMoveInputA = f;
            else if (fMoveInputB == null) {
                fMoveInputB = f;
                return;
            }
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

    private Object heldStack() {
        try {
            Object self = player();
            if (self == null || fInventory == null || fCurrentItem == null || fMainInventory == null) return null;
            Object inv = fInventory.get(self);
            if (inv == null) return null;
            int slot = fCurrentItem.getInt(inv);
            Object raw = fMainInventory.get(inv);
            if (slot < 0 || slot > 8 || !(raw instanceof Object[]) || slot >= ((Object[]) raw).length) return null;
            return ((Object[]) raw)[slot];
        } catch (Throwable ignored) {
            return null;
        }
    }

    private String heldItemCategory() {
        try {
            Object stack = heldStack();
            if (stack == null) return "OTHER";
            int id = itemId(stack);
            String name = itemName(stack, id);
            String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
            Object item = fItem == null ? null : fItem.get(stack);
            if ((foodType != null && item != null && foodType.isInstance(item))
                    || lower.contains("potion") || lower.contains("apple") || lower.contains("bread")
                    || lower.contains("milk") || lower.contains("beef") || lower.contains("pork")
                    || lower.contains("chicken") || lower.contains("fish") || lower.contains("carrot")
                    || lower.contains("potato")) {
                return "CONSUME";
            }
            if (isSwordId(id) || lower.contains("sword") || lower.contains("shield")) {
                return "BLOCKING";
            }
            if (id == 261 || lower.contains("bow")) return "BOW";
        } catch (Throwable ignored) {
        }
        return "OTHER";
    }

    private void bindNoSlowPackets() {
        if (noSlowPacketsBound) return;
        noSlowPacketsBound = true;
        noSlowPackets.bind(classFor(n.c07PacketClass), classFor(n.c08PacketClass), stackClass);
    }

    private void sendNoSlowPacket(Object packet) {
        if (packet == null) return;
        boolean previousFlush = flushing;
        boolean previousInject = injectingNoSlow;
        try {
            if (!checkPacketConnection() || mNetSendPacket == null) return;
            flushing = true;
            injectingNoSlow = true;
            mNetSendPacket.invoke(packetManager, packet);
        } catch (Throwable ignored) {
        } finally {
            flushing = previousFlush;
            injectingNoSlow = previousInject;
        }
    }

    private Object[] noSlowBlockTarget() {
        try {
            if (fHitResult == null || mHitPos == null) return null;
            Object hit = mcField(fHitResult);
            if (hit == null) return null;
            if (fHitKind == null || fBlockHit == null || fHitKind.get(hit) != fBlockHit.get(null)) return null;
            Object pos = mHitPos.invoke(hit);
            if (pos == null) return null;
            int dir = 0;
            if (fSideHit != null) {
                Object side = fSideHit.get(hit);
                if (side instanceof Enum) dir = ((Enum<?>) side).ordinal();
            }
            return new Object[] {pos, Integer.valueOf(dir)};
        } catch (Throwable ignored) {
            return null;
        }
    }

    private boolean handleNoSlowIntercept(Object packet) {
        NoSlowModule slow = enabled("no_slow", NoSlowModule.class);
        if (slow == null || !slow.isInteractMode() || !inWorld()) return false;
        bindNoSlowPackets();
        if (!noSlowPackets.isUseItemPlacement(packet) || !usingItemSafe()) return false;
        if (!slow.shouldInterceptInteract(heldItemCategory(), this)) return false;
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
        WTapModule wtap = enabled("w_tap", WTapModule.class);
        if (wtap == null || !inWorld()) {
            wtapSilent.reset();
            return;
        }
        if (!wtapSilentBound) {
            wtapSilentBound = true;
            wtapSilent.bind(classFor(n.entityActionPacketClass));
        }
        Object p = player();
        if (p != null && fServerSprintState == null) {
            fServerSprintState = field(p.getClass(), n.fieldServerSprintState);
        }
        if (wtap.consumeSilentReset()) {
            if (!isSprinting() || !wtapSilent.arm(p, fServerSprintState)) wtapSilent.reset();
        }
        wtapSilent.tickResume(p, fServerSprintState);
    }

    @Override
    public void onPacketReceive(Object packet) {
        if (packet != null) packets.record(packet.getClass().getName(), false);
    }

    private boolean checkPacketConnection() throws ReflectiveOperationException {
        Object current = player() == null ? null : mcField(fWorld);
        if (current != null && (fNetManager == null || mNetSendPacket == null || mNetIsOpen == null)) {
            warnPacketOnce(new NoSuchMethodException("CB NetworkManager bindings"));
            return false;
        }
        Object manager = fNetManager == null || current == null ? null : fNetManager.get(minecraft);
        boolean open = manager != null && mNetIsOpen != null
                && Boolean.TRUE.equals(mNetIsOpen.invoke(manager));
        if (!open) manager = null;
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

    @Override
    public boolean cancelPacketSend(Object packet) {
        if (packet == null || Thread.currentThread() != clientThread || flushing) return false;
        if (!injectingNoSlow && handleNoSlowIntercept(packet)) return true;
        BlinkModule blink = enabled("blink", BlinkModule.class);
        FakeLagModule lag = enabled("fake_lag", FakeLagModule.class);
        if (blink == null && lag == null) return false;
        try {
            if (!checkPacketConnection() || packetType == null || !packetType.isInstance(packet)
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
            return true;
        } catch (Throwable failure) {
            warnPacketOnce(failure);
            return false;
        }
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
                    mNetSendPacket.invoke(packetManager, head.packet);
                } catch (Throwable failure) {
                    warnPacketOnce(failure);
                } finally {
                    flushing = false;
                }
                if (!delayed.isEmpty() && !checkPacketConnection()) break;
            }
        } catch (Throwable failure) {
            clearPackets();
            warnPacketOnce(failure);
        }
    }

    private void releasePacketHolds(long now) {
        BlinkModule blink = enabled("blink", BlinkModule.class);
        int pending = 0;
        if (blinkPending > 0 && blink != null && blink == packetBlink) {
            blink.due(now);
            pending = blink.pending();
        }
        boolean lagging = enabled("fake_lag", FakeLagModule.class) != null;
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
            AacLog.warn("CB packet delay/replay failed: "
                    + (failure.getCause() == null ? failure : failure.getCause()));
        }
    }

    @Override
    public boolean filterReceivedChat(Object packet) {
        if (packet == null) return false;
        try {
            ChatFilterModule filter = enabled("chat_filter", ChatFilterModule.class);
            if (filter == null || !filter.filterOwn()) return false;
            String text = chatPacketText(packet);
            if (text == null || !filter.matches(text)) return false;
            String rewritten = filter.apply(text);
            if (rewritten == null) return false;
            if (rewritten.isEmpty()) return true;
            if (rewritten.equals(text)) return false;
            if (rewriteChatPacket(packet, rewritten)) return false;
            // If the verified component field cannot be written, hide instead of leaking text.
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Rewrites the inbound chat packet component before handleChat prints it. The packet's
     * chatComponent field is the same field getChatComponent returns, and ChatComponentText
     * has a verified (String) constructor in both builds.
     */
    private boolean rewriteChatPacket(Object packet, String text) {
        try {
            Field componentField = fChatComponent;
            if (componentField == null) {
                componentField = field(packet.getClass(), n.fieldChatComponent);
            }
            if (componentField == null || !componentField.getDeclaringClass().isInstance(packet)) {
                return false;
            }
            Constructor<?> ctor = chatTextConstructor();
            if (ctor == null) return false;
            componentField.set(packet, ctor.newInstance(text));
            return true;
        } catch (Throwable t) {
            warnOnce("chat censor", t);
            return false;
        }
    }

    private Constructor<?> chatTextConstructor() throws NoSuchMethodException {
        Constructor<?> ctor = ctChatText;
        if (ctor == null) {
            Class<?> type = classFor(n.chatTextClass());
            if (type == null) return null;
            ctor = type.getConstructor(String.class);
            ctor.setAccessible(true);
            ctChatText = ctor;
        }
        return ctor;
    }

    private String chatPacketText(Object packet) {
        if (packet == null) return null;
        Object component = null;
        try {
            if (mChatGetComponent != null && mChatGetComponent.getDeclaringClass().isInstance(packet)) {
                component = mChatGetComponent.invoke(packet);
            }
        } catch (Throwable ignored) {
        }
        if (component == null && fChatComponent != null) {
            try {
                component = fChatComponent.get(packet);
            } catch (Throwable ignored) {
            }
        }
        if (component == null) return null;
        if (component instanceof String) return (String) component;
        try {
            if (mChatUnformatted != null && mChatUnformatted.getDeclaringClass().isInstance(component)) {
                Object text = mChatUnformatted.invoke(component);
                if (text instanceof String) return (String) text;
            }
            Method plain = methodWith(component.getClass(), n.methodChatUnformatted, null);
            if (plain != null) {
                Object text = plain.invoke(component);
                if (text instanceof String) return (String) text;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private boolean shouldCancelBlockRender(Object state) {
        if (state == null) return false;
        try {
            RootState root = RootState.get();
            Object raw = root.modules().get("xray");
            if (!(raw instanceof XrayModule)) return false;
            XrayModule xray = (XrayModule) raw;
            GameApi game = root.game();
            if (!xray.isEnabled() || game == null || !game.inWorld()) return false;
            Object block = stateBlock(state);
            if (block == null) return false;
            String id = blockId(block);
            if (id == null || id.isEmpty()) return false;
            return !xray.shouldShow(id, true);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private Object stateBlock(Object state) throws ReflectiveOperationException {
        if (state == null) return null;
        Class<?> type = state.getClass();
        Method getter = cachedStateGetBlock;
        if (getter == null || cachedStateType != type) {
            getter = methodWith(type, n.methodStateGetBlock, null);
            cachedStateGetBlock = getter;
            cachedStateType = type;
        }
        return getter == null ? null : getter.invoke(state);
    }

    private String blockId(Object block) throws ReflectiveOperationException {
        if (block == null) return null;
        Class<?> type = block.getClass();
        Method getter = cachedBlockName;
        if (getter == null || cachedBlockType != type) {
            getter = methodWith(type, n.methodBlockUnlocalizedName, null);
            cachedBlockName = getter;
            cachedBlockType = type;
        }
        String name = getter == null ? null : (String) getter.invoke(block);
        return legacyBlockId(name);
    }

    static String legacyBlockId(String name) {
        if (name == null) return null;
        String n = name;
        if (n.startsWith("tile.")) n = n.substring(5);
        if (n.startsWith("minecraft:")) return XrayModel.normalizeId(n);
        String[] ores = {"diamond", "iron", "gold", "coal", "emerald", "redstone", "lapis"};
        for (String ore : ores) {
            if (("ore" + Character.toUpperCase(ore.charAt(0)) + ore.substring(1)).equals(n)) {
                return "minecraft:" + ore + "_ore";
            }
        }
        if (n.indexOf(':') >= 0) return XrayModel.normalizeId(n);
        return n.isEmpty() ? null : XrayModel.normalizeId("minecraft:" + n);
    }

    // ---- world render callbacks -------------------------------------------

    @Override
    public void onMouseOver(Object renderer) {
        try {
            ReachModule reach = enabled("reach", ReachModule.class);
            if (reach == null || !inWorld()) return;
            double d = reach.rayReach(this);
            if (!(d > 0.0)) return;
            bindRay();
            if (!reach.reachesThroughWalls() && isBlockHit()) return;
            Object self = player();
            Object w = mcField(fWorld);
            if (self == null || w == null) return;
            ensureWorld();
            if (fWorldEntities == null || fPosX == null || fPosY == null || fPosZ == null) return;
            Object raw = fWorldEntities.get(w);
            if (!(raw instanceof Iterable)) return;
            double ex = eyeX(), ey = eyeY(), ez = eyeZ();
            float yaw = cameraYaw(), pitch = cameraPitch();
            float f = (float) Math.cos(-yaw * 0.017453292F - (float) Math.PI);
            float f1 = (float) Math.sin(-yaw * 0.017453292F - (float) Math.PI);
            float f2 = -(float) Math.cos(-pitch * 0.017453292F);
            float f3 = (float) Math.sin(-pitch * 0.017453292F);
            Class<?> living = classFor(n.livingBaseClass);
            ReachTrace.Hit hit = ReachTrace.trace((Iterable<?>) raw, self, living,
                    fPosX, fPosY, fPosZ, fWidth, fHeight,
                    ex, ey, ez, f1 * f2, f3, f * f2, d, 0.6, 0.1, null);
            if (hit == null) return;
            applyEntityHit(hit);
        } catch (Throwable t) {
            AacLog.warn("cb reach mouse-over skipped: " + t);
        }
    }

    private void bindRay() {
        if (rayBound) return;
        rayBound = true;
        try {
            if (fHitResult == null) fHitResult = field(mcClass, n.fieldHitResult);
            if (fHitResult != null && fRayKind == null) {
                fRayKind = field(fHitResult.getType(), n.fieldTypeOfHit);
                if (fRayKind != null && fBlockHit == null) {
                    fBlockHit = field(fRayKind.getType(), n.fieldHitTypeBlock);
                }
            }
            if (fHitResult == null) return;
            Class<?> mop = fHitResult.getType();
            Class<?> entityCls = classFor(n.entityClass);
            if (entityCls == null) return;
            for (Constructor<?> c : mop.getDeclaredConstructors()) {
                Class<?>[] ps = c.getParameterTypes();
                if (ps.length != 2 || !ps[0].isAssignableFrom(entityCls)) continue;
                Class<?> vec = ps[1];
                if (vec == entityCls || vec.isPrimitive() || vec == String.class) continue;
                for (Constructor<?> vc : vec.getDeclaredConstructors()) {
                    Class<?>[] vps = vc.getParameterTypes();
                    if (vps.length == 3 && vps[0] == double.class && vps[1] == double.class
                            && vps[2] == double.class) {
                        vc.setAccessible(true);
                        c.setAccessible(true);
                        ctVec3 = vc;
                        ctEntityHit = c;
                        return;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean isBlockHit() {
        if (fHitResult == null) return false;
        try {
            Object cur = mcField(fHitResult);
            if (cur == null || fRayKind == null) return false;
            Object kind = fRayKind.get(cur);
            if (kind == null) return false;
            if (fBlockHit != null) {
                try {
                    if (kind == fBlockHit.get(null)) return true;
                } catch (Throwable ignored) {
                }
            }
            return kind instanceof Enum && "BLOCK".equals(((Enum<?>) kind).name());
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void applyEntityHit(ReachTrace.Hit hit) {
        if (fHitResult == null || ctVec3 == null || ctEntityHit == null) return;
        try {
            Object vec = ctVec3.newInstance(hit.hitX, hit.hitY, hit.hitZ);
            Object mop = ctEntityHit.newInstance(hit.entity, vec);
            fHitResult.set(minecraft, mop);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onRenderBlock(Object blockState) {
        blocks.begin(stateName(blockState));
    }

    @Override
    public void onRenderBlockPos(Object blockPos) {
        blocks.finish(blockPos, this);
    }

    private String stateName(Object state) {
        if (state == null) return null;
        String text = null;
        try {
            text = String.valueOf(state);
        } catch (Throwable ignored) {
        }
        String id = null;
        try {
            id = blockId(stateBlock(state));
        } catch (Throwable ignored) {
        }
        if (id != null) {
            if (text != null) {
                int bracket = text.indexOf('[');
                if (bracket >= 0) return id + text.substring(bracket);
            }
            return id;
        }
        if (text != null && !text.isEmpty()) return text;
        return state.getClass().getName();
    }

    private int[] blockPos(Object pos) {
        if (pos == null) return null;
        try {
            Class<?> type = pos.getClass();
            Method[] methods = posMethodCache.get(type);
            if (methods == null) {
                Method x = methodWith(type, n.methodBlockPosX, null);
                Method y = methodWith(type, n.methodBlockPosY, null);
                Method z = methodWith(type, n.methodBlockPosZ, null);
                if (x == null || y == null || z == null) return null;
                methods = new Method[]{x, y, z};
                posMethodCache.put(type, methods);
            }
            return new int[]{
                    ((Number) methods[0].invoke(pos)).intValue(),
                    ((Number) methods[1].invoke(pos)).intValue(),
                    ((Number) methods[2].invoke(pos)).intValue()};
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static VanillaBridge.BlockRecord blockRecord(int x, int y, int z, String state) {
        try {
            Constructor<?> ctor = blockRecordCtor;
            if (ctor == null) {
                ctor = VanillaBridge.BlockRecord.class.getDeclaredConstructor(
                        int.class, int.class, int.class, String.class);
                ctor.setAccessible(true);
                blockRecordCtor = ctor;
            }
            return (VanillaBridge.BlockRecord) ctor.newInstance(x, y, z, state);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Override
    public List<VanillaBridge.BlockRecord> blockRecords() {
        return blocks.snapshot();
    }

    private static final class CbBlockRecords {
        private static final int LIMIT = 4096;
        private final ArrayDeque<VanillaBridge.BlockRecord> records = new ArrayDeque<VanillaBridge.BlockRecord>(LIMIT);
        private int previousCount;
        private volatile long tick;

        private static final class Pending {
            long tick;
            String state;
        }

        private final ThreadLocal<Pending> pending = ThreadLocal.withInitial(Pending::new);

        void begin(String state) {
            Pending last = pending.get();
            last.tick = tick;
            last.state = state;
        }

        void finish(Object pos, CbBridge bridge) {
            Pending last = pending.get();
            String state = last.state;
            long started = last.tick;
            last.state = null;
            if (state == null || pos == null || started != tick) return;
            int[] xyz = bridge.blockPos(pos);
            if (xyz == null) return;
            VanillaBridge.BlockRecord record = blockRecord(xyz[0], xyz[1], xyz[2], state);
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

        synchronized List<VanillaBridge.BlockRecord> snapshot() {
            return new ArrayList<VanillaBridge.BlockRecord>(records);
        }
    }

    @Override
    public void onRenderEntity(Object entity) {
        if (entity == null) return;
        synchronized (renderedEntities) {
            if (renderedEntities.size() < MAX_RENDERED_ENTITIES) {
                boolean seen = false;
                for (int i = 0; i < renderedEntities.size(); i++) {
                    if (renderedEntities.get(i) == entity) {
                        seen = true;
                        break;
                    }
                }
                if (!seen) renderedEntities.add(entity);
            }
        }
        if (chamsFailed.get()) return;
        try {
            ChamsModule chams = enabled("chams", ChamsModule.class);
            if (chams != null) {
                if (chamsPlayerClass == null && entityPlayerType != null) chamsPlayerClass = entityPlayerType;
                boolean isPlayer = chamsPlayerClass != null && chamsPlayerClass.isInstance(entity);
                if (!chams.shouldRender(isPlayer)) chams = null;
            }
            int hitColor = -1;
            HitColorModule hit = enabled("hit_color", HitColorModule.class);
            if (hit != null) {
                int hurt = 0;
                if (fHurtTime != null && fHurtTime.getDeclaringClass().isInstance(entity)) {
                    try {
                        hurt = fHurtTime.getInt(entity);
                    } catch (Throwable ignored) {
                    }
                }
                hitColor = hit.colorFor(hurt > 0);
            }
            CbChamsPass pass = chamsPass.get();
            if (pass == null) {
                if (chams == null && hitColor < 0) return;
                Class<?> gl = Class.forName("org.lwjgl.opengl.GL11", false, loader);
                pass = new CbChamsPass(gl);
                chamsPass.set(pass);
            }
            pass.enter(entity, chams, hitColor);
        } catch (Throwable failure) {
            disableChams(failure);
            finishChams();
        }
    }

    @Override
    public void onRenderEntityReturn(Object entity) {
        CbChamsPass pass = chamsPass.get();
        if (entity == null || pass == null) return;
        try {
            pass.exit(entity);
        } catch (Throwable failure) {
            disableChams(failure);
            finishChams();
        }
    }

    private void disableChams(Throwable failure) {
        if (chamsFailed.compareAndSet(false, true)) {
            Throwable cause = failure instanceof java.lang.reflect.InvocationTargetException
                    && failure.getCause() != null ? failure.getCause() : failure;
            AacLog.warn("CB Chams disabled for this bridge: " + cause);
        }
    }

    private void finishChams() {
        CbChamsPass pass = chamsPass.get();
        if (pass != null) pass.unwind();
    }

    @Override
    public void onWorldRender(Object renderer) {
        updateCameraFeatures(true);
        if (worldGlFailed.get()) return;
        try {
            dev.aac.core.state.ModuleManager modules = RootState.get().modules();
            ItemEspModule itemEsp = enabled("item_esp", ItemEspModule.class);
            StorageEspModule storageEsp = enabled("storage_esp", StorageEspModule.class);
            HitboxesModule hitboxes = enabled("hitboxes", HitboxesModule.class);
            TrajectoriesModule trajectories = enabled("trajectories", TrajectoriesModule.class);
            BlockOverlayModule blockOverlay = enabled("block_overlay", BlockOverlayModule.class);
            ProjectilesModule projectiles = enabled("projectiles", ProjectilesModule.class);
            if (itemEsp == null && storageEsp == null && hitboxes == null && trajectories == null
                    && blockOverlay == null && projectiles == null) return;
            if (worldGl == null) worldGl = new WorldGl(loader);
            if (!worldGl.begin()) return;
            try {
                double camX = eyeX(), camY = eyeY(), camZ = eyeZ();
                if (blockOverlay != null) {
                    try {
                        int[] target = blockOverlayTarget();
                        if (target != null) {
                            double x0 = target[0] - camX, y0 = target[1] - camY, z0 = target[2] - camZ;
                            worldGl.box(x0, y0, z0, x0 + 1.0, y0 + 1.0, z0 + 1.0,
                                    blockOverlay.outlineColor(), blockOverlay.fillColor(),
                                    blockOverlay.drawOutline(), blockOverlay.drawFill(),
                                    blockOverlay.lineWidth());
                        }
                    } catch (Throwable ignored) {
                    }
                }
                WorldMarkers.draw(worldGl, this, camX, camY, camZ, itemEsp, storageEsp, projectiles);
                if (hitboxes != null) {
                    WorldMarkers.hitboxes(worldGl, espTargets(), camX, camY, camZ, hitboxes);
                }
                if (trajectories != null) {
                    boolean holding = true;
                    if (trajectories.setting("only_while_holding").asBool()) {
                        holding = false;
                        Object p = player();
                        if (p != null && fInventory != null && fMainInventory != null && fCurrentItem != null) {
                            try {
                                Object inv = fInventory.get(p);
                                if (inv != null) {
                                    Object[] invStacks = (Object[]) fMainInventory.get(inv);
                                    int slot = fCurrentItem.getInt(inv);
                                    holding = invStacks != null && slot >= 0 && slot < invStacks.length
                                            && invStacks[slot] != null;
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                    if (holding) {
                        double[] look = CameraMath.lookVector(yaw(), pitch());
                        double[] points = trajectories.sample(playerX(), playerY() + 1.52, playerZ(),
                                look[0] * 1.5, look[1] * 1.5, look[2] * 1.5, 0.03);
                        if (points.length >= 6) {
                            double[] relative = new double[points.length];
                            for (int i = 0; i < points.length; i += 3) {
                                relative[i] = points[i] - camX;
                                relative[i + 1] = points[i + 1] - camY;
                                relative[i + 2] = points[i + 2] - camZ;
                            }
                            int color = 0xFF66CCFF;
                            if (trajectories.drawLine()) worldGl.polyline(relative, color, 2f);
                            if (trajectories.drawDots()) worldGl.points(relative, color, 3f);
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
                AacLog.warn("CB 3D world render disabled for this bridge: " + cause);
            }
        }
    }

    private int[] blockOverlayTarget() {
        try {
            if (!inWorld() || fHitResult == null || fScreen == null) return null;
            if (mcField(fScreen) != null) return null;
            if (fHitKind == null || fBlockHit == null || mHitPos == null) return null;
            Object hit = mcField(fHitResult);
            if (hit == null) return null;
            Object kind = fHitKind.get(hit);
            if (kind == null || kind != fBlockHit.get(null)) return null;
            Object pos = mHitPos.invoke(hit);
            return blockPos(pos);
        } catch (Throwable ignored) {
            return null;
        }
    }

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
            Field invF = field(p.getClass(), n.fieldInventory);
            if (invF == null) return;
            Object inv = invF.get(p);
            if (inv == null) return;
            Field armorF = field(inv.getClass(), n.fieldArmorInventory);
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
                String name = invokeString(stack, n.methodDisplayName);
                int max = invokeInt(stack, n.methodMaxDamage);
                int dmg = invokeInt(stack, n.methodItemDamage);
                int maxDur = max > 0 ? max : 1;
                int dur = max > 0 ? remaining(max, dmg) : 1;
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
            Field mapF = field(p.getClass(), n.fieldActivePotions);
            if (mapF == null) return;
            Object rawMap = mapF.get(p);
            if (!(rawMap instanceof java.util.Map)) return;
            AntiDebuffModule anti = inWorld()
                    ? enabled("anti_debuff", AntiDebuffModule.class) : null;
            for (Object v : ((java.util.Map<?, ?>) rawMap).values()) {
                if (v == null) continue;
                int id = invokeInt(v, n.methodEffectId);
                int duration = invokeInt(v, n.methodDuration);
                int amp = invokeInt(v, n.methodAmplifier);
                if (duration <= 0) continue;
                String name = potionName(id);
                if (anti != null && "HIDE".equals(anti.modeName())
                        && anti.shouldHide(name, !negativeEffect(id))) continue;
                model.set(new dev.aac.core.modules.hud.PotionStatusModel.Effect(
                        name, Math.max(0, amp), duration, false));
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

    // Negative 1.8.9 effects. Preserve unfamiliar/modded effects; never modify the player map.
    private static boolean negativeEffect(int id) {
        return debuffName(id) != null || id == 4 || id == 9 || id == 15 || id == 17;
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
        CbNames cn = namesOf(mc);
        Field exact = field(mc.getClass(), cn.fieldHitResult);
        if (exact != null && !Modifier.isStatic(exact.getModifiers())) {
            Field hit = field(exact.getType(), cn.fieldEntityHit);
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

    @Override
    public double targetYaw() {
        Object target = currentTarget();
        if (target == null || fPosX == null || fPosZ == null) return Double.NaN;
        try {
            double dx = fPosX.getDouble(target) - eyeX();
            double dz = fPosZ.getDouble(target) - eyeZ();
            return RenderFacts.yawTo(dx, dz);
        } catch (IllegalAccessException ignored) {
            return Double.NaN;
        }
    }

    @Override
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

    @Override
    public boolean targetIsPlayer() {
        Object target = currentTarget();
        return target != null && entityPlayerType != null && entityPlayerType.isInstance(target);
    }

    @Override
    public boolean targetIsLiving() {
        Object target = currentTarget();
        return target != null && fHurtTime != null && fHurtTime.getDeclaringClass().isInstance(target);
    }

    @Override
    public int targetHurtTime() {
        Object target = currentTarget();
        if (target == null || fHurtTime == null || !fHurtTime.getDeclaringClass().isInstance(target)) return 0;
        try {
            return fHurtTime.getInt(target);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    @Override
    public double targetDistanceSq() {
        double d = targetDistance();
        return d > 0.0 ? d * d : 0.0;
    }

    @Override
    public boolean targetFacingPlayer(float fov) {
        Object target = currentTarget();
        Object self = player();
        if (target == null || self == null || fPosX == null || fPosZ == null || fYaw == null) return true;
        try {
            double toward = RenderFacts.yawTo(fPosX.getDouble(self) - fPosX.getDouble(target),
                    fPosZ.getDouble(self) - fPosZ.getDouble(target));
            if (Double.isNaN(toward)) return true;
            double delta = toward - fYaw.getFloat(target);
            delta = ((delta % 360.0) + 540.0) % 360.0 - 180.0;
            return Math.abs(delta) <= fov;
        } catch (Throwable ignored) {
            return true;
        }
    }

    static final class CbBotPlayer {
        final EspTarget target;
        UUID uuid;
        int ticks = Integer.MAX_VALUE;
        boolean armor = true;
        boolean ping = true;
        boolean onGround = true;

        CbBotPlayer(EspTarget target) {
            this.target = target;
        }
    }

    private static final ClassValue<UuidMethod> UUID_METHODS = new ClassValue<UuidMethod>() {
        @Override protected UuidMethod computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Method method : c.getDeclaredMethods()) {
                    if (Modifier.isStatic(method.getModifiers())) continue;
                    if (method.getParameterTypes().length != 0) continue;
                    if (method.getReturnType() != UUID.class) continue;
                    try {
                        method.setAccessible(true);
                        return new UuidMethod(method);
                    } catch (Throwable ignored) {
                    }
                }
            }
            return new UuidMethod(null);
        }
    };

    private static final class UuidMethod {
        final Method method;

        UuidMethod(Method method) {
            this.method = method;
        }
    }

    static List<EspTarget> filterBotTargets(AntiBotModule module, GameApi game,
                                            List<CbBotPlayer> candidates) {
        List<EspTarget> out = new ArrayList<EspTarget>();
        if (candidates == null || candidates.isEmpty()) return out;
        Map<String, UUID> ids = new LinkedHashMap<String, UUID>();
        Set<String> duplicates = new HashSet<String>();
        for (CbBotPlayer p : candidates) {
            if (p == null || p.uuid == null || p.target == null || !p.target.player
                    || p.target.name == null) continue;
            UUID first = ids.putIfAbsent(p.target.name, p.uuid);
            if (first != null && !first.equals(p.uuid)) duplicates.add(p.target.name);
        }
        for (CbBotPlayer p : candidates) {
            if (p == null || p.target == null) continue;
            EspTarget target = p.target;
            if (module != null && target.player) {
                boolean duplicate = p.uuid != null && duplicates.contains(target.name);
                boolean valid = target.name == null || PLAYER_NAME.matcher(target.name).matches();
                AntiBotModule.Candidate candidate = new AntiBotModule.Candidate(target.name, valid,
                        p.ticks, p.armor, p.ping, duplicate, p.onGround);
                try {
                    if (module.isBot(candidate, game)) continue;
                } catch (Throwable ignored) {
                }
            }
            out.add(target);
        }
        return out;
    }

    private void observeBotFacts(Object entity, CbBotPlayer candidate, boolean isPlayer) {
        if (fOnGround != null) {
            try {
                candidate.onGround = fOnGround.getBoolean(entity);
            } catch (Throwable ignored) {
            }
        }
        if (!isPlayer) return;
        if (fInventory != null && fArmor != null && fStackSize != null) {
            try {
                Object inventory = fInventory.get(entity);
                if (inventory != null) {
                    Object raw = fArmor.get(inventory);
                    if (raw instanceof Object[]) {
                        boolean any = false;
                        for (Object stack : (Object[]) raw) {
                            if (stack != null && fStackSize.getInt(stack) > 0) {
                                any = true;
                                break;
                            }
                        }
                        candidate.armor = any;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        if (fTicksExisted != null) {
            try {
                candidate.ticks = fTicksExisted.getInt(entity);
            } catch (Throwable ignored) {
            }
        }
        try {
            Method uuid = UUID_METHODS.get(entity.getClass()).method;
            if (uuid != null) {
                Object value = uuid.invoke(entity);
                if (value instanceof UUID) candidate.uuid = (UUID) value;
            }
        } catch (Throwable ignored) {
        }
        Boolean ping = playerInfoPing(candidate.uuid);
        if (ping != null) candidate.ping = ping.booleanValue();
    }

    private Boolean playerInfoPing(UUID uuid) {
        if (uuid == null || mGetNetHandler == null || fPlayerInfoMap == null) return null;
        try {
            Object handler = mGetNetHandler.invoke(minecraft);
            if (handler == null) return null;
            Object raw = fPlayerInfoMap.get(handler);
            if (!(raw instanceof Map)) return null;
            Object entry = ((Map<?, ?>) raw).get(uuid);
            if (entry == null) return Boolean.FALSE;
            if (mGetResponseTime == null) return null;
            Method getter = mGetResponseTime.getDeclaringClass().isInstance(entry)
                    ? mGetResponseTime : methodWith(entry.getClass(), n.methodGetResponseTime, null);
            if (getter == null) return null;
            Object value = getter.invoke(entry);
            if (value instanceof Number) return Boolean.valueOf(((Number) value).intValue() >= 0);
        } catch (Throwable ignored) {
        }
        return null;
    }

    private int renderArmor(Object entity) {
        if (fInventory == null || fArmor == null || mItemId == null || fItem == null) return -1;
        try {
            Object[] armor = (Object[]) fArmor.get(fInventory.get(entity));
            if (armor == null || armor.length < 4) return -1;
            int total = 0;
            for (int i = 0; i < 4; i++) {
                if (armor[i] == null) continue;
                int defense = armorDefense(itemId(armor[i]), i);
                if (defense < 0) return -1;
                total += defense;
            }
            return total;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return -1;
        }
    }

    private String renderHeldItem(Object entity) {
        if (fInventory == null || fCurrentItem == null || fMainInventory == null) return null;
        try {
            Object inventory = fInventory.get(entity);
            int slot = fCurrentItem.getInt(inventory);
            Object[] stacks = (Object[]) fMainInventory.get(inventory);
            if (slot < 0 || slot > 8 || stacks == null || slot >= stacks.length) return null;
            Object label = RenderFacts.read(mDisplayName, stacks[slot]);
            return label instanceof String ? (String) label : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    @Override
    public List<EspTarget> espTargets() {
        return espTargets(RenderRequest.BASIC);
    }

    @Override
    public List<EspTarget> espTargets(RenderRequest request) {
        List<EspTarget> out = new ArrayList<EspTarget>();
        Object self = player();
        if (self == null) return out;
        ensureWorld();
        if (fWorldEntities == null) return out;
        AntiBotModule antiBot = enabled("anti_bot", AntiBotModule.class);
        List<CbBotPlayer> candidates = antiBot == null ? null : new ArrayList<CbBotPlayer>();
        try {
            Object raw = fWorldEntities.get(mcField(fWorld));
            if (!(raw instanceof Iterable)) return out;
            Class<?> playerType = entityPlayerType != null ? entityPlayerType : classFor(n.entityPlayerClass);
            double px = playerX(), py = playerY(), pz = playerZ();
            for (Object e : (Iterable<?>) raw) {
                if (e == null || e == self) continue;
                double x = readDouble(fPosX, e);
                double y = readDouble(fPosY, e);
                double z = readDouble(fPosZ, e);
                double dist = Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz));
                String name = entityName(e);
                boolean isPlayer = playerType != null && playerType.isInstance(e);
                boolean gear = isPlayer && dist <= request.gearRange;
                boolean seen = !request.checkSight(dist) || RenderFacts.visible(mVisible, self, e);
                EspTarget target = EspTarget.living(x, y, z, 0.6, 1.8, name,
                        RenderFacts.number(mHealthGetter, e, -1), 20, isPlayer, dist, seen,
                        entityInvisible(e), false, gear && request.armor ? renderArmor(e) : -1,
                        gear && request.item ? renderHeldItem(e) : null);
                if (candidates == null) {
                    out.add(target);
                } else {
                    CbBotPlayer candidate = new CbBotPlayer(target);
                    observeBotFacts(e, candidate, isPlayer);
                    candidates.add(candidate);
                }
            }
        } catch (Throwable t) {
            // A changing world can interrupt iteration. Still filter completed snapshots.
        }
        return candidates == null ? out : filterBotTargets(antiBot, this, candidates);
    }

    @Override
    public List<EspTarget> itemTargets() {
        return itemTargets(false);
    }

    @Override
    public List<EspTarget> itemTargets(boolean checkVisibility) {
        List<EspTarget> out = new ArrayList<EspTarget>();
        Object self = player();
        if (self == null) return out;
        ensureWorld();
        if (fWorldEntities == null) return out;
        try {
            Object raw = fWorldEntities.get(mcField(fWorld));
            if (!(raw instanceof Iterable)) return out;
            int inspected = 0;
            for (Object entity : (Iterable<?>) raw) {
                if (++inspected > 256) break;
                if (entity == null || entity == self || !isEntityItem(entity)) continue;
                double x = readDouble(fPosX, entity);
                double y = readDouble(fPosY, entity);
                double z = readDouble(fPosZ, entity);
                Object stack = null;
                if (mGetEntityItem != null) {
                    try {
                        stack = mGetEntityItem.invoke(entity);
                    } catch (Throwable ignored) {
                    }
                }
                String label = null;
                if (stack != null) {
                    label = invokeString(stack, n.methodDisplayName);
                }
                if (label == null || label.trim().isEmpty()) label = "Item";
                String itemId = itemRegistryId(stack);
                if (itemId.isEmpty()) {
                    itemId = dev.aac.core.modules.render.ItemEspModel.key(label);
                }
                int count = RenderFacts.count(fStackSize, stack);
                if (count == 0) continue;
                out.add(EspTarget.item(x, y, z, label, itemId, count,
                        !checkVisibility || RenderFacts.visible(mVisible, self, entity)));
            }
        } catch (Throwable ignored) {
            return out;
        }
        return out;
    }

    private boolean isEntityItem(Object entity) {
        return entityItemType != null && entityItemType.isInstance(entity);
    }

    private String itemRegistryId(Object stack) {
        if (stack == null || fItemRegistry == null) return "";
        try {
            Object item = fItem == null ? null : fItem.get(stack);
            if (item == null && mGetItem != null) item = mGetItem.invoke(stack);
            if (item == null) return "";
            Object table = fItemRegistry.get(null);
            if (table == null) return "";
            Method getter = mRegistryName;
            if (getter == null || !getter.getDeclaringClass().isInstance(table)) {
                getter = methodWith(table.getClass(), n.methodRegistryName, Object.class);
                mRegistryName = getter;
            }
            if (getter == null) return "";
            Object id = getter.invoke(table, item);
            if (id == null) return "";
            String name = id.toString();
            return name.trim().isEmpty() ? ""
                    : dev.aac.core.modules.render.ItemEspModel.key(name);
        } catch (Throwable ignored) {
            return "";
        }
    }

    @Override
    public List<EspTarget> storageTargets() {
        List<EspTarget> out = new ArrayList<EspTarget>();
        if (player() == null) return out;
        try {
            Object world = mcField(fWorld);
            if (world == null) return out;
            ensureWorldExtras(world);
            if (fLoadedTileEntities == null) return out;
            java.util.Set<Object> open = openTiles();
            Object raw = fLoadedTileEntities.get(world);
            if (!(raw instanceof Iterable)) return out;
            int inspected = 0;
            for (Object tile : (Iterable<?>) raw) {
                if (++inspected > 256) break;
                if (tile == null) continue;
                String typeName = storageLabel(tile.getClass());
                if (typeName == null) continue;
                double[] pos = tilePosition(tile);
                if (pos == null) continue;
                String blockId = "minecraft:" + typeName.toLowerCase(Locale.ROOT).replace(' ', '_');
                boolean opened = open.contains(tile);
                out.add(EspTarget.storage(pos, typeName, blockId, opened));
            }
        } catch (Throwable ignored) {
            return out;
        }
        return out;
    }

    /** CB has no lid mappings. Only trust tile identities held by the active container. */
    private java.util.Set<Object> openTiles() {
        if (fOpenContainer == null || fPlayerContainer == null || mcField(fScreen) == null) {
            return java.util.Collections.emptySet();
        }
        java.util.Set<Object> tiles = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        try {
            Object self = player();
            Object container = fOpenContainer.get(self);
            if (container != null && container != fPlayerContainer.get(self)) {
                for (Field field : allFields(container.getClass())) {
                    if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
                    try {
                        field.setAccessible(true);
                        tiles.add(field.get(container));
                    } catch (ReflectiveOperationException | RuntimeException ignored) { }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) { }
        return tiles;
    }

    private void ensureWorldExtras(Object world) {
        if (fLoadedTileEntities == null) {
            fLoadedTileEntities = field(world.getClass(), n.fieldLoadedTileEntities);
        }
        if (fWorldScoreboard == null) {
            fWorldScoreboard = field(world.getClass(), n.fieldWorldScoreboard);
        }
        if (fTileEntityPos == null) {
            Class<?> tileEntity = classFor(n.tileEntityClass);
            if (tileEntity != null) fTileEntityPos = field(tileEntity, n.fieldTileEntityPos);
        }
    }

    private String storageLabel(Class<?> type) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            if (tileEnderChestType != null && c == tileEnderChestType) return "Ender Chest";
            if (tileChestType != null && c == tileChestType) return "Chest";
            if (tileFurnaceType != null && c == tileFurnaceType) return "Furnace";
            if (tileHopperType != null && c == tileHopperType) return "Hopper";
            if (tileDispenserType != null && c == tileDispenserType) return "Dispenser";
            if (tileDropperType != null && c == tileDropperType) return "Dropper";
            if (tileBrewingStandType != null && c == tileBrewingStandType) return "Brewing Stand";
            if (tileBeaconType != null && c == tileBeaconType) return "Beacon";
        }
        return null;
    }

    private double[] tilePosition(Object tile) {
        if (fTileEntityPos == null) return null;
        try {
            int[] xyz = blockPos(fTileEntityPos.get(tile));
            return xyz == null ? null : new double[]{xyz[0], xyz[1], xyz[2]};
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Override
    public List<EspTarget> projectileTargets() {
        return projectileTargets(false);
    }

    @Override
    public List<EspTarget> projectileTargets(boolean checkVisibility) {
        List<EspTarget> out = new ArrayList<EspTarget>();
        Object self = player();
        if (self == null) return out;
        ensureWorld();
        if (fWorldEntities == null) return out;
        try {
            Object raw = fWorldEntities.get(mcField(fWorld));
            if (!(raw instanceof Iterable)) return out;
            double eyeX = eyeX();
            double eyeY = eyeY();
            double eyeZ = eyeZ();
            int inspected = 0;
            for (Object entity : (Iterable<?>) raw) {
                if (++inspected > 512) break;
                if (entity == null || entity == self) continue;
                String label = projectileLabel(entity.getClass());
                if (label == null) continue;
                double x = readDouble(fPosX, entity);
                double y = readDouble(fPosY, entity);
                double z = readDouble(fPosZ, entity);
                double width = 0.5;
                double height = 0.5;
                double dx = x - eyeX;
                double dy = y + height * 0.5 - eyeY;
                double dz = z - eyeZ;
                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                out.add(EspTarget.projectile(x, y, z, width, height, label, distance,
                        !checkVisibility || RenderFacts.visible(mVisible, self, entity)));
            }
        } catch (Throwable ignored) {
            return out;
        }
        return out;
    }

    private String projectileLabel(Class<?> type) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            if (fireballType != null && c == fireballType) return "Fireball";
            if (c.getSimpleName().endsWith("Trident")) return "Trident";
            if (arrowType != null && c == arrowType) return "Arrow";
            if (snowballType != null && c == snowballType) return "Snowball";
            if (eggType != null && c == eggType) return "Egg";
            if (enderPearlType != null && c == enderPearlType) return "Ender Pearl";
        }
        return null;
    }

    @Override
    public List<String> scoreboardLines() {
        List<String> out = new ArrayList<String>();
        try {
            ScoreboardModule module = enabled("scoreboard", ScoreboardModule.class);
            if (module == null || !inWorld()) return out;
            Object world = mcField(fWorld);
            if (world == null) return out;
            ensureWorldExtras(world);
            if (fWorldScoreboard == null) return out;
            Object scoreboard = fWorldScoreboard.get(world);
            if (scoreboard == null || mGetObjectiveInDisplaySlot == null) return out;
            Object objective = mGetObjectiveInDisplaySlot.invoke(scoreboard, Integer.valueOf(1));
            if (objective == null) return out;
            String title = null;
            if (mObjectiveDisplayName != null) {
                Object value = mObjectiveDisplayName.invoke(objective);
                if (value instanceof String) title = (String) value;
            }
            if (title != null && !title.trim().isEmpty()) out.add(title);
            if (mGetSortedScores == null || mScorePlayerName == null) return out;
            Object raw = mGetSortedScores.invoke(scoreboard, objective);
            if (!(raw instanceof Iterable)) return out;
            List<ScoreLine> lines = new ArrayList<ScoreLine>();
            for (Object score : (Iterable<?>) raw) {
                if (score == null) continue;
                Object name = mScorePlayerName.invoke(score);
                if (!(name instanceof String)) continue;
                int points = 0;
                if (mScorePoints != null) {
                    Object value = mScorePoints.invoke(score);
                    if (value instanceof Number) points = ((Number) value).intValue();
                }
                lines.add(new ScoreLine((String) name, points));
            }
            Collections.sort(lines, new Comparator<ScoreLine>() {
                @Override public int compare(ScoreLine left, ScoreLine right) {
                    return Integer.compare(right.points, left.points);
                }
            });
            for (ScoreLine line : lines) {
                out.add(line.name + ": " + line.points);
            }
        } catch (Throwable ignored) {
            return out;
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
            Field exact = field(w.getClass(), n.fieldEntityList);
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
                        if (first != null && field(first.getClass(), n.fieldPosX) != null) {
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
        return methodWithParams(start, name, param == null ? new Class<?>[0] : new Class<?>[]{param});
    }

    private static Method methodWithParams(Class<?> start, String name, Class<?>... params) {
        Class<?>[] types = params == null ? new Class<?>[0] : params;
        for (Class<?> c = start; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, types);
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
