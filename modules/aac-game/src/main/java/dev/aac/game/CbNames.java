package dev.aac.game;

/**
 * Obfuscated CheatBreaker 1.8.9 class and member names per build. CheatBreaker re-randomizes
 * every class and member name when it updates, so the bridge keeps one table per known build
 * and selects it from the runtime Minecraft class name. Values are checked against the shipped
 * patch classes by tools/verify_cb_mapping.py (see mapping/1.8.9/cb_2026_12_3.tsv and
 * docs/CB_FINDINGS.md).
 */
final class CbNames {
    /** CheatBreaker 1.8.9 build 2026.11.0 (patch hash 2490f1a84e2c147dcc83c962bcfc3fcc). */
    static final String MC_2026_11_0 = "IlIIIlIlIllIllIllIIllIlIl";
    /** CheatBreaker 1.8.9 build 2026.12.3. */
    static final String MC_2026_12_3 = "IllllIIIIIlIllllIIIlIlIll";

    final String mcClass;
    final String entityClass;
    final String livingBaseClass;
    final String entityPlayerClass;
    final String itemStackClass;
    final String keyBindingClass;
    final String settingsClass;
    final String aabbClass;
    final String itemFoodClass;
    final String itemPotionClass;
    final String potionEffectClass;
    final String fontClass;
    final String fieldPlayer;
    final String fieldWorld;
    final String fieldScreen;
    final String fieldFps;
    final String fieldSettings;
    final String fieldHitResult;
    final String fieldController;
    final String methodClickMouse;
    final String methodRightClickMouse;
    final String methodRunTick;
    final String methodRunGameLoop;
    final String fieldPosX;
    final String fieldPosY;
    final String fieldPosZ;
    final String fieldYaw;
    final String fieldPitch;
    final String fieldOnGround;
    final String fieldDataWatcher;
    final String methodIsSprinting;
    final String methodSetSprinting;
    final String methodEntityName;
    final String fieldActivePotions;
    final String fieldHurtTime;
    final String methodHealth;
    final String methodTeammate;
    final String methodVisible;
    final String methodSwing;
    final String methodJump;
    final String fieldInventory;
    final String methodUsingItem;
    final String methodFoodStats;
    final String methodSpectator;
    final String fieldOpenContainer;
    final String fieldPlayerContainer;
    final String methodChatSend;
    final String fieldAttackKey;
    final String fieldUseKey;
    final String fieldForwardKey;
    final String fieldJumpKey;
    final String fieldSneakKey;
    final String methodPhysicalKey;
    final String fieldPressed;
    final String methodKeyCode;
    final String fieldCurrentItem;
    final String fieldMainInventory;
    final String fieldArmorInventory;
    final String fieldCursor;
    final String fieldStackSize;
    final String fieldDamage;
    final String fieldItem;
    final String fieldTag;
    final String methodDisplayName;
    final String methodMaxDamage;
    final String methodMaxStackSize;
    final String methodItemDamage;
    final String methodDamageable;
    final String methodGetStrVsBlock;
    final String methodCanHarvestBlock;
    final String methodEffectId;
    final String methodDuration;
    final String methodAmplifier;
    final String fieldEntityList;
    final String fieldPlayers;
    final String methodGetBlockState;
    final String methodCollidingBoxes;
    final String methodWindowClick;
    final String fieldEntityHit;
    final String fieldTypeOfHit;
    final String methodGetBlockPos;
    final String fieldHitTypeBlock;
    final String methodStateGetBlock;
    final String methodGetMaterial;
    final String methodToolNotRequired;
    final String methodGetIdFromItem;
    final String methodGetEffects;
    final String fieldWindowId;
    final String methodFoodLevel;
    final String methodFontDraw;
    final String methodFontWidth;
    final String fieldFont;
    final String fieldInGameHasFocus;
    final String networkManagerClass;
    final String netHandlerClass;
    final String chatPacketClass;
    final String packetClass;
    final String renderManagerClass;
    final String blockRendererDispatcherClass;
    final String vec3iClass;
    final String networkPlayerInfoClass;
    final String fieldNetManager;
    final String methodNetSendPacket;
    final String methodNetIsOpen;
    final String methodGetNetHandler;
    final String methodHandleChat;
    final String methodChatGetComponent;
    final String fieldChatComponent;
    final String methodChatUnformatted;
    final String methodDoRenderEntity;
    final String methodRenderBlock;
    final String methodRenderWorldPass;
    final String methodBlockPosX;
    final String methodBlockPosY;
    final String methodBlockPosZ;
    final String methodBlockUnlocalizedName;
    final String fieldTicksExisted;
    final String fieldPlayerInfoMap;
    final String methodGetResponseTime;

    // Chat display support (mapping rows IChatComponent, ChatComponentText and addChatMessage).
    static final String CHAT_COMPONENT_2026_11_0 = "IllIlIlIlllIIllllllIlllII";
    static final String CHAT_COMPONENT_2026_12_3 = "IllIllllIIlIllIlllIIIIIII";
    static final String CHAT_TEXT_2026_11_0 = "IlIIlllIIIlllIlIIllllIllI";
    static final String CHAT_TEXT_2026_12_3 = "IlllIllIlIIIIIIllllIlIIIl";
    static final String METHOD_ADD_CHAT_MESSAGE_2026_11_0 = "IlIIllllIIIIIlIIIIllIIIll";
    static final String METHOD_ADD_CHAT_MESSAGE_2026_12_3 = "IlIlllIlIllIIIIlIlllIIIII";

    private CbNames(String[] v) {
        this.mcClass = v[0];
        this.entityClass = v[1];
        this.livingBaseClass = v[2];
        this.entityPlayerClass = v[3];
        this.itemStackClass = v[4];
        this.keyBindingClass = v[5];
        this.settingsClass = v[6];
        this.aabbClass = v[7];
        this.itemFoodClass = v[8];
        this.itemPotionClass = v[9];
        this.potionEffectClass = v[10];
        this.fontClass = v[11];
        this.fieldPlayer = v[12];
        this.fieldWorld = v[13];
        this.fieldScreen = v[14];
        this.fieldFps = v[15];
        this.fieldSettings = v[16];
        this.fieldHitResult = v[17];
        this.fieldController = v[18];
        this.methodClickMouse = v[19];
        this.methodRightClickMouse = v[20];
        this.methodRunTick = v[21];
        this.methodRunGameLoop = v[22];
        this.fieldPosX = v[23];
        this.fieldPosY = v[24];
        this.fieldPosZ = v[25];
        this.fieldYaw = v[26];
        this.fieldPitch = v[27];
        this.fieldOnGround = v[28];
        this.fieldDataWatcher = v[29];
        this.methodIsSprinting = v[30];
        this.methodSetSprinting = v[31];
        this.methodEntityName = v[32];
        this.fieldActivePotions = v[33];
        this.fieldHurtTime = v[34];
        this.methodHealth = v[35];
        this.methodTeammate = v[36];
        this.methodVisible = v[37];
        this.methodSwing = v[38];
        this.methodJump = v[39];
        this.fieldInventory = v[40];
        this.methodUsingItem = v[41];
        this.methodFoodStats = v[42];
        this.methodSpectator = v[43];
        this.fieldOpenContainer = v[44];
        this.fieldPlayerContainer = v[45];
        this.methodChatSend = v[46];
        this.fieldAttackKey = v[47];
        this.fieldUseKey = v[48];
        this.fieldForwardKey = v[49];
        this.fieldJumpKey = v[50];
        this.fieldSneakKey = v[51];
        this.methodPhysicalKey = v[52];
        this.fieldPressed = v[53];
        this.methodKeyCode = v[54];
        this.fieldCurrentItem = v[55];
        this.fieldMainInventory = v[56];
        this.fieldArmorInventory = v[57];
        this.fieldCursor = v[58];
        this.fieldStackSize = v[59];
        this.fieldDamage = v[60];
        this.fieldItem = v[61];
        this.fieldTag = v[62];
        this.methodDisplayName = v[63];
        this.methodMaxDamage = v[64];
        this.methodMaxStackSize = v[65];
        this.methodItemDamage = v[66];
        this.methodDamageable = v[67];
        this.methodGetStrVsBlock = v[68];
        this.methodCanHarvestBlock = v[69];
        this.methodEffectId = v[70];
        this.methodDuration = v[71];
        this.methodAmplifier = v[72];
        this.fieldEntityList = v[73];
        this.fieldPlayers = v[74];
        this.methodGetBlockState = v[75];
        this.methodCollidingBoxes = v[76];
        this.methodWindowClick = v[77];
        this.fieldEntityHit = v[78];
        this.fieldTypeOfHit = v[79];
        this.methodGetBlockPos = v[80];
        this.fieldHitTypeBlock = v[81];
        this.methodStateGetBlock = v[82];
        this.methodGetMaterial = v[83];
        this.methodToolNotRequired = v[84];
        this.methodGetIdFromItem = v[85];
        this.methodGetEffects = v[86];
        this.fieldWindowId = v[87];
        this.methodFoodLevel = v[88];
        this.methodFontDraw = v[89];
        this.methodFontWidth = v[90];
        this.fieldFont = v[91];
        this.fieldInGameHasFocus = v[92];
        this.networkManagerClass = v[93];
        this.netHandlerClass = v[94];
        this.chatPacketClass = v[95];
        this.packetClass = v[96];
        this.renderManagerClass = v[97];
        this.blockRendererDispatcherClass = v[98];
        this.vec3iClass = v[99];
        this.networkPlayerInfoClass = v[100];
        this.fieldNetManager = v[101];
        this.methodNetSendPacket = v[102];
        this.methodNetIsOpen = v[103];
        this.methodGetNetHandler = v[104];
        this.methodHandleChat = v[105];
        this.methodChatGetComponent = v[106];
        this.fieldChatComponent = v[107];
        this.methodChatUnformatted = v[108];
        this.methodDoRenderEntity = v[109];
        this.methodRenderBlock = v[110];
        this.methodRenderWorldPass = v[111];
        this.methodBlockPosX = v[112];
        this.methodBlockPosY = v[113];
        this.methodBlockPosZ = v[114];
        this.methodBlockUnlocalizedName = v[115];
        this.fieldTicksExisted = v[116];
        this.fieldPlayerInfoMap = v[117];
        this.methodGetResponseTime = v[118];
    }

    static CbNames forMinecraftClass(String className) {
        return MC_2026_12_3.equals(className) ? V_2026_12_3 : V_2026_11_0;
    }

    static boolean isCheatBreakerClass(String className) {
        return MC_2026_11_0.equals(className) || MC_2026_12_3.equals(className);
    }

    private boolean is2026_12_3() {
        return MC_2026_12_3.equals(mcClass);
    }

    String chatComponentClass() {
        return is2026_12_3() ? CHAT_COMPONENT_2026_12_3 : CHAT_COMPONENT_2026_11_0;
    }

    String chatTextClass() {
        return is2026_12_3() ? CHAT_TEXT_2026_12_3 : CHAT_TEXT_2026_11_0;
    }

    String methodAddChatMessage() {
        return is2026_12_3() ? METHOD_ADD_CHAT_MESSAGE_2026_12_3 : METHOD_ADD_CHAT_MESSAGE_2026_11_0;
    }

    /** CheatBreaker 1.8.9 build 2026.11.0. */
    static final CbNames V_2026_11_0 = new CbNames(new String[]{
            "IlIIIlIlIllIllIllIIllIlIl", // mcClass
            "IllIllIIllllIllIIlIllllIl", // entityClass
            "IllIIllIlIllllllllIlIlIlI", // livingBaseClass
            "IlIIlllIIIIlIllllIIlIIllI", // entityPlayerClass
            "IllllIIlIlIIIIIIIIIIIIIlI", // itemStackClass
            "IlIlIIlllIlIIllIlIllIIlII", // keyBindingClass
            "IllIlIlIlIllIlllIIIlIlIll", // settingsClass
            "IlllIIllIIIlIlllllllllIIl", // aabbClass
            "IllllllIIlIlllIllIIllIIIl", // itemFoodClass
            "IllIllIIIlIlIllIIIIllIIII", // itemPotionClass
            "IlllIllIIlIlIllIIIlIIllIl", // potionEffectClass
            "IlllllIllIIlIllIIlIIllIll", // fontClass
            "IlllllIIlIIIlllIIIllIIIII", // fieldPlayer
            "IllIIIIIIllllIlIIIIIllIIl", // fieldWorld
            "IllIIlIIllIIlIlIIllIlIIll", // fieldScreen
            "IllIIIlIllIIIIlllIIllIIll", // fieldFps
            "IlIIIllIIIlllIllIlIIIIlIl", // fieldSettings
            "IlIIllIIlllIlllIllllllIlI", // fieldHitResult
            "IllIIIlIlIIIlIlIllIIllllI", // fieldController
            "IlllllIIlIIIlllIIIllIIIII", // methodClickMouse
            "IlllIlIIIlIIllIIllIllIllI", // methodRightClickMouse
            "IlIIlIllIlIIIlIlIlllllIlI", // methodRunTick
            "IlIIlIIIllIIIlIllIIllIIlI", // methodRunGameLoop
            "IlIIIlIlIIlllIllIlIIIIllI", // fieldPosX
            "IlllllIIllIIllIIIIIllIIIl", // fieldPosY
            "IllllIlIlIIlIIlIlllIIIIIl", // fieldPosZ
            "IlIIlIlllIllIIIIIllIlllll", // fieldYaw
            "IllIIllIlIllIIIlIlIllIIll", // fieldPitch
            "IlIIIIIllIlIIlIIIlIlllIlI", // fieldOnGround
            "IllIlllIIIIIlIIlIIIIlIlIl", // fieldDataWatcher
            "IlllIlIIIlIIllIIllIllIllI", // methodIsSprinting
            "IlIIllllIIIIIlIIIIllIIIll", // methodSetSprinting
            "f_", // methodEntityName
            "IlIIIllIIIIIIIIllIIllIllI", // fieldActivePotions
            "IllllIIIlIIIlIllIIIIIllIl", // fieldHurtTime
            "IlIlIlIllIlIlllIllIIIlIlI", // methodHealth
            "IllIIIIllIIlIIIllIIllIlll", // methodTeammate
            "IlIIlIlIlIIlIIIIlIlIIIlll", // methodVisible
            "IlllIlllIlIlIIIllIllIlIlI", // methodSwing
            "IlIIlIIIlIIlIllIlIlllIIII", // methodJump
            "IlIIllIlllIlIlIIIIIIllIIl", // fieldInventory
            "IllIIIllllIIlIllIllIIllll", // methodUsingItem
            "IlIlllIIlIIlIIllIIlIlIlll", // methodFoodStats
            "IlIlIlIIlIIllIIIlllIIlIII", // methodSpectator
            "IlIllllIlIllIIIIIlIlIIllI", // fieldOpenContainer
            "IlIllIllllIIIIllllIIlllIl", // fieldPlayerContainer
            "IllIIIIllIIlIIIllIIllIlll", // methodChatSend
            "IlIIIlIlIIlllIllIlIIIIllI", // fieldAttackKey
            "IlIIIllIIIllIlllIlIIIIIlI", // fieldUseKey
            "IlIllIIIllIIlIIllIllIIIIl", // fieldForwardKey
            "IlIIlllIIIllIlIIIllIIIlII", // fieldJumpKey
            "IlllIllIIIIllIlllllIIlIII", // fieldSneakKey
            "IlIIIlIllIlIlIlIlIIIIIIll", // methodPhysicalKey
            "IllllIIlIIIlllllIIIlIlIlI", // fieldPressed
            "IlIIIlIllIlIlIlIlIIIIIIll", // methodKeyCode
            "IllIIlIlIlllIllIlIlllIlll", // fieldCurrentItem
            "IlIIllIIIIlIlIllIlIIlIlll", // fieldMainInventory
            "IlIIIIlIIlIlIlIllllIlIllI", // fieldArmorInventory
            "IlIlIlIIlIIllIIIlllIIlIII", // fieldCursor
            "IlIlllIIIlllllllIIIIlIllI", // fieldStackSize
            "IlIlllIlIlIIIIIIllIIIllll", // fieldDamage
            "IllIIlIlIlllIllIlIlllIlll", // fieldItem
            "IlIlIlIIlIIllIIIlllIIlIII", // fieldTag
            "IlIlIllllIIIllIlIlIIlIllI", // methodDisplayName
            "IllIIIIllIIlIIIllIIllIlll", // methodMaxDamage
            "IlIIllIIIIlIlIllIlIIlIlll", // methodMaxStackSize
            "IlIlIlIIlIIllIIIlllIIlIII", // methodItemDamage
            "IlIIIllIlIlIlllIlIlIIllII", // methodDamageable
            "IlIIllllIIIIIlIIIIllIIIll", // methodGetStrVsBlock
            "IllIIIIllIIlIIIllIIllIlll", // methodCanHarvestBlock
            "IlIIllIIIIlIlIllIlIIlIlll", // methodEffectId
            "IlIIllllIIIIIlIIIIllIIIll", // methodDuration
            "IlIlIllllIIIllIlIlIIlIllI", // methodAmplifier
            "IlIIIIIlIIlIllIIIIllIIIll", // fieldEntityList
            "IlIIIllllIllIIIIlIlllIlll", // fieldPlayers
            "IllIIIIllIIlIIIllIIllIlll", // methodGetBlockState
            "IllIIlIlIlllIllIlIlllIlll", // methodCollidingBoxes
            "IlIIIlIllIlIlIlIlIIIIIIll", // methodWindowClick
            "IllIIlIlIlllIllIlIlllIlll", // fieldEntityHit
            "IllIIIIllIIlIIIllIIllIlll", // fieldTypeOfHit
            "IlIIIlIllIlIlIlIlIIIIIIll", // methodGetBlockPos
            "IlIlIllllIIIllIlIlIIlIllI", // fieldHitTypeBlock
            "IlIIllllIIIIIlIIIIllIIIll", // methodStateGetBlock
            "IllIllIIlIIIlIlIlIlIIIIll", // methodGetMaterial
            "IlIIIIlIIlIlIlIllllIlIllI", // methodToolNotRequired
            "IlIIIlIllIlIlIlIlIIIIIIll", // methodGetIdFromItem
            "IllllIIlIIIlllllIIIlIlIlI", // methodGetEffects
            "IlIIIllIlIlIlllIlIlIIllII", // fieldWindowId
            "IllIIlIlIlllIllIlIlllIlll", // methodFoodLevel
            "IlIIIlIllIlIlIlIlIIIIIIll", // methodFontDraw
            "IlIIIlIllIlIlIlIlIIIIIIll", // methodFontWidth
            "IlIIlIllIlIIIlIlIlllllIlI", // fieldFont
            "IlIIIIIIlllIlIIIllIlllIIl", // fieldInGameHasFocus
            "IlllIllllIlllllIIIlllIIlI", // networkManagerClass
            "IlIllIIIIIIlIIIIIIIIlllIl", // netHandlerClass
            "IlIIIlIlIIIIlllllIllllIlI", // chatPacketClass
            "IllllllIIlIllIIIIlIlIIllI", // packetClass
            "IllIlllIlIlllIllIlIIllIll", // renderManagerClass
            "IlIIlllIIlIIIlIlIlIlIlIll", // blockRendererDispatcherClass
            "IlIIllIlllIlIIIIIllIIllll", // vec3iClass
            "IlIIIIIIIIIlIlllIIlllIIll", // networkPlayerInfoClass
            "IlIIIllIlIlIlllIlIlIIllII", // fieldNetManager
            "IlIIIlIllIlIlIlIlIIIIIIll", // methodNetSendPacket
            "IlIlIlIIlIIllIIIlllIIlIII", // methodNetIsOpen
            "IllIIIIllIIlIIIllIIllIlll", // methodGetNetHandler
            "IlIIIlIllIlIlIlIlIIIIIIll", // methodHandleChat
            "IlIIllllIIIIIlIIIIllIIIll", // methodChatGetComponent
            "IlIIllllIIIIIlIIIIllIIIll", // fieldChatComponent
            "IlIIllIIIIlIlIllIlIIlIlll", // methodChatUnformatted
            "IlIIIlIllIlIlIlIlIIIIIIll", // methodDoRenderEntity
            "IlIIIlIllIlIlIlIlIIIIIIll", // methodRenderBlock
            "IlIIIlIllIlIlIlIlIIIIIIll", // methodRenderWorldPass
            "IlIlllIlIlIIIIIIllIIIllll", // methodBlockPosX
            "IlIIIIlIIlIlIlIllllIlIllI", // methodBlockPosY
            "IlIIIllIlIlIlllIlIlIIllII", // methodBlockPosZ
            "IlIllIlIIllIIIllllllIIlIl", // methodBlockUnlocalizedName
            "IlIIlIIIllIIIlIllIIllIIlI", // fieldTicksExisted
            "IlIIIIlIIlIlIlIllllIlIllI", // fieldPlayerInfoMap
            "IlIIllIIIIlIlIllIlIIlIlll", // methodGetResponseTime
    });

    /** CheatBreaker 1.8.9 build 2026.12.3. */
    static final CbNames V_2026_12_3 = new CbNames(new String[]{
            "IllllIIIIIlIllllIIIlIlIll", // mcClass
            "IlIIIlIllIlllllIlIllIIlIl", // entityClass
            "IlllllIIIIIlIlIllllIllIIl", // livingBaseClass
            "IlIIlllIIlIllIIIIlIllIIII", // entityPlayerClass
            "IllllIIlIIIIIIlIlIllIllIl", // itemStackClass
            "IlIIllIIIllIIlIIllIlIlIIl", // keyBindingClass
            "IlIlIIllIlIlIlIlIlIIIIIIl", // settingsClass
            "IlllIllIlIIIIIIllllllIIll", // aabbClass
            "IlllIllllIIIlIIIlIllIIIll", // itemFoodClass
            "IllIlllIIIllIllIIIlIllIlI", // itemPotionClass
            "IlIIIllIIIlllIllIlIIIIIIl", // potionEffectClass
            "IlIIllIllllIIlIlIIlIIIIIl", // fontClass
            "IlIIllIIlIlIIIlIIlllIlIlI", // fieldPlayer
            "IllIIlIllllIIIIllllIIIlII", // fieldWorld
            "IlIIIlllIlIllIlIIllIllIll", // fieldScreen
            "IlllIIlIIIIIIIIIIIIIIIIIl", // fieldFps
            "IlIlIlIlIIllIllIlIlllIIll", // fieldSettings
            "IlIIIIIIIIllIIIIlIllIlIIl", // fieldHitResult
            "IllllIlIlIllIIIllIIlllllI", // fieldController
            "IlllIIIIlIlllllIIIllIIlIl", // methodClickMouse
            "IlIlllIIIIIIlllIllIlIIIll", // methodRightClickMouse
            "IlIlIlIlIIllIllIlIlllIIll", // methodRunTick
            "IlllIIllIIIlIllllIlllIlIl", // methodRunGameLoop
            "IlIIlIIIllIIlIIlIlIlIIIll", // fieldPosX
            "IllllllIIIIIIlIIIlIllIlIl", // fieldPosY
            "IlIlIIllllllIIlIlIllllIII", // fieldPosZ
            "IlIllIIlIIlIlllllllIlIlIl", // fieldYaw
            "IllllIlIlIlllIllIIIIIllII", // fieldPitch
            "IllllIIlllIIlllIlIIIIIlII", // fieldOnGround
            "IlllIIlllllIlIIlIIIIlIIIl", // fieldDataWatcher
            "IllllIIIIlllllIlIIlllIlll", // methodIsSprinting
            "IllllIllIIIlIlIIllllIIllI", // methodSetSprinting
            "c_", // methodEntityName
            "IlllIIIllIlIIllIIllllIlIl", // fieldActivePotions
            "IlIlllllIllIlllIlIllIlIll", // fieldHurtTime
            "IllIlIlllIlIIllllllIllIIl", // methodHealth
            "IllllIllIIIlIlIIllllIIllI", // methodTeammate
            "IlIlIlllIIIllllIIllIIllIl", // methodVisible
            "IlIIlIlIllIIlIllllllllIll", // methodSwing
            "IlIllllIllIIllllIIllIllII", // methodJump
            "IllIlIIIIllllllIIllIlIIll", // fieldInventory
            "IlIlIIlllllllllIIIIllIllI", // methodUsingItem
            "IlIlIlllIIlllIlllllllllll", // methodFoodStats
            "IlIllllIllIIIIIIIlllIlIlI", // methodSpectator
            "IlIlIllIlllIlIlIllllIllll", // fieldOpenContainer
            "IlIlIlllIIIlIIIIllIIllIII", // fieldPlayerContainer
            "IllllIllIIIlIlIIllllIIllI", // methodChatSend
            "IllllIllIIIlIlIIllllIIllI", // fieldAttackKey
            "IlIIIIIlllIllIIllllIlIIIl", // fieldUseKey
            "IlIlIlIIIllIlllIlIlIlIIlI", // fieldForwardKey
            "IlIllIllIIIlIlllIIIIllIlI", // fieldJumpKey
            "IlIIIllIIIIlIIlIlIIlIlIII", // fieldSneakKey
            "IlIIIllllIIlIlIllIllllIII", // methodPhysicalKey
            "IlIIIllllIIlIlIllIllllIII", // fieldPressed
            "IlIllIllIlIIlIIIIIlIllIll", // methodKeyCode
            "IllIIlllIllllllIIIllIlIll", // fieldCurrentItem
            "IlIIIIIIIIllllllIIlIllIll", // fieldMainInventory
            "IllllIllIIIlIlIIllllIIllI", // fieldArmorInventory
            "IlIllIllIlIIlIIIIIlIllIll", // fieldCursor
            "IlIlIIIlIllIIIlllIIIllIII", // fieldStackSize
            "IllIIlllIllllllIIIllIlIll", // fieldDamage
            "IlIlIlIIIllIlllIlIlIlIIlI", // fieldItem
            "IlIllIllIlIIlIIIIIlIllIll", // fieldTag
            "IlllIlllIlllIIlIIIlIIIIIl", // methodDisplayName
            "IllllIIIIIIlIIlIlIIllllIl", // methodMaxDamage
            "IlIllIIlIIIlIIIIIIIIllllI", // methodMaxStackSize
            "IllllIlIlIIIlIIIIlIlllIII", // methodItemDamage
            "IllIIlllIllllllIIIllIlIll", // methodDamageable
            "IlIIIllllIIlIlIllIllllIII", // methodGetStrVsBlock
            "IllllIllIIIlIlIIllllIIllI", // methodCanHarvestBlock
            "IllIIlIIlIllIlIllIlIIlIIl", // methodEffectId
            "IllIIlllIllllllIIIllIlIll", // methodDuration
            "IlIIIIIIIIllllllIIlIllIll", // methodAmplifier
            "IlIlIllIIllIIllIIIllllIll", // fieldEntityList
            "IlIlllllIlllIIllIIlIIIIll", // fieldPlayers
            "IlIIIllllIIlIlIllIllllIII", // methodGetBlockState
            "IllllIllIIIlIlIIllllIIllI", // methodCollidingBoxes
            "IlIIIllllIIlIlIllIllllIII", // methodWindowClick
            "IlIIIIIIIIllllllIIlIllIll", // fieldEntityHit
            "IlIllllIllIIIIIIIlllIlIlI", // fieldTypeOfHit
            "IlIIIllllIIlIlIllIllllIII", // methodGetBlockPos
            "IllIIlllIllllllIIIllIlIll", // fieldHitTypeBlock
            "IlIIIllllIIlIlIllIllllIII", // methodStateGetBlock
            "IlIlllIlIllIIIIlIlllIIIII", // methodGetMaterial
            "IllllIllIIIlIlIIllllIIllI", // methodToolNotRequired
            "IlIIIllllIIlIlIllIllllIII", // methodGetIdFromItem
            "IlIllIIlIIIlIIIIIIIIllllI", // methodGetEffects
            "IlIIIIIIIlIIIlIlIIIlIIllI", // fieldWindowId
            "IllllIllIIIlIlIIllllIIllI", // methodFoodLevel
            "IlIIIllllIIlIlIllIllllIII", // methodFontDraw
            "IlIlllIlIllIIIIlIlllIIIII", // methodFontWidth
            "IllIIlIIlIlIIlIIlIllIlIIl", // fieldFont
            "IlllIlIlIllIIllIlIIllllll", // fieldInGameHasFocus
            "IlllIIIlIIIlIIIllllIIIIlI", // networkManagerClass
            "IlIIIllIIlllIIIIIIIllIllI", // netHandlerClass
            "IlllIllIlllIllIIIIlllIIIl", // chatPacketClass
            "IlIIlIIlIIIlIIIIIIlllllII", // packetClass
            "IlIlIllIlIIIlIIIIIlllIlIl", // renderManagerClass
            "IllIllIllIIIlIlIlIIIllIIl", // blockRendererDispatcherClass
            "IlIlllIllllIlIIllIIlIllII", // vec3iClass
            "IlIlIlIlllIIIllIIIIIIlllI", // networkPlayerInfoClass
            "IlIllIlllIIIlIIllIllllllI", // fieldNetManager
            "IlIIIllllIIlIlIllIllllIII", // methodNetSendPacket
            "IlllIIllIIIIIIIIlIIIIllll", // methodNetIsOpen
            "IlIIIlIIlIIIlllIlllllIIll", // methodGetNetHandler
            "IlIIIllllIIlIlIllIllllIII", // methodHandleChat
            "IlIlllIlIllIIIIlIlllIIIII", // methodChatGetComponent
            "IllllIllIIIlIlIIllllIIllI", // fieldChatComponent
            "IlIllIllIlIIlIIIIIlIllIll", // methodChatUnformatted
            "IlIIIllllIIlIlIllIllllIII", // methodDoRenderEntity
            "IlIIIllllIIlIlIllIllllIII", // methodRenderBlock
            "IlIIIllllIIlIlIllIllllIII", // methodRenderWorldPass
            "IlIIIIIIIlIIIlIlIIIlIIllI", // methodBlockPosX
            "IlIlllIIIIIIlllIllIlIIIll", // methodBlockPosY
            "IlIllllIllIIIIIIIlllIlIlI", // methodBlockPosZ
            "IlIIllIlllIIllIllIIIIlIll", // methodBlockUnlocalizedName
            "IllIllIIllllIIlIIlllIIlll", // fieldTicksExisted
            "IllIIlIIlIllIlIllIlIIlIIl", // fieldPlayerInfoMap
            "IllIIlIIlIllIlIllIlIIlIIl", // methodGetResponseTime
    });
}
