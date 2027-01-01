package dev.aac.game;

import dev.aac.core.AacLog;
import dev.aac.core.RootState;
import dev.aac.core.i18n.I18n;
import dev.aac.core.modules.ArmorStatusModule;
import dev.aac.core.modules.BedPlatesModule;
import dev.aac.core.modules.BlockEspModule;
import dev.aac.core.modules.ClockModule;
import dev.aac.core.modules.CompassModule;
import dev.aac.core.modules.CoordsFpsModule;
import dev.aac.core.modules.DuelInfoModule;
import dev.aac.core.modules.EspTracersModule;
import dev.aac.core.modules.KeystrokesModule;
import dev.aac.core.modules.PotionStatusModule;
import dev.aac.core.modules.ReachDisplayModule;
import dev.aac.core.modules.TargetIndicatorModule;
import dev.aac.core.modules.TextGuiModule;
import dev.aac.core.modules.WatermarkModule;
import dev.aac.core.modules.FreeCamModule;
import dev.aac.core.modules.FreeLookModule;
import dev.aac.core.modules.FriendsModule;
import dev.aac.core.modules.InventoryBlurModule;
import dev.aac.core.modules.ItemEspModule;
import dev.aac.core.modules.MacrosModule;
import dev.aac.core.modules.ProjectilesModule;
import dev.aac.core.modules.RearviewModule;
import dev.aac.core.modules.ScoreboardModule;
import dev.aac.core.modules.StorageEspModule;
import dev.aac.core.modules.hud.MacroModel;
import dev.aac.core.modules.hud.ScoreboardModel;
import dev.aac.core.modules.NameProtectModule;
import dev.aac.core.modules.NametagsModule;
import dev.aac.core.modules.PanicModule;
import dev.aac.core.modules.PlayerEspModule;
import dev.aac.core.modules.RadarModule;
import dev.aac.core.modules.ReachDisplayModule;
import dev.aac.core.modules.SearchModule;
import dev.aac.core.modules.SearchQueryModel;
import dev.aac.core.modules.SpawnerFinderModule;
import dev.aac.core.modules.hud.HudClockModel;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.modules.hud.HudFormats;
import dev.aac.core.modules.hud.KeystrokesModel;
import dev.aac.core.modules.hud.NametagScaleModel;
import dev.aac.core.modules.hud.RadarModel;
import dev.aac.core.hud.KeystrokesLayout;
import dev.aac.core.modules.render.CameraMath;
import dev.aac.core.modules.render.EspModel;
import dev.aac.core.modules.render.RenderCullingModel;
import dev.aac.core.modules.render.RenderMath;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.KeyNames;
import dev.aac.core.state.ModuleManager;
import dev.aac.core.state.Setting;
import dev.aac.core.ui.ClickGuiState;
import dev.aac.core.ui.ClickGuiEditor.Popup;
import dev.aac.core.ui.ClickGuiKeys;
import dev.aac.game.ClickGuiSound.Cue;
import dev.aac.core.ui.HudEditorState;
import dev.aac.core.ui.HudVisibilityModel;
import dev.aac.core.ui.HudWidgetRegistry;
import dev.aac.game.ui.ClickGuiView;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/**
 * In-game HUD and ClickGUI renderer for 1.8.9. It is called from the GuiIngame overlay hook
 * (see {@code Hooks.guiRender}) and draws through LWJGL's GL11 + the game's FontRenderer via
 * reflection, so neither the agent nor the core needs a compile-time Minecraft dependency.
 * Input (configurable menu key, mouse buttons, cursor) is polled directly from LWJGL; while the
 * GUI is open the game loses input focus and the cursor is released.
 */
final class OverlayRenderer implements ClickGuiView.Host {
    private static final int GL_TEXTURE_2D = 0x0DE1;
    private static final int GL_BLEND = 0x0BE2;
    private static final int GL_SRC_ALPHA = 0x0302;
    private static final int GL_ONE_MINUS_SRC_ALPHA = 0x0303;
    private static final int GL_QUADS = 7;
    private static final int GL_LINES = 1;
    private static final int GL_LINE_LOOP = 2;
    private static final int GL_TRIANGLE_FAN = 6;
    private static final int GL_DEPTH_TEST = 0x0B71;
    private static final int GL_CULL_FACE = 0x0B44;
    private static final int GL_ALPHA_TEST = 0x0BC0;
    private static final int GL_LIGHTING = 0x0B50;
    private static final int GL_FOG = 0x0B60;

    private static final int ESP_RANGE = 64;
    private static final float ESP_NEAR = 0.05f;
    private static final int MAX_BLOCK_MARKERS = 256;
    private static final int SEARCH_COLOR = 0xFFFFD454;
    private static final NametagScaleModel NAMETAG_SCALE = new NametagScaleModel();
    private static final int RADAR_BASE_SIZE = HudWidgetRegistry.byId(HudEditorState.RADAR).defaultWidth;
    private static final double RADAR_DEFAULT_RANGE = new RadarModule().setting("range").asNumber();

    private static final int KEY_ESCAPE = 1;
    private static final int KEY_DELETE = 211;

    private static final int C_ACCENT = 0xFF7C8CFF;
    private static final int C_ACCENT_DIM = 0xFF4A56A8;
    private static final int C_BG = 0xE8121620;
    private static final int C_BG_DIM = 0x99121620;
    private static final int C_ROW = 0xFF1A1F2E;
    private static final int C_TEXT = 0xFFF2F4FA;
    private static final int C_MUTED = 0xFF8A93A8;
    private static final int C_ON = 0xFF6FCF97;
    private static final int C_OFF = 0xFF555C6E;
    private static final int C_SEP = 0xFF2A3145;

    private static final int GUI_CARD_HOVER = 0xFF1F2430;
    private static final int GUI_BORDER = 0xFF27272A;
    private static final int GUI_INPUT = 0xFF111318;
    private static final int GUI_TEXT = 0xFFFAFAFA;
    private static final int GUI_MUTED = 0xFFA1A1AA;
    private static final int GUI_ACCENT = 0xFF8B5CF6;
    private static final int GUI_ACCENT2 = 0xFF6366F1;
    private static final int GUI_ON = 0xFF22C55E;
    private static final int GUI_OFF = 0xFF52525B;

    private static final int HIT_CATEGORY = 0;
    private static final int HIT_MODULE = 1;
    private static final int HIT_BOOL = 2;
    private static final int HIT_MODE = 3;
    private static final int HIT_SLIDER = 4;
    private static final int HIT_LANG = 5;
    private static final int HIT_PROFILE = 6;
    private static final int HIT_SEARCH = 7;
    private static final int HIT_KEYBIND = 8;
    private static final int HIT_HUD = 9;
    private static final int HIT_HUDEDIT = 10;
    private static final int HIT_MENUKEY = 11;
    private static final int HIT_EXPAND = 12;
    private static final int HIT_SETTING_KEY = 13;
    private static final int HIT_PROFILE_NEW = 14;
    private static final int HIT_COLOR = 15;
    private static final int HIT_TEXT = 16;
    private static final int HIT_DRAG = 18;
    private static final int HIT_RESET = 19;
    /** One clickable rectangle recorded while drawing. */
    private static final class Hit {
        int kind;
        Object payload;
        float x, y, w, h;

        Hit(int kind, Object payload, float x, float y, float w, float h) {
            set(kind, payload, x, y, w, h);
        }
        void set(int kind, Object payload, float x, float y, float w, float h) {
            this.kind = kind;
            this.payload = payload;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        boolean contains(float px, float py) {
            return px >= x && px <= x + w && py >= y && py <= y + h;
        }
    }

    private final Object mc;
    private final Class<?> mcClass;
    private final ClassLoader loader;
    private final NameResolver names;
    private final ClickGuiState gui = new ClickGuiState();
    private final ClickGuiView clickGuiView = new ClickGuiView();
    private final ClickGuiControls controls = new ClickGuiControls(gui);
    private boolean autoSearch;
    private long pressedUntil;
    private int heldButtons;
    // Keep a chord from turning into its bare key when the modifier is released first.
    private final java.util.BitSet chordHeld = new java.util.BitSet(1008);
    private int captureModifiers;
    private int pendingModifier;
    private boolean doubleSlider;
    private int sliderStartX;
    private boolean sliderMoved;
    /** True while the ClickGUI owns input; bridges pause player actions and modules. */
    static volatile boolean menuOpen;

    static boolean blocksGameFocus() {
        return menuOpen || activeFocusRestorePending;
    }

    private static volatile boolean activeFocusRestorePending;
    private SmoothFont smoothFont;
    private boolean smoothTried;
    private float tx = 0f, ty = 0f, ts = 1f;
    private final List<Hit> hits = new ArrayList<Hit>();
    private final List<Hit> clickHits = new ArrayList<Hit>();

    private boolean bound;
    private boolean inputBound;
    private boolean inputBindAttempted;
    private boolean focusRestorePending;
    private int mouseHeldAtClose;
    private boolean failed;
    private Object font;
    private Field fScreen, fInGameHasFocus, fFont;
    private Field fScaledW, fScaledH;
    private Constructor<?> ctScaled;
    private Method mDrawShadow, mDrawString, mWidth;
    private Object mouseHelper;
    private Method mGrabCursor, mUngrabCursor;

    private Method glPush, glPop, glEnable, glDisable, glIsEnabled, glBlendFunc, glColor4f, glBegin, glEnd, glVertex2f;
    private Method glLineWidth, glGetInteger, glShadeModel;
    private Method kIsKeyDown, mIsButtonDown, mGetMouseX, mGetMouseY, mSetGrabbed;
    private Method dGetWidth, dGetHeight, dIsActive, mIsGrabbed;
    private Method kNext, kEventKey, kEventState, kEventChar;
    private Method mNext, mEventButton, mEventState, mEventX, mEventY, mEventWheel;
    private String cbMainMenu;
    // CheatBreaker path: font renderer + custom ortho (no ScaledResolution/GuiIngame hooks).
    private boolean cbMode;
    private Object cbFont;
    private Method cbDrawString, cbStringWidth;
    private Method glMatrixMode, glLoadIdentity, glOrtho;
    private Method glBindTexture, glTexCoord2f;
    private boolean blurBound, blurUnavailable, blurErrorLogged;
    private Method mGetFramebuffer, mFbBind, mFbSetFilter, mFbDelete;
    private Constructor<?> ctFramebuffer;
    private Field fFbWidth, fFbHeight, fFbTexture;
    private Object[] blurFbs = new Object[0];
    private int blurBufferW, blurBufferH, blurBufferLevels;
    private static final int GL_PROJECTION = 0x1701;
    private static final int GL_MODELVIEW = 0x1700;
    private static final int GL_TEXTURE = 0x1702;

    private Object activeMc;
    private boolean inWorldNow;
    private boolean hudLogged;
    private boolean guiLogged;
    private boolean textMode;
    private boolean prevLeft, prevRight;
    private boolean guiDragged;
    private boolean guiLayoutLoaded;
    private boolean guiLayoutDirty;
    private long guiLayoutSavedAt;
    private int guiDrawW, guiDrawH;
    private boolean menuKeyDown;
    private final java.util.BitSet heldAtClose = new java.util.BitSet(256);
    private int mouseX, mouseY;
    private Setting dragSetting;
    private float dragX, dragW;
    private final KeystrokesModel keys = new KeystrokesModel();
    private boolean prevLmb, prevRmb;
    private dev.aac.core.state.BindManager binds;
    private boolean searching;
    private boolean listeningBind;
    private Setting listeningSetting;
    private Setting editingSetting;
    private final HudEditorState layoutState = new HudEditorState();
    private boolean layoutLoaded;
    private boolean hudEditorMode;
    private Hit draggingHit;
    private int layoutScreenW, layoutScreenH;
    private final boolean[] textKeyPrev = new boolean[256];
    private static final String[] KEY_CHARS = new String[256];
    static {
        for (int i = 0; i < 256; i++) KEY_CHARS[i] = null;
        KEY_CHARS[30] = "a"; KEY_CHARS[48] = "b"; KEY_CHARS[46] = "c"; KEY_CHARS[32] = "d"; KEY_CHARS[18] = "e";
        KEY_CHARS[33] = "f"; KEY_CHARS[34] = "g"; KEY_CHARS[35] = "h"; KEY_CHARS[23] = "i"; KEY_CHARS[36] = "j";
        KEY_CHARS[37] = "k"; KEY_CHARS[38] = "l"; KEY_CHARS[50] = "m"; KEY_CHARS[49] = "n"; KEY_CHARS[24] = "o";
        KEY_CHARS[25] = "p"; KEY_CHARS[16] = "q"; KEY_CHARS[19] = "r"; KEY_CHARS[31] = "s"; KEY_CHARS[20] = "t";
        KEY_CHARS[22] = "u"; KEY_CHARS[47] = "v"; KEY_CHARS[17] = "w"; KEY_CHARS[45] = "x"; KEY_CHARS[21] = "y";
        KEY_CHARS[44] = "z"; KEY_CHARS[57] = " "; KEY_CHARS[12] = "-";
        KEY_CHARS[2] = "1"; KEY_CHARS[3] = "2"; KEY_CHARS[4] = "3"; KEY_CHARS[5] = "4"; KEY_CHARS[6] = "5";
        KEY_CHARS[7] = "6"; KEY_CHARS[8] = "7"; KEY_CHARS[9] = "8"; KEY_CHARS[10] = "9"; KEY_CHARS[11] = "0";
        KEY_CHARS[12] = "-"; KEY_CHARS[13] = "="; KEY_CHARS[26] = "["; KEY_CHARS[27] = "]";
        KEY_CHARS[43] = "\\"; KEY_CHARS[39] = ";"; KEY_CHARS[40] = "'"; KEY_CHARS[51] = ",";
        KEY_CHARS[52] = "."; KEY_CHARS[53] = "/"; KEY_CHARS[41] = "`";
    }
    private final HudSource source;
    private final dev.aac.core.modules.hud.TextGuiModel textGui =
            new dev.aac.core.modules.hud.TextGuiModel(true, false, false);
    private final dev.aac.core.modules.hud.ArmorStatusModel armor =
            new dev.aac.core.modules.hud.ArmorStatusModel();
    private final dev.aac.core.modules.hud.PotionStatusModel potions =
            new dev.aac.core.modules.hud.PotionStatusModel();
    private final dev.aac.core.modules.hud.TargetInfoModel targetInfo =
            new dev.aac.core.modules.hud.TargetInfoModel();
    private final ScoreboardModel scoreboard = new ScoreboardModel();
    private final boolean[] macroKeyPrev = new boolean[256];
    private final java.util.Map<String, Boolean> featureKeyPrev = new java.util.HashMap<String, Boolean>();
    private String lastTargetName;
    private int lastHurt;
    private long hudTicks;

    OverlayRenderer(Object minecraft, Class<?> mcClass, ClassLoader loader, NameResolver names, HudSource source) {
        this.mc = minecraft;
        this.mcClass = mcClass;
        this.loader = loader;
        this.names = names;
        this.source = source;
    }

    /** Entry point from the GuiIngame overlay hook. Must never throw into the game. */
    void render(Object receiver) {
        if (failed) return;
        try {
            if (!bound) bind(receiver);
            if (!bound) return;
            if (source instanceof VanillaBridge) ((VanillaBridge) source).endCameraFrame();
            pollInput();
            boolean inWorld = false;
            try {
                dev.aac.core.game.GameApi api = RootState.get().game();
                inWorld = api != null && api.inGame() && api.inWorld();
            } catch (RuntimeException ignored) {
            }
            inWorldNow = inWorld;
            if (inWorld) updateHudModels();
            if (!gui.isOpen() && inWorld) drawInventoryBlurIfNeeded();
            if (gui.isOpen() && !gui.isHudEditor() && !cbMode && gui.preferences().blur() > 0) {
                drawFramebufferBlur(gui.preferences().blur(), .25f * gui.preferences().blur());
            }
            if (gui.isOpen() || (inWorld && currentScreen() == null)) drawFrame();
        } catch (Throwable t) {
            if (gui.isOpen()) setOpen(false);
            failed = true;
            AacLog.error("overlay renderer disabled after error", t);
        }
    }

    private void bind(Object receiver) {
        bound = true;
        if (names.mode() == NameResolver.Mode.CB) {
            bindCheatBreaker();
            return;
        }
        // The receiver is either the GuiIngame instance (renderGameOverlay hook) or a GuiScreen
        // (drawScreen hook); both hold the Minecraft client in a field typed as Minecraft.
        Object mcObj = findMcField(receiver);
        if (mcObj == null) mcObj = mc;
        activeMc = mcObj;
        bindVanillaInput(mcObj);
        if (mcObj != null) {
            fScreen = find("net/minecraft/client/Minecraft", "currentScreen", mcObj.getClass());
            fInGameHasFocus = find("net/minecraft/client/Minecraft", "inGameHasFocus", mcObj.getClass());
            fFont = find("net/minecraft/client/Minecraft", "fontRendererObj", mcObj.getClass());
            String mh = names.fieldName("net/minecraft/client/Minecraft", "mouseHelper");
            Object helper = getField(mcObj, mh);
            if (helper != null) {
                mouseHelper = helper;
                String grab = names.methodName("net/minecraft/util/MouseHelper", "grabMouseCursor", "()V");
                String ungrab = names.methodName("net/minecraft/util/MouseHelper", "ungrabMouseCursor", "()V");
                mGrabCursor = findMethod(helper.getClass(), grab, new Class<?>[0]);
                mUngrabCursor = findMethod(helper.getClass(), ungrab, new Class<?>[0]);
            }
            if (fFont != null) {
                try {
                    font = fFont.get(mcObj);
                } catch (Throwable ignored) {
                }
            }
        }
        if (font != null) {
            Class<?> fc = font.getClass();
            String shadow = names.methodName("net/minecraft/client/gui/FontRenderer", "drawStringWithShadow",
                    "(Ljava/lang/String;FFI)I");
            mDrawShadow = findMethod(fc, shadow, new Class<?>[]{String.class, float.class, float.class, int.class});
            String plain = names.methodName("net/minecraft/client/gui/FontRenderer", "drawString", "(Ljava/lang/String;III)I");
            mDrawString = findMethod(fc, plain, new Class<?>[]{String.class, int.class, int.class, int.class});
            String width = names.methodName("net/minecraft/client/gui/FontRenderer", "getStringWidth", "(Ljava/lang/String;)I");
            mWidth = findMethod(fc, width, new Class<?>[]{String.class});
        }
        try {
            String sr = names.className("net/minecraft/client/gui/ScaledResolution");
            if (sr != null) {
                Class<?> sc = Class.forName(sr.replace('/', '.'), false, loader);
                ctScaled = sc.getConstructor(mcObj != null ? mcObj.getClass() : mcClass);
                fScaledW = findField(sc, names.fieldName("net/minecraft/client/gui/ScaledResolution", "scaledWidth"));
                fScaledH = findField(sc, names.fieldName("net/minecraft/client/gui/ScaledResolution", "scaledHeight"));
            }
        } catch (Throwable ignored) {
        }
        try {
            CbNames cbNames = CbNames.forMinecraftClass(mcClass.getName());
            for (Field f : allFields(mcClass)) {
                if (f.getName().equals(cbNames.fieldInGameHasFocus) && f.getType() == boolean.class) {
                    f.setAccessible(true);
                    fInGameHasFocus = f;
                    break;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> gl = Class.forName("org.lwjgl.opengl.GL11", false, loader);
            glPush = gl.getMethod("glPushMatrix");
            glPop = gl.getMethod("glPopMatrix");
            glEnable = gl.getMethod("glEnable", int.class);
            glDisable = gl.getMethod("glDisable", int.class);
            try {
                glIsEnabled = gl.getMethod("glIsEnabled", int.class);
            } catch (Throwable ignored) {
            }
            glBlendFunc = gl.getMethod("glBlendFunc", int.class, int.class);
            glColor4f = gl.getMethod("glColor4f", float.class, float.class, float.class, float.class);
            glBegin = gl.getMethod("glBegin", int.class);
            glGetInteger = findMethod(gl, "glGetInteger", new Class<?>[]{int.class});
            glShadeModel = findMethod(gl, "glShadeModel", new Class<?>[]{int.class});
            glEnd = gl.getMethod("glEnd");
            glVertex2f = gl.getMethod("glVertex2f", float.class, float.class);
            try {
                glLineWidth = gl.getMethod("glLineWidth", float.class);
            } catch (Throwable ignored) {
            }
            Class<?> kb = Class.forName("org.lwjgl.input.Keyboard", false, loader);
            kIsKeyDown = kb.getMethod("isKeyDown", int.class);
            Class<?> ms = Class.forName("org.lwjgl.input.Mouse", false, loader);
            mIsButtonDown = ms.getMethod("isButtonDown", int.class);
            mGetMouseX = ms.getMethod("getX");
            mGetMouseY = ms.getMethod("getY");
            mSetGrabbed = ms.getMethod("setGrabbed", boolean.class);
            Class<?> display = Class.forName("org.lwjgl.opengl.Display", false, loader);
            dGetWidth = display.getMethod("getWidth");
            dGetHeight = display.getMethod("getHeight");
            dIsActive = display.getMethod("isActive");
            mIsGrabbed = ms.getMethod("isGrabbed");
            mNext = ms.getMethod("next");
            mEventButton = ms.getMethod("getEventButton");
            mEventState = ms.getMethod("getEventButtonState");
            mEventX = ms.getMethod("getEventX");
            mEventY = ms.getMethod("getEventY");
            mEventWheel = ms.getMethod("getEventDWheel");
            kNext = kb.getMethod("next");
            kEventKey = kb.getMethod("getEventKey");
            kEventState = kb.getMethod("getEventKeyState");
            kEventChar = kb.getMethod("getEventCharacter");
            inputBound = true;
        } catch (Throwable t) {
            failed = true;
            AacLog.error("overlay bind failed (lwjgl not available)", t);
            return;
        }
        if (font == null || mDrawShadow == null || ctScaled == null || fScaledW == null) {
            failed = true;
            AacLog.warn("overlay disabled: font/scaled resolution not resolved (font=" + (font != null)
                    + " shadow=" + (mDrawShadow != null) + " scaled=" + (ctScaled != null) + ")");
            return;
        }
        AacLog.info("overlay ready (mode=" + names.mode() + ", receiverMc=" + (activeMc != null)
                + ", drawStringWithShadow=true, scaledResolution=true)");
    }

    /**
     * CheatBreaker overlay setup: CB has no mapped GuiIngame/scaled-resolution members, so the
     * HUD/ClickGUI are drawn from the client render hook with our own ortho projection and CB's
     * own FontRenderer (found structurally: field on the Minecraft class whose type declares
     * {@code drawString(String,float,float,int)} and {@code getStringWidth(String)}).
     */
    private void bindCheatBreaker() {
        cbMode = true;
        activeMc = mc;
        try {
            CbNames cbNames = CbNames.forMinecraftClass(mcClass.getName());
            String fontClass = cbNames.fontClass;
            String mainFontField = cbNames.fieldFont;
            String drawName = cbNames.methodFontDraw;
            String widthName = cbNames.methodFontWidth;
            for (Field f : allFields(mcClass)) {
                String tn = f.getType().getName();
                if (!fontClass.equals(tn)) continue;
                // CB keeps two FontRenderer instances (ascii + galactic); use the main one.
                if (mainFontField != null && !mainFontField.equals(f.getName())) continue;
                f.setAccessible(true);
                Object obj = f.get(mc);
                if (obj == null) continue;
                Method draw = findMethodByDesc(f.getType(), drawName,
                        new Class<?>[]{String.class, float.class, float.class, int.class});
                Method width = findMethodByDesc(f.getType(), widthName, new Class<?>[]{String.class});
                if (draw != null && width != null) {
                    cbFont = obj;
                    cbDrawString = draw;
                    cbStringWidth = width;
                    break;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> gl = Class.forName("org.lwjgl.opengl.GL11", false, loader);
            glPush = gl.getMethod("glPushMatrix");
            glPop = gl.getMethod("glPopMatrix");
            glEnable = gl.getMethod("glEnable", int.class);
            glDisable = gl.getMethod("glDisable", int.class);
            try {
                glIsEnabled = gl.getMethod("glIsEnabled", int.class);
            } catch (Throwable ignored) {
            }
            glBlendFunc = gl.getMethod("glBlendFunc", int.class, int.class);
            glColor4f = gl.getMethod("glColor4f", float.class, float.class, float.class, float.class);
            glBegin = gl.getMethod("glBegin", int.class);
            glGetInteger = findMethod(gl, "glGetInteger", new Class<?>[]{int.class});
            glShadeModel = findMethod(gl, "glShadeModel", new Class<?>[]{int.class});
            glEnd = gl.getMethod("glEnd");
            glVertex2f = gl.getMethod("glVertex2f", float.class, float.class);
            try {
                glLineWidth = gl.getMethod("glLineWidth", float.class);
            } catch (Throwable ignored) {
            }
            glMatrixMode = gl.getMethod("glMatrixMode", int.class);
            glLoadIdentity = gl.getMethod("glLoadIdentity");
            glOrtho = gl.getMethod("glOrtho", double.class, double.class, double.class, double.class, double.class, double.class);
            Class<?> kb = Class.forName("org.lwjgl.input.Keyboard", false, loader);
            kIsKeyDown = kb.getMethod("isKeyDown", int.class);
            Class<?> ms = Class.forName("org.lwjgl.input.Mouse", false, loader);
            mIsButtonDown = ms.getMethod("isButtonDown", int.class);
            mGetMouseX = ms.getMethod("getX");
            mGetMouseY = ms.getMethod("getY");
            mSetGrabbed = ms.getMethod("setGrabbed", boolean.class);
            Class<?> display = Class.forName("org.lwjgl.opengl.Display", false, loader);
            dGetWidth = display.getMethod("getWidth");
            dGetHeight = display.getMethod("getHeight");
            dIsActive = display.getMethod("isActive");
            mIsGrabbed = ms.getMethod("isGrabbed");
            mNext = ms.getMethod("next");
            mEventButton = ms.getMethod("getEventButton");
            mEventState = ms.getMethod("getEventButtonState");
            mEventX = ms.getMethod("getEventX");
            mEventY = ms.getMethod("getEventY");
            mEventWheel = ms.getMethod("getEventDWheel");
            kNext = kb.getMethod("next");
            kEventKey = kb.getMethod("getEventKey");
            kEventState = kb.getMethod("getEventKeyState");
            kEventChar = kb.getMethod("getEventCharacter");
            CbNames cb = CbNames.forMinecraftClass(mcClass.getName());
            cbMainMenu = cb.mainMenuClass;
            fScreen = findField(mcClass, cb.fieldScreen);
            fInGameHasFocus = findField(mcClass, cb.fieldInGameHasFocus);
            if (fScreen == null || fInGameHasFocus == null) throw new NoSuchFieldException("CB focus/screen");
        } catch (Throwable t) {
            failed = true;
            AacLog.error("cb overlay bind failed", t);
            return;
        }
        if (cbFont == null) {
            failed = true;
            AacLog.warn("cb overlay disabled: FontRenderer not found");
            return;
        }
        AacLog.info("cb overlay ready (font=CB FontRenderer, custom ortho)");
    }

    private static Method findMethodByDesc(Class<?> type, String name, Class<?>[] params) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static java.util.List<Field> allFields(Class<?> start) {
        java.util.List<Field> out = new ArrayList<Field>();
        for (Class<?> c = start; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                java.util.Collections.addAll(out, c.getDeclaredFields());
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    // ---- input -------------------------------------------------------------

    private void pollInput() {
        boolean wasOpen = gui.isOpen();
        pollOverlayInput();
        Object screen = currentScreen();
        boolean gameKeys = !wasOpen && !gui.isOpen() && screen == null;
        clearReleasedAtCloseKeys();
        pollMacros(gameKeys);
        pollFeatureKeys(gameKeys);
        updateKeystrokes();
    }

    /** Called at the head of non-CB runTick and again from the draw path. */
    void pollOverlayInput() {
        if (failed) return;
        if (cbMode) {
            pollCbInput();
            return;
        }
        if (!inputBound) bindVanillaInput(mc);
        if (inputBound) pollVanillaInput();
    }

    private void bindVanillaInput(Object client) {
        if (inputBound || inputBindAttempted || cbMode || client == null || names == null) return;
        inputBindAttempted = true;
        try {
            activeMc = client;
            if (fScreen == null) fScreen = find("net/minecraft/client/Minecraft", "currentScreen", client.getClass());
            if (fInGameHasFocus == null) {
                fInGameHasFocus = find("net/minecraft/client/Minecraft", "inGameHasFocus", client.getClass());
            }
            String scaledName = names.className("net/minecraft/client/gui/ScaledResolution");
            Class<?> scaled = Class.forName(scaledName.replace('/', '.'), false, loader);
            ctScaled = scaled.getConstructor(client.getClass());
            fScaledW = findField(scaled, names.fieldName("net/minecraft/client/gui/ScaledResolution", "scaledWidth"));
            fScaledH = findField(scaled, names.fieldName("net/minecraft/client/gui/ScaledResolution", "scaledHeight"));

            Class<?> keyboard = Class.forName("org.lwjgl.input.Keyboard", false, loader);
            kIsKeyDown = keyboard.getMethod("isKeyDown", int.class);
            kNext = keyboard.getMethod("next");
            kEventKey = keyboard.getMethod("getEventKey");
            kEventState = keyboard.getMethod("getEventKeyState");
            kEventChar = keyboard.getMethod("getEventCharacter");
            Class<?> mouse = Class.forName("org.lwjgl.input.Mouse", false, loader);
            mIsButtonDown = mouse.getMethod("isButtonDown", int.class);
            mGetMouseX = mouse.getMethod("getX");
            mGetMouseY = mouse.getMethod("getY");
            mSetGrabbed = mouse.getMethod("setGrabbed", boolean.class);
            mIsGrabbed = mouse.getMethod("isGrabbed");
            mNext = mouse.getMethod("next");
            mEventButton = mouse.getMethod("getEventButton");
            mEventState = mouse.getMethod("getEventButtonState");
            mEventX = mouse.getMethod("getEventX");
            mEventY = mouse.getMethod("getEventY");
            mEventWheel = mouse.getMethod("getEventDWheel");
            Class<?> display = Class.forName("org.lwjgl.opengl.Display", false, loader);
            dGetWidth = display.getMethod("getWidth");
            dGetHeight = display.getMethod("getHeight");
            dIsActive = display.getMethod("isActive");

            String helperName = names.fieldName("net/minecraft/client/Minecraft", "mouseHelper");
            Object helper = getField(client, helperName);
            if (helper != null) {
                mouseHelper = helper;
                String grab = names.methodName("net/minecraft/util/MouseHelper", "grabMouseCursor", "()V");
                String ungrab = names.methodName("net/minecraft/util/MouseHelper", "ungrabMouseCursor", "()V");
                mGrabCursor = findMethod(helper.getClass(), grab, new Class<?>[0]);
                mUngrabCursor = findMethod(helper.getClass(), ungrab, new Class<?>[0]);
            }
            if (fScreen == null || fInGameHasFocus == null || ctScaled == null
                    || fScaledW == null || fScaledH == null) {
                throw new NoSuchFieldException("Minecraft screen/focus or ScaledResolution fields");
            }
            inputBound = true;
        } catch (Throwable failure) {
            AacLog.warn("overlay input unavailable before runTick: " + failure.getClass().getSimpleName());
        }
    }

    private void pollVanillaInput() {
        Object screen = currentScreen();
        boolean blockingScreen = screen != null && !isMainMenu(screen);
        int menuKey = RootState.get().menuKey();
        boolean menuPressed = keyDown(menuKey);
        boolean opening = !gui.isOpen() && menuPressed && !menuKeyDown && !capturing();
        menuKeyDown = menuPressed;

        if (blockingScreen) {
            focusRestorePending = false;
            activeFocusRestorePending = false;
            if (gui.isOpen()) setOpen(false);
            return;
        }

        if (!gui.isOpen()) restoreFocusAfterClose();
        if (!gui.isOpen() && !opening && !focusRestorePending) return;
        try {
            if (opening) {
                if (dIsActive != null && !Boolean.TRUE.equals(dIsActive.invoke(null))) return;
                setOpen(true);
            }
            updateMouse();
            while (Boolean.TRUE.equals(kNext.invoke(null))) {
                int code = (Integer) kEventKey.invoke(null);
                boolean pressed = Boolean.TRUE.equals(kEventState.invoke(null));
                boolean repeat = code > 0 && code < textKeyPrev.length && textKeyPrev[code];
                if (code > 0 && code < textKeyPrev.length) textKeyPrev[code] = pressed;
                if (!pressed) releaseModifier(code);
                if (opening || !gui.isOpen() || !pressed || repeat) continue;
                if (code == menuKey && (searching || !capturing())) {
                    setOpen(false);
                } else if (capturing() || navigationKey(code)) {
                    char ch = (Character) kEventChar.invoke(null);
                    handleKey(code, ch >= 32 && ch != 127 ? String.valueOf(ch) : null);
                } else if (code == KEY_ESCAPE) {
                    escapeMenu();
                }
            }
            menuKeyDown = keyDown(RootState.get().menuKey());
        } catch (Throwable failure) {
            if (gui.isOpen()) setOpen(false);
            AacLog.error("overlay input unavailable", failure);
        }
    }

    private boolean navigationKey(int code) {
        return !gui.isHudEditor() && !gui.isProfileMenuOpen()
                && (code == 200 || code == 208 || (code == 33 && (modifiers() & ClickGuiKeys.CTRL) != 0));
    }

    private void clearReleasedAtCloseKeys() {
        for (int button = 2; button <= 7; button++) {
            if ((heldButtons & (1 << button)) != 0 && !buttonDown(button)) heldButtons &= ~(1 << button);
        }
        for (int key = chordHeld.nextSetBit(1); key >= 0; key = chordHeld.nextSetBit(key + 1)) {
            if (key >= 1002 ? !buttonDown(key - 1000) : !keyDown(key)) chordHeld.clear(key);
        }
        for (int key = heldAtClose.nextSetBit(1); key >= 0; key = heldAtClose.nextSetBit(key + 1)) {
            if (!keyDown(key)) heldAtClose.clear(key);
        }
    }

    private void restoreFocusAfterClose() {
        if (!focusRestorePending) return;
        Object client = activeMc != null ? activeMc : mc;
        if (currentScreen() != null) {
            focusRestorePending = false;
            activeFocusRestorePending = false;
            return;
        }
        try {
            if (fInGameHasFocus != null && fInGameHasFocus.getBoolean(client)) {
                focusRestorePending = false;
                activeFocusRestorePending = false;
                return;
            }
            for (int key = 1; key < 256; key++) {
                if (keyDown(key)) heldAtClose.set(key);
            }
            clearReleasedAtCloseKeys();
            if (Boolean.TRUE.equals(mIsButtonDown.invoke(null, Integer.valueOf(0)))) mouseHeldAtClose |= 1;
            else mouseHeldAtClose &= ~1;
            if (Boolean.TRUE.equals(mIsButtonDown.invoke(null, Integer.valueOf(1)))) mouseHeldAtClose |= 2;
            else mouseHeldAtClose &= ~2;
            if (!heldAtClose.isEmpty() || mouseHeldAtClose != 0) return;
            if (dIsActive != null && !Boolean.TRUE.equals(dIsActive.invoke(null))) return;
            if (fInGameHasFocus != null) fInGameHasFocus.setBoolean(client, true);
            if (mGrabCursor != null) mGrabCursor.invoke(mouseHelper);
            else mSetGrabbed.invoke(null, Boolean.TRUE);
            focusRestorePending = false;
            activeFocusRestorePending = false;
        } catch (Throwable ignored) {
        }
    }

    private boolean capturing() {
        return gui.editor().active() || listeningBind || searching || gui.isMenuKeyListening()
                || gui.isEditingText() || listeningSetting != null;
    }

    private void escapeMenu() {
        if (gui.isDraggingPanel()) {
            gui.cancelPanelDrag();
            guiDragged = false;
        } else if (gui.isProfileMenuOpen()) {
            gui.setProfileMenuOpen(false);
            hits.clear();
        } else setOpen(false);
    }

    // Called before CB runTick and before drawing. Both callbacks run on the client thread.
    // Only claim the LWJGL queues while the overlay owns input, including its closing key.
    void pollCbInput() {
        if (!bound || !cbMode || failed) return;
        Object screen = currentScreen();
        int menuKey = RootState.get().menuKey();
        boolean down = keyDown(menuKey);
        boolean opening = !gui.isOpen() && down && !menuKeyDown;
        menuKeyDown = down;
        if (screen != null && !isMainMenu(screen)) {
            if (gui.isOpen()) setOpen(false);
            return;
        }
        if (!gui.isOpen() && !opening) return;
        try {
            if (opening) {
                if (!Boolean.TRUE.equals(dIsActive.invoke(null))) return;
                setOpen(true);
            }
            updateMouse();
            if (!gui.isOpen()) return;
            while (Boolean.TRUE.equals(kNext.invoke(null))) {
                if (opening || !gui.isOpen()) continue;
                int code = (Integer) kEventKey.invoke(null);
                if (!Boolean.TRUE.equals(kEventState.invoke(null))) {
                    releaseModifier(code);
                    continue;
                }
                if (code == menuKey && (searching || !capturing())) {
                    setOpen(false);
                } else if (capturing() || navigationKey(code)) {
                    char ch = (Character) kEventChar.invoke(null);
                    handleKey(code, ch >= 32 && ch != 127 ? String.valueOf(ch) : null);
                } else if (code == KEY_ESCAPE) {
                    escapeMenu();
                }
            }
            menuKeyDown = keyDown(RootState.get().menuKey());
        } catch (ReflectiveOperationException e) {
            setOpen(false);
            AacLog.error("CB input unavailable", e);
        }
    }

    /** Fires enabled macros whose bound key was just pressed while no screen/GUI is open. */
    private void pollMacros(boolean allowed) {
        try {
            AacModule raw = RootState.get().modules().get("macros");
            if (!(raw instanceof MacrosModule) || !raw.isEnabled()) {
                for (int i = 0; i < macroKeyPrev.length; i++) macroKeyPrev[i] = false;
                return;
            }
            MacrosModule macros = (MacrosModule) raw;
            List<Integer> keys = macros.boundKeys();
            if (keys.isEmpty()) {
                for (int i = 0; i < macroKeyPrev.length; i++) macroKeyPrev[i] = false;
                return;
            }
            dev.aac.core.game.GameApi game = RootState.get().game();
            boolean inWorld = game != null && game.inGame() && game.inWorld();
            int menuKey = RootState.get().menuKey();
            for (Integer key : keys) {
                int code = key == null ? -1 : key.intValue();
                if (code < 1 || code >= macroKeyPrev.length || code == menuKey || code == KEY_ESCAPE) continue;
                boolean down = !heldAtClose.get(code) && keyDown(code);
                boolean prev = macroKeyPrev[code];
                macroKeyPrev[code] = down;
                if (!allowed || !inWorld || !down || prev) continue;
                MacroModel.Macro macro = macros.byKey(code);
                if (macro == null || macro.command == null || macro.command.trim().isEmpty()) continue;
                if (game instanceof VanillaBridge) {
                    ((VanillaBridge) game).sendChatDirect(macro.command);
                } else {
                    game.sendChat(macro.command);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** Polls the activation keys of freecam/freelook/rearview when they are enabled. */
    private void pollFeatureKeys(boolean allowed) {
        try {
            dev.aac.core.state.ModuleManager modules = RootState.get().modules();
            pollFeatureKey(modules.get("freecam"), allowed);
            pollFeatureKey(modules.get("freelook"), allowed);
            pollFeatureKey(modules.get("rearview"), allowed);
        } catch (Throwable ignored) {
        }
    }

    private void pollFeatureKey(AacModule module, boolean allowed) {
        if (module == null) return;
        int code = module.keybind();
        if (!ClickGuiKeys.valid(code) || ClickGuiKeys.base(code) == RootState.get().menuKey()) return;
        String token = module.id() + ":" + code;
        boolean down = allowed && bindingDown(code);
        boolean prev = Boolean.TRUE.equals(featureKeyPrev.get(token));
        if (down == prev) return;
        featureKeyPrev.put(token, Boolean.valueOf(down));
        if (!module.isEnabled()) return;
        dev.aac.core.game.GameApi game = RootState.get().game();
        if (module instanceof FreeCamModule) {
            ((FreeCamModule) module).onKey(down);
        } else if (module instanceof RearviewModule) {
            ((RearviewModule) module).onKey(down);
        } else if (module instanceof FreeLookModule) {
            if (game != null) ((FreeLookModule) module).onKey(down, game);
        }
    }

    private boolean featureKeyConsumes(int keyCode) {
        try {
            dev.aac.core.state.ModuleManager modules = RootState.get().modules();
            return consumesKey(modules.get("freecam"), keyCode)
                    || consumesKey(modules.get("freelook"), keyCode)
                    || consumesKey(modules.get("rearview"), keyCode);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean consumesKey(AacModule module, int keyCode) {
        if (module == null || !module.isEnabled() || module.keybind() != keyCode) return false;
        return module instanceof FreeCamModule || module instanceof FreeLookModule
                || module instanceof RearviewModule;
    }

    private int modifiers() {
        return (keyDown(29) || keyDown(157) ? ClickGuiKeys.CTRL : 0)
                | (keyDown(42) || keyDown(54) ? ClickGuiKeys.SHIFT : 0)
                | (keyDown(56) || keyDown(184) ? ClickGuiKeys.ALT : 0);
    }

    private boolean buttonDown(int button) {
        try {
            return Boolean.TRUE.equals(mIsButtonDown.invoke(null, button));
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    private boolean bindingDown(int code) {
        if (!ClickGuiKeys.valid(code)) return false;
        int base = ClickGuiKeys.base(code);
        boolean down;
        if (base >= 1002) {
            int button = base - 1000;
            down = (heldButtons & (1 << button)) == 0 && buttonDown(button);
        } else down = !heldAtClose.get(base) && keyDown(base);
        if (!down) return false;
        int mods = modifiers() & ~ClickGuiKeys.modifier(base);
        if (ClickGuiKeys.modifiers(code) != 0) {
            if (mods != ClickGuiKeys.modifiers(code)) return false;
            chordHeld.set(base);
            return true;
        }
        if (chordHeld.get(base)) return false;
        if (mods != 0) {
            // Legacy single-key shortcuts still work with Shift held unless a chord owns it.
            List<AacModule> all = RootState.get().modules().all();
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).keybind() == (mods | base)) return false;
            }
        }
        return true;
    }

    private void releaseModifier(int code) {
        captureModifiers &= ~ClickGuiKeys.modifier(code);
        if (code > 0 && code == pendingModifier && listeningBind) finishBinding(code);
    }

    private void finishBinding(int code) {
        if (listeningSetting != null) {
            listeningSetting.setKey(code);
        } else if (listeningBind) {
            AacModule m = RootState.get().modules().get(gui.selectedModuleId());
            if (m != null && ClickGuiKeys.base(code) != RootState.get().menuKey()) m.setKeybind(code);
        }
        clearCaptureState();
    }

    private void handleKey(int code, String ch) {
        if (gui.editor().active()) {
            if (code == KEY_ESCAPE) controls.cancel();
            else if (code == 28 || code == 156) {
                if (gui.editor().apply(gui.preferences())) markGuiChanged();
            } else gui.editor().type(ch, code == 14);
            if (!gui.editor().active()) hits.clear();
            return;
        }
        if (code <= 0 && !gui.isEditingText() && !searching) return;
        if (gui.isEditingText()) {
            if (code == KEY_ESCAPE || code == 28 || code == 156) {
                if (editingSetting != null) editingSetting.setText(gui.textEditingBuffer());
                editingSetting = null;
                gui.endTextEdit();
            } else if (code == 14) {
                String buf = gui.textEditingBuffer();
                if (!buf.isEmpty()) {
                    buf = buf.substring(0, buf.offsetByCodePoints(buf.length(), -1));
                    gui.setTextEditingBuffer(buf);
                    if (editingSetting != null) editingSetting.setText(buf);
                }
            } else if (ch != null) {
                String buf = gui.textEditingBuffer() + ch;
                gui.setTextEditingBuffer(buf);
                if (editingSetting != null) editingSetting.setText(buf);
            }
            return;
        }
        if (gui.isMenuKeyListening()) {
            if (code == KEY_ESCAPE) {
                gui.setMenuKeyListening(false);
            } else if (code == KEY_DELETE) {
                RootState.get().resetMenuKey();
                menuKeyDown = true;
                gui.setMenuKeyListening(false);
            } else if (RootState.get().setMenuKey(code)) {
                menuKeyDown = true;
                gui.setMenuKeyListening(false);
            }
            return;
        }
        if (listeningBind || listeningSetting != null) {
            if (code == KEY_ESCAPE || code == KEY_DELETE) {
                if (code == KEY_DELETE) {
                    if (listeningSetting != null) listeningSetting.reset();
                    else finishBinding(-1);
                }
                clearCaptureState();
            } else if (ClickGuiKeys.modifier(code) != 0) {
                captureModifiers |= ClickGuiKeys.modifier(code);
                pendingModifier = code;
            } else if (ClickGuiKeys.valid(code)) {
                finishBinding(code | captureModifiers | modifiers());
            }
            return;
        }
        if (code == 33 && (modifiers() & ClickGuiKeys.CTRL) != 0) {
            searching = true;
            autoSearch = false;
            return;
        }
        if (code == 200 || code == 208 || code == 28 || code == 156) {
            boolean enter = code == 28 || code == 156;
            searching = true;
            autoSearch = false;
            if (gui.navigate(RootState.get().modules().all(), enter ? 0 : code == 200 ? -1 : 1, enter) != null) {
                controls.sound(enter ? Cue.EXPAND : Cue.SELECT);
                markGuiChanged();
            }
        } else if (code == KEY_ESCAPE) {
            searching = false;
            if (autoSearch && gui.search().isEmpty()) escapeMenu();
            autoSearch = false;
        } else if (code == 14) {
            String q = gui.search();
            if (!q.isEmpty()) gui.setSearch(q.substring(0, q.offsetByCodePoints(q.length(), -1)));
        } else if (ch != null && gui.search().length() < 128) {
            gui.setSearch(gui.search() + ch);
            autoSearch = false;
        }
    }

    private String typedChar(int code) {
        String ch = code >= 0 && code < KEY_CHARS.length ? KEY_CHARS[code] : null;
        if (ch == null) return null;
        boolean shift = keyDown(42) || keyDown(54);
        if (!shift) return ch;
        char c = ch.charAt(0);
        if (c >= 'a' && c <= 'z') return String.valueOf((char) (c - 32));
        switch (code) {
            case 12: return "_";
            case 13: return "+";
            case 26: return "{";
            case 27: return "}";
            case 43: return "|";
            case 39: return ":";
            case 40: return "\"";
            case 51: return "<";
            case 52: return ">";
            case 53: return "?";
            case 41: return "~";
            case 2: return "!";
            case 3: return "@";
            case 4: return "#";
            case 5: return "$";
            case 6: return "%";
            case 7: return "^";
            case 8: return "&";
            case 9: return "*";
            case 10: return "(";
            case 11: return ")";
            default: return ch;
        }
    }

    /** Polls WASD/space/LMB/RMB for the keystrokes widget (only meaningful in world). */
    private void updateKeystrokes() {
        if (!bound) return;
        long now = System.nanoTime();
        keys.press(KeystrokesModel.Key.W, keyDown(17), now);
        keys.press(KeystrokesModel.Key.A, keyDown(30), now);
        keys.press(KeystrokesModel.Key.S, keyDown(31), now);
        keys.press(KeystrokesModel.Key.D, keyDown(32), now);
        keys.press(KeystrokesModel.Key.SPACE, keyDown(57), now);
        boolean lmb = false, rmb = false;
        try {
            lmb = ((Boolean) mIsButtonDown.invoke(null, Integer.valueOf(0))).booleanValue();
            rmb = ((Boolean) mIsButtonDown.invoke(null, Integer.valueOf(1))).booleanValue();
        } catch (Throwable ignored) {
        }
        if (lmb && !prevLmb) {
            keys.click(KeystrokesModel.Key.LMB, now);
            if (source != null && source.hasTarget()) targetInfo.onHit(now);
        } else if (!lmb) keys.release(KeystrokesModel.Key.LMB);
        if (rmb && !prevRmb) keys.click(KeystrokesModel.Key.RMB, now);
        else if (!rmb) keys.release(KeystrokesModel.Key.RMB);
        prevLmb = lmb;
        prevRmb = rmb;
        pollModuleBinds();
    }

    /** Toggles modules whose keybind is pressed; ignored while the ClickGUI is open. */
    private void pollModuleBinds() {
        if (gui.isOpen() || currentScreen() != null) return;
        try {
            if (binds == null) binds = new dev.aac.core.state.BindManager(RootState.get().modules());
            java.util.Map<Integer, java.util.List<String>> map = binds.bindings();
            if (map.isEmpty()) return;
            int menuKey = RootState.get().menuKey();
            for (Integer code : map.keySet()) {
                int k = code.intValue();
                if (ClickGuiKeys.base(k) == menuKey || k == KEY_ESCAPE) continue;
                boolean consumed = featureKeyConsumes(k);
                boolean down = bindingDown(k);
                boolean wasDown = binds.isDown(k);
                PanicModule panic = null;
                AacModule registeredPanic = RootState.get().modules().get("panic");
                if (registeredPanic instanceof PanicModule && registeredPanic.isEnabled()
                        && registeredPanic.keybind() == k) {
                    panic = (PanicModule) registeredPanic;
                }
                boolean triggerPanic = panic != null && panic.shouldDisableAll(
                        down, !wasDown, false, RootState.get().game());
                if (down) {
                    if (!consumed) binds.onKeyDown(k);
                } else {
                    binds.onKeyUp(k);
                }
                if (triggerPanic) RootState.get().disableAllModules();
            }
        } catch (Throwable ignored) {
        }
    }

    private void setOpen(boolean open) {
        if (gui.isOpen() == open) return;
        if (!open) clearCaptureState();
        controls.cancel();
        if (!open) {
            heldButtons = 0;
            for (int i = 2; i <= 7; i++) if (buttonDown(i)) heldButtons |= 1 << i;
        }
        gui.setOpen(open);
        menuOpen = open;
        hits.clear();
        dragSetting = null;
        guiDragged = false;
        gui.cancelPanelDrag();
        if (!open && guiLayoutDirty) {
            guiLayoutDirty = false;
            saveClickGuiLayout();
        }
        if (open) {
            loadClickGuiLayout();
            searching = autoSearch = true;
            AacLog.info("clickgui opened (mode=" + (cbMode ? "CB" : "VANILLA") + ")");
            prevLeft = false;
            prevRight = false;
            // A whole open/close cycle can fit between two ticks.
            if (source instanceof CbBridge) ((CbBridge) source).releaseMenuKeys();
        } else {
            // A key used for capture must be released before its first gameplay activation.
            if (!cbMode) {
                heldAtClose.clear();
                for (int k = 1; k < 256; k++) heldAtClose.set(k, keyDown(k));
                mouseHeldAtClose = 0;
                try {
                    if (Boolean.TRUE.equals(mIsButtonDown.invoke(null, Integer.valueOf(0)))) mouseHeldAtClose |= 1;
                    if (Boolean.TRUE.equals(mIsButtonDown.invoke(null, Integer.valueOf(1)))) mouseHeldAtClose |= 2;
                } catch (Throwable ignored) {
                }
            } else {
                for (int k = 1; k < 256; k++) heldAtClose.set(k, keyDown(k));
            }
        }
        try {
            Object m = activeMc != null ? activeMc : mc;
            boolean canResume = !open && currentScreen() == null
                    && (dIsActive == null || Boolean.TRUE.equals(dIsActive.invoke(null)));
            focusRestorePending = canResume && !cbMode
                    && (!heldAtClose.isEmpty() || mouseHeldAtClose != 0);
            activeFocusRestorePending = focusRestorePending;
            boolean resume = canResume && !focusRestorePending;
            if (fInGameHasFocus != null) fInGameHasFocus.setBoolean(m, resume);
            if (open) {
                if (mUngrabCursor != null) mUngrabCursor.invoke(mouseHelper);
                else if (mIsGrabbed == null || Boolean.TRUE.equals(mIsGrabbed.invoke(null))) {
                    mSetGrabbed.invoke(null, Boolean.FALSE);
                }
            } else if (resume) {
                if (mGrabCursor != null) mGrabCursor.invoke(mouseHelper);
                else mSetGrabbed.invoke(null, Boolean.TRUE);
            }
        } catch (Throwable ignored) {
        }
        if (!open) RootState.get().saveActiveProfile();
    }

    private void keepMenuFocus() throws ReflectiveOperationException {
        if (fInGameHasFocus != null) fInGameHasFocus.setBoolean(activeMc != null ? activeMc : mc, false);
        // LWJGL 2 setGrabbed(false) resets the wheel and event buffer even if already free.
        if (Boolean.TRUE.equals(mIsGrabbed.invoke(null))) mSetGrabbed.invoke(null, Boolean.FALSE);
    }

    private void updateMouse() {
        try {
            keepMenuFocus();
            int dw = ((Integer) dGetWidth.invoke(null)).intValue();
            int dh = ((Integer) dGetHeight.invoke(null)).intValue();
            if (dw <= 0 || dh <= 0) return;
            int sw;
            int sh;
            if (cbMode) {
                sw = Math.max(1, dw / 2);
                sh = Math.max(1, dh / 2);
            } else {
                Object res = ctScaled.newInstance(activeMc != null ? activeMc : mc);
                sw = fScaledW.getInt(res);
                sh = fScaledH.getInt(res);
            }
            int mx = ((Integer) mGetMouseX.invoke(null)).intValue();
            int my = ((Integer) mGetMouseY.invoke(null)).intValue();
            if (mNext != null) {
                while (Boolean.TRUE.equals(mNext.invoke(null))) {
                    int button = (Integer) mEventButton.invoke(null);
                    boolean pressed = (Boolean) mEventState.invoke(null);
                    if (pressed && button >= 2 && button <= 7 && (listeningBind || listeningSetting != null)) {
                        finishBinding((1000 + button) | modifiers() | captureModifiers);
                        continue;
                    }
                    mouseSample((Integer) mEventX.invoke(null), (Integer) mEventY.invoke(null),
                            dw, dh, sw, sh, button == 0 ? pressed : prevLeft,
                            button == 1 ? pressed : prevRight, (Integer) mEventWheel.invoke(null));
                }
            }
            boolean left = (Boolean) mIsButtonDown.invoke(null, 0);
            boolean right = (Boolean) mIsButtonDown.invoke(null, 1);
            mouseSample(mx, my, dw, dh, sw, sh, left, right, 0);
        } catch (ReflectiveOperationException e) {
            if (cbMode) {
                setOpen(false);
                AacLog.error("CB mouse input unavailable", e);
            } else {
                setOpen(false);
                AacLog.error("overlay mouse input unavailable", e);
            }
        }
    }

    private void mouseSample(int mx, int my, int dw, int dh, int sw, int sh,
                             boolean left, boolean right, int wheel) {
        mouseX = mx * sw / dw;
        mouseY = sh - 1 - my * sh / dh;
        if (gui.isOpen()) handleMouse(left, right, wheel);
        prevLeft = left;
        prevRight = right;
    }

    private void clearCaptureState() {
        autoSearch = false;
        captureModifiers = pendingModifier = 0;
        searching = false;
        listeningBind = false;
        gui.setMenuKeyListening(false);
        gui.setProfileMenuOpen(false);
        if (editingSetting != null) {
            editingSetting.setText(gui.textEditingBuffer());
            editingSetting = null;
            gui.endTextEdit();
        }
        if (listeningSetting != null) {
            listeningSetting = null;
            gui.setListeningSettingId(null);
        }
    }

    private void markGuiChanged() {
        guiLayoutDirty = true;
        guiLayoutSavedAt = System.currentTimeMillis();
    }

    private void togglePanel(Category category) {
        gui.toggleCategoryOpen(category);
        AacModule selected = RootState.get().modules().get(gui.selectedModuleId());
        if (selected != null && selected.category() == category && !gui.isCategoryOpen(category)) {
            gui.selectModule(null);
        }
        controls.sound(Cue.EXPAND);
        markGuiChanged();
        hits.clear();
    }

    private void modalMouse(boolean left, boolean right) {
        if (right && !prevRight) controls.cancel();
        if (left && !prevLeft) {
            Hit hit = hitAt(mouseX, mouseY);
            if (hit == null || (hit.kind < ClickGuiView.HIT_POPUP && hit.kind != ClickGuiView.HIT_FILTER)) {
                controls.cancel();
            } else {
                controls.press(hit.kind, hit.payload, hit.x, hit.y, hit.w, hit.h);
                if (hit.kind == ClickGuiView.HIT_FILTER) searching = true;
                markGuiChanged();
            }
        }
        controls.drag(mouseX, mouseY, left);
        if (!left && prevLeft && gui.editor().popup() == Popup.THEME) markGuiChanged();
        if (!gui.editor().active()) hits.clear();
    }

    private void handleMouse(boolean left, boolean right, int wheel) {
        if (gui.isHudEditor()) {
            handleHudEditorMouse(left, right);
            return;
        }
        if (left && !prevLeft) pressedUntil = System.currentTimeMillis() + 80;
        if (gui.editor().active()) {
            modalMouse(left, right);
            return;
        }
        if (wheel != 0 && !left && !right) scrollClickGui(wheel);
        if (left && !prevLeft) {
            Hit hit = hitAt(mouseX, mouseY);
            boolean profileOpen = gui.isProfileMenuOpen();
            boolean menuListening = gui.isMenuKeyListening();
            boolean binding = listeningBind;
            if (profileOpen) {
                // Clicks outside the dropdown only dismiss it and never activate controls behind it.
                boolean inside = hit != null && (hit.kind == ClickGuiView.HIT_PROFILE_MENU
                        || hit.kind == ClickGuiView.HIT_PROFILE_NEW
                        || (hit.kind == HIT_PROFILE && hit.payload instanceof String)
                        || (hit.kind == HIT_MENUKEY && Boolean.TRUE.equals(hit.payload)));
                if (!inside) {
                    gui.setProfileMenuOpen(false);
                    hit = null;
                }
                hits.clear();
            }
            clearCaptureState();
            boolean twice = controls.doubleClick(hit == null ? null : hit.payload, mouseX, mouseY,
                    System.currentTimeMillis());
            if (hit != null) {
                if (hit.kind == ClickGuiView.HIT_PAGE) {
                    gui.switchPage();
                    hits.clear();
                } else if (hit.kind == ClickGuiView.HIT_FILTER) {
                    if (hit.payload == null) gui.editor().open(Popup.FILTER, null);
                    else {
                        gui.setFilter((ClickGuiState.Filter) hit.payload);
                        searching = true;
                    }
                    hits.clear();
                } else if (hit.kind == ClickGuiView.HIT_THEME) {
                    gui.editor().open(Popup.THEME, null);
                    hits.clear();
                } else if (hit.kind == ClickGuiView.HIT_CLEAR) {
                    ((AacModule) hit.payload).setKeybind(-1);
                } else if (hit.kind == HIT_DRAG && hit.payload instanceof String) {
                    String dragId = (String) hit.payload;
                    Category dragCategory = Category.byId(dragId);
                    if (dragCategory != null) {
                        gui.bringToFront(dragCategory);
                        if (twice || ClickGuiView.compact(guiDrawW, guiDrawH)) {
                            togglePanel(dragCategory);
                            return;
                        }
                    }
                    gui.beginPanelDrag(dragId, guiCanvasX(), guiCanvasY());
                    guiDragged = false;
                } else if (hit.kind == HIT_RESET) {
                    gui.resetPanelPositions();
                    guiLayoutDirty = true;
                    guiLayoutSavedAt = System.currentTimeMillis() - 1000L;
                } else if (hit.kind == HIT_HUDEDIT) {
                    gui.setHudEditor(true);
                    hits.clear();
                } else if (hit.kind == HIT_MENUKEY) {
                    gui.setMenuKeyListening(!menuListening);
                } else if (hit.kind == HIT_PROFILE) {
                    if (hit.payload instanceof String) {
                        switchProfile((String) hit.payload);
                        gui.setProfileMenuOpen(false);
                    } else {
                        gui.setProfileMenuOpen(!profileOpen);
                        hits.clear();
                    }
                } else if (hit.kind == HIT_PROFILE_NEW) {
                    createNextProfile();
                    gui.setProfileMenuOpen(false);
                } else if (hit.kind == HIT_SEARCH) {
                    searching = true;
                } else if (hit.kind == HIT_LANG) {
                    I18n.get().cycle();
                } else if (hit.kind == HIT_KEYBIND) {
                    listeningBind = !binding;
                } else if (hit.kind == HIT_SETTING_KEY) {
                    listeningSetting = (Setting) hit.payload;
                    gui.setListeningSettingId(listeningSetting.id());
                } else if (hit.kind == HIT_TEXT) {
                    editingSetting = (Setting) hit.payload;
                    gui.beginTextEdit(editingSetting);
                } else if (hit.kind == HIT_CATEGORY) {
                    togglePanel((Category) hit.payload);
                } else if (hit.kind == HIT_MODULE || hit.kind == HIT_EXPAND) {
                    AacModule m = (AacModule) hit.payload;
                    if ((modifiers() & ClickGuiKeys.SHIFT) != 0) {
                        gui.preferences().toggleFavorite(m.id());
                        controls.sound(Cue.SELECT);
                    } else {
                        boolean expand = hit.kind == HIT_EXPAND;
                        gui.selectModule(expand && m.id().equals(gui.selectedModuleId()) ? null : m.id());
                        if (!expand) m.toggle();
                        gui.preferences().visit(m.id());
                        controls.sound(expand ? Cue.EXPAND : Cue.TOGGLE);
                    }
                    markGuiChanged();
                } else if (hit.kind == HIT_BOOL) {
                    Setting s = (Setting) hit.payload;
                    s.setBool(!s.asBool());
                    controls.sound(Cue.TOGGLE);
                } else if (hit.kind == HIT_MODE) {
                    Setting s = (Setting) hit.payload;
                    String[] modes = s.modes();
                    if (modes.length > 0) s.setMode((s.asMode() + 1) % modes.length);
                    controls.sound(Cue.SELECT);
                } else if (hit.kind == HIT_COLOR || hit.kind == ClickGuiView.HIT_NUMBER) {
                    gui.editor().open(hit.kind == HIT_COLOR ? Popup.COLOR : Popup.NUMBER, (Setting) hit.payload);
                    hits.clear();
                } else if (hit.kind == HIT_SLIDER) {
                    dragSetting = (Setting) hit.payload;
                    doubleSlider = twice;
                    sliderStartX = mouseX;
                    sliderMoved = false;
                    dragX = hit.x;
                    dragW = hit.w;
                }
            }
        }
        if (dragSetting != null) {
            sliderMoved |= Math.abs(mouseX - sliderStartX) > 3;
            if (!doubleSlider || sliderMoved) applySlider(dragSetting, mouseX);
            if (!left) {
                if (doubleSlider && !sliderMoved) dragSetting.reset();
                if (sliderMoved) controls.doubleClick(null, 0, 0, 0);
                dragSetting = null;
            }
        }
        if (gui.isDraggingPanel()) {
            if (left) {
                gui.dragPanel(guiCanvasX(), guiCanvasY());
                if (gui.dragMoved()) guiDragged = true;
            } else {
                boolean moved = gui.endPanelDrag();
                if (moved || guiDragged) {
                    controls.doubleClick(null, 0, 0, 0);
                    guiLayoutDirty = true;
                    guiLayoutSavedAt = System.currentTimeMillis();
                }
                guiDragged = false;
            }
        }
        if (right && !prevRight) {
            Hit hit = hitAt(mouseX, mouseY);
            dragSetting = null;
            boolean profileOpen = gui.isProfileMenuOpen();
            clearCaptureState();
            if (profileOpen) {
                gui.setProfileMenuOpen(false);
                hits.clear();
                return;
            }
            if (hit != null && (hit.kind == HIT_BOOL || hit.kind == HIT_MODE
                    || hit.kind == HIT_SLIDER || hit.kind == ClickGuiView.HIT_NUMBER
                    || hit.kind == HIT_COLOR || hit.kind == HIT_TEXT
                    || hit.kind == HIT_SETTING_KEY)) {
                ((Setting) hit.payload).reset();
            } else if (hit != null && hit.kind == HIT_KEYBIND) {
                ((AacModule) hit.payload).setKeybind(-1);
            } else if (hit != null && hit.kind == HIT_MENUKEY) {
                RootState.get().resetMenuKey();
            } else if (hit != null && hit.kind == HIT_SEARCH) {
                gui.setSearch("");
                gui.setFilter(ClickGuiState.Filter.ALL);
                searching = true;
            } else if (hit != null && (hit.kind == HIT_DRAG || hit.kind == HIT_CATEGORY)) {
                Category category = hit.kind == HIT_CATEGORY ? (Category) hit.payload : Category.byId((String) hit.payload);
                if (category != null) {
                    if ((modifiers() & ClickGuiKeys.SHIFT) != 0) {
                        gui.resetPanel(category);
                        markGuiChanged();
                        hits.clear();
                    } else togglePanel(category);
                }
            } else if (hit != null && hit.kind == HIT_MODULE) {
                AacModule m = (AacModule) hit.payload;
                gui.selectModule(m.id());
                gui.preferences().visit(m.id());
                controls.sound(Cue.SELECT);
                markGuiChanged();
            }
        }
    }

    private void scrollClickGui(int wheel) {
        if (gui.isDraggingPanel()) return;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.kind != ClickGuiView.HIT_PANEL && hit.kind != ClickGuiView.HIT_PROFILE_MENU) continue;
            if (hit.contains(mouseX, mouseY)) {
                if (!gui.isProfileMenuOpen()) {
                    clearCaptureState();
                    markGuiChanged();
                }
                ((java.util.function.IntConsumer) hit.payload).accept(wheel > 0 ? -1 : 1);
                return;
            }
            if (gui.isProfileMenuOpen()) return;
        }
    }

    /** Loads persisted floating panel/toolbar positions exactly once per session. */
    private void loadClickGuiLayout() {
        if (guiLayoutLoaded) return;
        guiLayoutLoaded = true;
        try {
            java.io.File f = new java.io.File(dev.aac.core.AacPaths.home(), "config.json");
            if (!f.isFile()) return;
            byte[] bytes = java.nio.file.Files.readAllBytes(f.toPath());
            Object parsed = dev.aac.core.state.Json.parse(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
            Object layout = dev.aac.core.state.Json.asObject(parsed).get("clickGuiLayout");
            if (layout instanceof java.util.Map) {
                gui.loadLayout(dev.aac.core.state.Json.asObject(layout));
            }
        } catch (Throwable ignored) {
        }
    }

    /** Writes the floating panel/toolbar layout into config.json while preserving other fields. */
    private void saveClickGuiLayout() {
        try {
            java.io.File f = new java.io.File(dev.aac.core.AacPaths.home(), "config.json");
            java.io.File parent = f.getParentFile();
            if (parent != null) parent.mkdirs();
            java.util.Map<String, Object> root = new java.util.LinkedHashMap<String, Object>();
            if (f.isFile()) {
                try {
                    byte[] bytes = java.nio.file.Files.readAllBytes(f.toPath());
                    root = dev.aac.core.state.Json.asObject(dev.aac.core.state.Json.parse(
                            new String(bytes, java.nio.charset.StandardCharsets.UTF_8)));
                } catch (RuntimeException ignored) {
                }
            }
            root.put("clickGuiLayout", gui.layoutToMap());
            String json = dev.aac.core.state.Json.stringify(root, true);
            java.nio.file.Path target = f.toPath();
            java.nio.file.Path tmp = java.nio.file.Files.createTempFile(parent == null ? null : parent.toPath(),
                    "aac-config-", ".tmp");
            try {
                java.nio.file.Files.write(tmp, json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                java.nio.file.Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } finally {
                java.nio.file.Files.deleteIfExists(tmp);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Converts screen-space mouse pixels into the ClickGUI's virtual canvas coordinates. */
    private float guiCanvasX() {
        float scale = ClickGuiView.canvasScale(guiDrawW, guiDrawH);
        if (scale <= 0.01f) return mouseX;
        return (mouseX - ClickGuiView.canvasOriginX(guiDrawW, guiDrawH)) / scale;
    }

    private float guiCanvasY() {
        float scale = ClickGuiView.canvasScale(guiDrawW, guiDrawH);
        if (scale <= 0.01f) return mouseY;
        return (mouseY - ClickGuiView.canvasOriginY(guiDrawW, guiDrawH)) / scale;
    }

    private void handleHudEditorMouse(boolean left, boolean right) {
        if (left && !prevLeft) {
            Hit hit = hitAt(mouseX, mouseY);
            if (hit != null && hit.kind == HIT_HUD) {
                draggingHit = hit;
                layoutState.beginDrag((String) hit.payload, mouseX, mouseY, (int) hit.x, (int) hit.y,
                        (int) hit.w, (int) hit.h);
            }
        } else if (left && layoutState.isDragging()) {
            Hit h = draggingHit;
            int ww = h == null ? 40 : (int) h.w;
            int wh = h == null ? 14 : (int) h.h;
            layoutState.drag(mouseX, mouseY, ww, wh, layoutScreenW, layoutScreenH);
        } else if (!left && layoutState.isDragging()) {
            layoutState.endDrag();
            draggingHit = null;
            saveLayout();
        }
        if (right && !prevRight) {
            layoutState.reset();
            saveLayout();
        }
    }

    private void loadLayout() {
        if (layoutLoaded) return;
        layoutLoaded = true;
        try {
            java.io.File f = new java.io.File(dev.aac.core.AacPaths.home(), "hud.json");
            if (!f.isFile()) return;
            byte[] bytes = java.nio.file.Files.readAllBytes(f.toPath());
            Object parsed = dev.aac.core.state.Json.parse(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
            layoutState.load(dev.aac.core.state.Json.asObject(parsed));
        } catch (Throwable ignored) {
        }
    }

    private void saveLayout() {
        try {
            java.io.File f = new java.io.File(dev.aac.core.AacPaths.home(), "hud.json");
            java.io.File parent = f.getParentFile();
            if (parent != null) parent.mkdirs();
            String json = dev.aac.core.state.Json.stringify(layoutState.toMap(), true);
            java.nio.file.Files.write(f.toPath(), json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
        }
    }

    /** Switches to a named profile, saving the current one first. */
    private void switchProfile(String name) {
        try {
            RootState state = RootState.get();
            if (state.profiles() == null || name == null) return;
            if (name.equals(state.activeProfile())) {
                state.saveActiveProfile();
                return;
            }
            state.saveActiveProfile();
            state.switchProfile(name);
        } catch (Throwable ignored) {
        }
    }

    private void createNextProfile() {
        try {
            RootState state = RootState.get();
            if (state.profiles() == null) return;
            List<String> names = state.profiles().list();
            int index = 2;
            while (names.contains("profile-" + index)) index++;
            state.createProfile("profile-" + index);
        } catch (Throwable ignored) {
        }
    }

    private void applySlider(Setting s, int mx) {
        if (dragW <= 0) return;
        double frac = (mx - dragX) / (double) dragW;
        if (frac < 0.0) frac = 0.0;
        if (frac > 1.0) frac = 1.0;
        s.setNumber(s.min() + frac * (s.max() - s.min()));
    }

    private Hit hitAt(int mx, int my) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (h.contains(mx, my)) return h;
            if (gui.editor().active() && h.kind == ClickGuiView.HIT_POPUP) return null;
            // Clicking outside a dropdown dismisses it without activating a control behind it.
            if (gui.isProfileMenuOpen() && (h.kind == ClickGuiView.HIT_PROFILE_MENU
                    || h.kind == ClickGuiView.HIT_PANEL)) return null;
        }
        return null;
    }

    // ---- drawing -----------------------------------------------------------

    private void drawClickGui(int w, int h) {
        guiDrawW = w;
        guiDrawH = h;
        hits.clear();
        if (guiLayoutDirty && System.currentTimeMillis() - guiLayoutSavedAt >= 600L) {
            guiLayoutDirty = false;
            saveClickGuiLayout();
        }
        // Some clients leave flat shading enabled. HSV and opacity ramps need interpolation.
        int prior = 0;
        try {
            if (glGetInteger != null && glShadeModel != null) {
                prior = (Integer) glGetInteger.invoke(null, 0x0B54); // GL_SHADE_MODEL
                if (prior == 0x1D00) glShadeModel.invoke(null, 0x1D01); // GL_FLAT -> GL_SMOOTH
            }
        } catch (ReflectiveOperationException ignored) {
            prior = 0;
        }
        try {
            clickGuiView.render(this, gui, listeningBind, searching, w, h, System.currentTimeMillis());
        } finally {
            if (prior == 0x1D00) {
                try { glShadeModel.invoke(null, prior); } catch (ReflectiveOperationException ignored) { }
            }
        }
    }

    private void drawFrame() throws Exception {
        int w;
        int h;
        boolean depthWas = false, cullWas = false, alphaWas = false, lightWas = false, fogWas = false;
        boolean blendWas = false, textureWas = false;
        if (cbMode) {
            int dw = ((Integer) dGetWidth.invoke(null)).intValue();
            int dh = ((Integer) dGetHeight.invoke(null)).intValue();
            w = Math.max(1, dw / 2);
            h = Math.max(1, dh / 2);
            // Our overlay hook runs before Display.update(), after the world and GUIs are drawn.
            // Snapshot the fixed-function state left behind by CB, then isolate our 2D pass.
            depthWas = glFlag(GL_DEPTH_TEST, false);
            cullWas = glFlag(GL_CULL_FACE, false);
            alphaWas = glFlag(GL_ALPHA_TEST, false);
            lightWas = glFlag(GL_LIGHTING, false);
            fogWas = glFlag(GL_FOG, false);
            blendWas = glFlag(GL_BLEND, false);
            textureWas = glFlag(GL_TEXTURE_2D, false);
            disableIf(GL_CULL_FACE);
            disableIf(GL_ALPHA_TEST);
            disableIf(GL_LIGHTING);
            disableIf(GL_FOG);
            disableIf(GL_DEPTH_TEST);
            // GUI ortho projection (y down). Vertices are emitted at z=0, so keep zero inside near/far.
            glMatrixMode.invoke(null, Integer.valueOf(GL_PROJECTION));
            glPush.invoke(null);
            glLoadIdentity.invoke(null);
            glOrtho.invoke(null, Double.valueOf(0), Double.valueOf(w), Double.valueOf(h), Double.valueOf(0),
                    Double.valueOf(-2000), Double.valueOf(2000));
            glMatrixMode.invoke(null, Integer.valueOf(GL_MODELVIEW));
            glPush.invoke(null);
            glLoadIdentity.invoke(null);
        } else {
            Object res = ctScaled.newInstance(activeMc != null ? activeMc : mc);
            w = fScaledW.getInt(res);
            h = fScaledH.getInt(res);
            glPush.invoke(null);
        }
        glEnable.invoke(null, Integer.valueOf(GL_BLEND));
        glBlendFunc.invoke(null, Integer.valueOf(GL_SRC_ALPHA), Integer.valueOf(GL_ONE_MINUS_SRC_ALPHA));
        textMode = false;
        setTextMode(true);
        try {
            if (inWorldNow && currentScreen() == null) drawHud(w, h);
            if (gui.isOpen()) {
                if (gui.isHudEditor()) {
                    drawHudEditor(w, h);
                } else {
                    if (!guiLogged) {
                        guiLogged = true;
                        AacLog.info("clickgui drawn first time on " + w + "x" + h + " at mouse " + mouseX + "," + mouseY);
                    }
                    drawClickGui(w, h);
                }
            }
        } finally {
            setTextMode(true);
            glDisable.invoke(null, Integer.valueOf(GL_BLEND));
            if (cbMode) {
                glPop.invoke(null);
                glMatrixMode.invoke(null, Integer.valueOf(GL_PROJECTION));
                glPop.invoke(null);
                glMatrixMode.invoke(null, Integer.valueOf(GL_MODELVIEW));
                if (blendWas) glEnable.invoke(null, Integer.valueOf(GL_BLEND));
                if (textureWas) glEnable.invoke(null, Integer.valueOf(GL_TEXTURE_2D));
                else glDisable.invoke(null, Integer.valueOf(GL_TEXTURE_2D));
                restoreFlag(GL_DEPTH_TEST, depthWas);
                restoreFlag(GL_CULL_FACE, cullWas);
                restoreFlag(GL_ALPHA_TEST, alphaWas);
                restoreFlag(GL_LIGHTING, lightWas);
                restoreFlag(GL_FOG, fogWas);
                textMode = textureWas;
            } else {
                glPop.invoke(null);
            }
        }
    }

    private boolean glFlag(int cap, boolean fallback) {
        if (glIsEnabled == null) return fallback;
        try {
            return ((Boolean) glIsEnabled.invoke(null, Integer.valueOf(cap))).booleanValue();
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private void disableIf(int cap) {
        try {
            glDisable.invoke(null, Integer.valueOf(cap));
        } catch (Throwable ignored) {
        }
    }

    private void restoreFlag(int cap, boolean enabled) {
        try {
            if (enabled) glEnable.invoke(null, Integer.valueOf(cap));
            else glDisable.invoke(null, Integer.valueOf(cap));
        } catch (Throwable ignored) {
        }
    }

    private Object findMcField(Object receiver) {
        if (receiver == null) return null;
        for (Class<?> c = receiver.getClass(); c != null; c = c.getSuperclass()) {
            Field[] fs;
            try {
                fs = c.getDeclaredFields();
            } catch (Throwable t) {
                continue;
            }
            for (int i = 0; i < fs.length; i++) {
                Field f = fs[i];
                if (!mcClass.isAssignableFrom(f.getType())) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(receiver);
                    if (v != null) return v;
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    private void drawInventoryBlurIfNeeded() {
        try {
            InventoryBlurModule module = enabledModule(RootState.get().modules(), "inventory_blur",
                    InventoryBlurModule.class);
            if (module == null) return;
            Object screen = currentScreen();
            if (!isInventoryScreen(screen, names)) return;
            if (module.blurAlpha() > 0f && module.blurRadius() > 0f) {
                if (drawFramebufferBlur(module)) return;
            }
            int argb = inventoryOverlayArgb(module);
            if ((argb >>> 24) == 0) return;
            drawFullscreenOverlay(argb);
        } catch (Throwable ignored) {
        }
    }

    /** True for GuiInventory/GuiChest/GuiContainer style screens across obfuscated names. */
    static boolean isInventoryScreen(Object screen, NameResolver resolver) {
        if (screen == null) return false;
        Class<?> type = screen.getClass();
        String inventory = resolver == null ? null
                : resolver.className("net/minecraft/client/gui/inventory/GuiInventory");
        String chest = resolver == null ? null
                : resolver.className("net/minecraft/client/gui/inventory/GuiChest");
        String container = resolver == null ? null
                : resolver.className("net/minecraft/client/gui/inventory/GuiContainer");
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            String simple = c.getSimpleName();
            if ("GuiInventory".equals(simple) || "GuiChest".equals(simple)
                    || "GuiContainer".equals(simple)) return true;
            String runtime = c.getName().replace('.', '/');
            if (inventory != null && runtime.equals(inventory)) return true;
            if (chest != null && runtime.equals(chest)) return true;
            if (container != null && runtime.equals(container)) return true;
        }
        return false;
    }

    private boolean ensureBlurBindings() {
        if (blurBound) return !blurUnavailable;
        blurBound = true;
        try {
            if (cbMode || names == null) {
                blurUnavailable = true;
                return false;
            }
            Class<?> gl = Class.forName("org.lwjgl.opengl.GL11", false, loader);
            if (glMatrixMode == null) glMatrixMode = gl.getMethod("glMatrixMode", int.class);
            if (glLoadIdentity == null) glLoadIdentity = gl.getMethod("glLoadIdentity");
            if (glOrtho == null) {
                glOrtho = gl.getMethod("glOrtho", double.class, double.class, double.class,
                        double.class, double.class, double.class);
            }
            glBindTexture = gl.getMethod("glBindTexture", int.class, int.class);
            glTexCoord2f = gl.getMethod("glTexCoord2f", float.class, float.class);
            String fbName = names.className("net/minecraft/client/shader/Framebuffer");
            String getFb = names.methodName("net/minecraft/client/Minecraft", "getFramebuffer",
                    "()Lnet/minecraft/client/shader/Framebuffer;");
            if (fbName == null || getFb == null) {
                blurUnavailable = true;
                return false;
            }
            Class<?> fb = Class.forName(fbName.replace('/', '.'), false, loader);
            ctFramebuffer = fb.getConstructor(int.class, int.class, boolean.class);
            ctFramebuffer.setAccessible(true);
            mGetFramebuffer = findMethod(mcClass, getFb, new Class<?>[0]);
            String bindName = names.methodName("net/minecraft/client/shader/Framebuffer",
                    "bindFramebuffer", "(Z)V");
            String filterName = names.methodName("net/minecraft/client/shader/Framebuffer",
                    "setFramebufferFilter", "(I)V");
            String deleteName = names.methodName("net/minecraft/client/shader/Framebuffer",
                    "deleteFramebuffer", "()V");
            mFbBind = findMethod(fb, bindName, new Class<?>[]{boolean.class});
            mFbSetFilter = findMethod(fb, filterName, new Class<?>[]{int.class});
            mFbDelete = findMethod(fb, deleteName, new Class<?>[0]);
            fFbWidth = findField(fb, names.fieldName("net/minecraft/client/shader/Framebuffer",
                    "framebufferWidth"));
            fFbHeight = findField(fb, names.fieldName("net/minecraft/client/shader/Framebuffer",
                    "framebufferHeight"));
            fFbTexture = findField(fb, names.fieldName("net/minecraft/client/shader/Framebuffer",
                    "framebufferTexture"));
            if (mGetFramebuffer == null || mFbBind == null || mFbSetFilter == null
                    || fFbWidth == null || fFbHeight == null || fFbTexture == null) {
                blurUnavailable = true;
                return false;
            }
            return true;
        } catch (Throwable t) {
            blurUnavailable = true;
            return false;
        }
    }

    private boolean ensureBlurBuffers(int width, int height, int levels) {
        if (blurFbs.length == levels && blurBufferW == width && blurBufferH == height) return true;
        try {
            Object[] oldBuffers = blurFbs;
            blurFbs = new Object[0];
            blurBufferW = blurBufferH = blurBufferLevels = 0;
            for (Object old : oldBuffers) {
                if (old != null && mFbDelete != null) {
                    try {
                        mFbDelete.invoke(old);
                    } catch (Throwable ignored) {
                    }
                }
            }
            Object[] fresh = new Object[levels];
            for (int i = 0; i < levels; i++) {
                int w = InventoryBlurModule.scaledDimension(width, i + 1);
                int h = InventoryBlurModule.scaledDimension(height, i + 1);
                Object fb = ctFramebuffer.newInstance(Integer.valueOf(w), Integer.valueOf(h),
                        Boolean.FALSE);
                mFbSetFilter.invoke(fb, Integer.valueOf(9729));
                if (fFbTexture.getInt(fb) < 0) {
                    blurUnavailable = true;
                    return false;
                }
                fresh[i] = fb;
            }
            blurFbs = fresh;
            blurBufferW = width;
            blurBufferH = height;
            blurBufferLevels = levels;
            return true;
        } catch (Throwable t) {
            blurFbs = new Object[0];
            blurBufferW = blurBufferH = blurBufferLevels = 0;
            return false;
        }
    }

    private boolean drawFramebufferBlur(InventoryBlurModule module) {
        return drawFramebufferBlur(module.blurLevels(), module.blurAlpha());
    }

    private boolean drawFramebufferBlur(int levels, float alpha) {
        if (!ensureBlurBindings()) return false;
        Object main = null;
        boolean blendWas = false, textureWas = false, depthWas = false;
        boolean cullWas = false, alphaWas = false, lightWas = false, fogWas = false;
        boolean pushed = false, stateSaved = false;
        try {
            Object mcObj = activeMc != null ? activeMc : mc;
            if (mcObj == null) return false;
            main = mGetFramebuffer.invoke(mcObj);
            if (main == null) return false;
            int fbW = fFbWidth.getInt(main);
            int fbH = fFbHeight.getInt(main);
            int mainTexture = fFbTexture.getInt(main);
            if (fbW <= 1 || fbH <= 1 || mainTexture < 0) return false;
            if (levels <= 0 || !ensureBlurBuffers(fbW, fbH, levels)) return false;
            if (ctScaled == null || fScaledW == null || fScaledH == null) return false;
            Object res = ctScaled.newInstance(mcObj);
            int screenW = fScaledW.getInt(res);
            int screenH = fScaledH.getInt(res);
            if (screenW <= 0 || screenH <= 0) return false;
            blendWas = glFlag(GL_BLEND, false);
            textureWas = glFlag(GL_TEXTURE_2D, false);
            depthWas = glFlag(GL_DEPTH_TEST, false);
            cullWas = glFlag(GL_CULL_FACE, false);
            alphaWas = glFlag(GL_ALPHA_TEST, false);
            lightWas = glFlag(GL_LIGHTING, false);
            fogWas = glFlag(GL_FOG, false);
            stateSaved = true;
            disableIf(GL_CULL_FACE);
            disableIf(GL_ALPHA_TEST);
            disableIf(GL_LIGHTING);
            disableIf(GL_FOG);
            disableIf(GL_DEPTH_TEST);
            disableIf(GL_BLEND);
            glMatrixMode.invoke(null, Integer.valueOf(GL_PROJECTION));
            glPush.invoke(null);
            glMatrixMode.invoke(null, Integer.valueOf(GL_MODELVIEW));
            glPush.invoke(null);
            pushed = true;
            int srcTexture = mainTexture;
            for (int i = 0; i < levels; i++) {
                Object dst = blurFbs[i];
                int dw = fFbWidth.getInt(dst);
                int dh = fFbHeight.getInt(dst);
                blurPass(dst, srcTexture, dw, dh);
                srcTexture = fFbTexture.getInt(dst);
            }
            for (int i = levels - 2; i >= 0; i--) {
                Object dst = blurFbs[i];
                Object src = blurFbs[i + 1];
                blurPass(dst, fFbTexture.getInt(src), fFbWidth.getInt(dst), fFbHeight.getInt(dst));
            }
            mFbBind.invoke(main, Boolean.TRUE);
            glMatrixMode.invoke(null, Integer.valueOf(GL_PROJECTION));
            glPop.invoke(null);
            glMatrixMode.invoke(null, Integer.valueOf(GL_MODELVIEW));
            glPop.invoke(null);
            pushed = false;
            glEnable.invoke(null, Integer.valueOf(GL_BLEND));
            glBlendFunc.invoke(null, Integer.valueOf(GL_SRC_ALPHA), Integer.valueOf(GL_ONE_MINUS_SRC_ALPHA));
            glEnable.invoke(null, Integer.valueOf(GL_TEXTURE_2D));
            textMode = true;
            glColor4f.invoke(null, Float.valueOf(1f), Float.valueOf(1f), Float.valueOf(1f),
                    Float.valueOf(alpha));
            glBindTexture.invoke(null, Integer.valueOf(0x0DE1),
                    Integer.valueOf(fFbTexture.getInt(blurFbs[0])));
            glBegin.invoke(null, Integer.valueOf(GL_QUADS));
            glTexCoord2f.invoke(null, Float.valueOf(0f), Float.valueOf(1f));
            glVertex2f.invoke(null, Float.valueOf(0f), Float.valueOf(0f));
            glTexCoord2f.invoke(null, Float.valueOf(1f), Float.valueOf(1f));
            glVertex2f.invoke(null, Float.valueOf(screenW), Float.valueOf(0f));
            glTexCoord2f.invoke(null, Float.valueOf(1f), Float.valueOf(0f));
            glVertex2f.invoke(null, Float.valueOf(screenW), Float.valueOf(screenH));
            glTexCoord2f.invoke(null, Float.valueOf(0f), Float.valueOf(0f));
            glVertex2f.invoke(null, Float.valueOf(0f), Float.valueOf(screenH));
            glEnd.invoke(null);
            glBindTexture.invoke(null, Integer.valueOf(0x0DE1), Integer.valueOf(0));
            return true;
        } catch (Throwable t) {
            if (!blurErrorLogged) {
                blurErrorLogged = true;
                AacLog.warn("inventory_blur GPU blur unavailable, using dim fallback: " + t);
            }
            return false;
        } finally {
            if (pushed) {
                try {
                    glMatrixMode.invoke(null, Integer.valueOf(GL_PROJECTION));
                    glPop.invoke(null);
                    glMatrixMode.invoke(null, Integer.valueOf(GL_MODELVIEW));
                    glPop.invoke(null);
                } catch (Throwable ignored) {
                }
            }
            if (main != null) {
                try {
                    mFbBind.invoke(main, Boolean.TRUE);
                } catch (Throwable ignored) {
                }
            }
            if (stateSaved) {
                restoreFlag(GL_TEXTURE_2D, textureWas);
                restoreFlag(GL_BLEND, blendWas);
                restoreFlag(GL_DEPTH_TEST, depthWas);
                restoreFlag(GL_CULL_FACE, cullWas);
                restoreFlag(GL_ALPHA_TEST, alphaWas);
                restoreFlag(GL_LIGHTING, lightWas);
                restoreFlag(GL_FOG, fogWas);
                textMode = textureWas;
            }
        }
    }

    private void blurPass(Object target, int sourceTexture, int width, int height) throws Exception {
        mFbBind.invoke(target, Boolean.TRUE);
        glDisable.invoke(null, Integer.valueOf(GL_BLEND));
        glEnable.invoke(null, Integer.valueOf(GL_TEXTURE_2D));
        glColor4f.invoke(null, Float.valueOf(1f), Float.valueOf(1f), Float.valueOf(1f), Float.valueOf(1f));
        glBindTexture.invoke(null, Integer.valueOf(0x0DE1), Integer.valueOf(sourceTexture));
        glMatrixMode.invoke(null, Integer.valueOf(GL_PROJECTION));
        glLoadIdentity.invoke(null);
        glOrtho.invoke(null, Double.valueOf(0.0), Double.valueOf(width), Double.valueOf(0.0),
                Double.valueOf(height), Double.valueOf(-1.0), Double.valueOf(1.0));
        glMatrixMode.invoke(null, Integer.valueOf(GL_MODELVIEW));
        glLoadIdentity.invoke(null);
        glBegin.invoke(null, Integer.valueOf(GL_QUADS));
        glTexCoord2f.invoke(null, Float.valueOf(0f), Float.valueOf(0f));
        glVertex2f.invoke(null, Float.valueOf(0f), Float.valueOf(0f));
        glTexCoord2f.invoke(null, Float.valueOf(1f), Float.valueOf(0f));
        glVertex2f.invoke(null, Float.valueOf(width), Float.valueOf(0f));
        glTexCoord2f.invoke(null, Float.valueOf(1f), Float.valueOf(1f));
        glVertex2f.invoke(null, Float.valueOf(width), Float.valueOf(height));
        glTexCoord2f.invoke(null, Float.valueOf(0f), Float.valueOf(1f));
        glVertex2f.invoke(null, Float.valueOf(0f), Float.valueOf(height));
        glEnd.invoke(null);
    }

    /** Returns the black overlay ARGB alpha; BLUR mode uses a lighter fallback dim. */
    static int inventoryOverlayArgb(InventoryBlurModule module) {
        if (module == null || !module.isEnabled()) return 0;
        float alpha = module.renderAlpha();
        if (!(alpha > 0f)) return 0;
        if (alpha > 1f) alpha = 1f;
        int a = Math.round(alpha * 255f);
        return a <= 0 ? 0 : ((a << 24) | (module.color() & 0x00FFFFFF));
    }

    private void drawFullscreenOverlay(int argb) throws Exception {
        if (glPush == null || glBegin == null) return;
        int w, h;
        boolean depthWas = false, cullWas = false, alphaWas = false, lightWas = false, fogWas = false;
        boolean blendWas = glFlag(GL_BLEND, false), textureWas = glFlag(GL_TEXTURE_2D, false);
        if (cbMode) {
            int dw = ((Integer) dGetWidth.invoke(null)).intValue();
            int dh = ((Integer) dGetHeight.invoke(null)).intValue();
            w = Math.max(1, dw / 2);
            h = Math.max(1, dh / 2);
            depthWas = glFlag(GL_DEPTH_TEST, false);
            cullWas = glFlag(GL_CULL_FACE, false);
            alphaWas = glFlag(GL_ALPHA_TEST, false);
            lightWas = glFlag(GL_LIGHTING, false);
            fogWas = glFlag(GL_FOG, false);
            disableIf(GL_CULL_FACE);
            disableIf(GL_ALPHA_TEST);
            disableIf(GL_LIGHTING);
            disableIf(GL_FOG);
            disableIf(GL_DEPTH_TEST);
            glMatrixMode.invoke(null, Integer.valueOf(GL_PROJECTION));
            glPush.invoke(null);
            glLoadIdentity.invoke(null);
            glOrtho.invoke(null, Double.valueOf(0), Double.valueOf(w), Double.valueOf(h), Double.valueOf(0),
                    Double.valueOf(-2000), Double.valueOf(2000));
            glMatrixMode.invoke(null, Integer.valueOf(GL_MODELVIEW));
            glPush.invoke(null);
            glLoadIdentity.invoke(null);
        } else {
            Object res = ctScaled.newInstance(activeMc != null ? activeMc : mc);
            w = fScaledW.getInt(res);
            h = fScaledH.getInt(res);
            glPush.invoke(null);
        }
        try {
            glEnable.invoke(null, Integer.valueOf(GL_BLEND));
            glBlendFunc.invoke(null, Integer.valueOf(GL_SRC_ALPHA), Integer.valueOf(GL_ONE_MINUS_SRC_ALPHA));
            setTextMode(false);
            setColor(argb);
            glBegin.invoke(null, Integer.valueOf(GL_QUADS));
            glVertex2f.invoke(null, Float.valueOf(0f), Float.valueOf(0f));
            glVertex2f.invoke(null, Float.valueOf(w), Float.valueOf(0f));
            glVertex2f.invoke(null, Float.valueOf(w), Float.valueOf(h));
            glVertex2f.invoke(null, Float.valueOf(0f), Float.valueOf(h));
            glEnd.invoke(null);
        } finally {
            setTextMode(textureWas);
            if (cbMode) {
                glPop.invoke(null);
                glMatrixMode.invoke(null, Integer.valueOf(GL_PROJECTION));
                glPop.invoke(null);
                glMatrixMode.invoke(null, Integer.valueOf(GL_MODELVIEW));
                if (blendWas) glEnable.invoke(null, Integer.valueOf(GL_BLEND));
                else glDisable.invoke(null, Integer.valueOf(GL_BLEND));
                restoreFlag(GL_DEPTH_TEST, depthWas);
                restoreFlag(GL_CULL_FACE, cullWas);
                restoreFlag(GL_ALPHA_TEST, alphaWas);
                restoreFlag(GL_LIGHTING, lightWas);
                restoreFlag(GL_FOG, fogWas);
            } else {
                glPop.invoke(null);
                if (!blendWas) glDisable.invoke(null, Integer.valueOf(GL_BLEND));
            }
            if (textureWas) glEnable.invoke(null, Integer.valueOf(GL_TEXTURE_2D));
            else glDisable.invoke(null, Integer.valueOf(GL_TEXTURE_2D));
            textMode = textureWas;
        }
    }

    /** Maps a module font size (relative to its default) and scale onto the 9px HUD baseline. */
    static float hudTextSize(int fontSize, int referenceFontSize, double scale) {
        double base = referenceFontSize <= 0 ? 10.0 : referenceFontSize;
        double size = fontSize <= 0 ? base : fontSize;
        double multiplier = Double.isNaN(scale) || scale <= 0.0 ? 1.0 : scale;
        double result = 9.0 * (size / base) * Math.max(0.25, Math.min(4.0, multiplier));
        return (float) Math.max(4.0, Math.min(96.0, result));
    }

    static int hudLineHeight(float textSize) {
        return Math.max(8, Math.round(textSize + 3f));
    }

    /** Multiplies the alpha channel of an ARGB color by a clamped opacity factor. */
    static int applyOpacity(int argb, double opacity) {
        double factor = Double.isNaN(opacity) ? 1.0 : Math.max(0.0, Math.min(1.0, opacity));
        int alpha = (int) Math.round(((argb >>> 24) & 0xFF) * factor);
        return (alpha << 24) | (argb & 0x00FFFFFF);
    }

    static int[] shiftedPosition(int[] pos, int dx, int dy) {
        int[] base = pos == null ? new int[] {0, 0} : pos;
        return new int[] {base[0] + dx, base[1] + dy};
    }

    static int rainbowColor(long millis, int offset) {
        double phase = ((millis % 4000L) / 4000.0) * Math.PI * 2.0 + offset;
        int r = (int) Math.round(127.0 + 128.0 * Math.sin(phase));
        int g = (int) Math.round(127.0 + 128.0 * Math.sin(phase + 2.0943951));
        int b = (int) Math.round(127.0 + 128.0 * Math.sin(phase + 4.1887902));
        return 0xFF000000 | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
    }

    private static int clamp255(int value) {
        return value < 0 ? 0 : (value > 255 ? 255 : value);
    }

    /** Case-insensitive comma/whitespace token match; an empty filter matches everything. */
    static boolean matchesFilter(String filter, String name) {
        if (filter == null || filter.trim().isEmpty()) return true;
        if (name == null) return false;
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        for (String token : filter.toLowerCase(java.util.Locale.ROOT).split("[,\\s]+")) {
            if (!token.isEmpty() && lower.contains(token)) return true;
        }
        return false;
    }

    private void drawHud(int w, int h) {
        drawHudInternal(w, h, false);
    }

    private void drawHudEditor(int w, int h) {
        hits.clear();
        drawHudInternal(w, h, true);
        String hint = "HUD editor: drag widgets  |  RMB reset  |  "
                + KeyNames.menuName(RootState.get().menuKey()) + " close";
        int hw = textWidth(hint);
        rect((w - hw) / 2 - 6, h - 16, hw + 12, 13, C_BG);
        text(hint, (w - hw) / 2, h - 13, C_ACCENT);
    }

    static HudLayout.Box placeWidget(HudEditorState state, String id, int screenW, int screenH,
                                     int width, int height, int defX, int defY,
                                     HudLayout.Anchor anchor, int offsetX, int offsetY) {
        int[] saved = state == null ? null : state.position(id);
        if (saved != null) return new HudLayout.Box(saved[0] + offsetX, saved[1] + offsetY, width, height);
        if (anchor == null) return new HudLayout.Box(defX + offsetX, defY + offsetY, width, height);
        return HudLayout.place(anchor, screenW, screenH, width, height, offsetX, offsetY);
    }

    private HudLayout.Anchor anchorFor(RootState state, String id) {
        String moduleId = HudVisibilityModel.moduleFor(id);
        if ("scoreboard".equals(id)) moduleId = "scoreboard";
        AacModule module = moduleId == null ? null : state.modules().get(moduleId);
        if (module instanceof WatermarkModule) return ((WatermarkModule) module).anchor();
        if (module instanceof CoordsFpsModule) return ((CoordsFpsModule) module).anchor();
        if (module instanceof TextGuiModule) return ((TextGuiModule) module).anchor();
        if (module instanceof PotionStatusModule) return ((PotionStatusModule) module).anchor();
        if (module instanceof ArmorStatusModule) return ((ArmorStatusModule) module).anchor();
        if (module instanceof RadarModule) return ((RadarModule) module).anchor();
        if (module instanceof ClockModule) return ((ClockModule) module).anchor();
        if (module instanceof CompassModule) return ((CompassModule) module).anchor();
        if (module instanceof ReachDisplayModule) return ((ReachDisplayModule) module).anchor();
        if (module instanceof DuelInfoModule) return ((DuelInfoModule) module).anchor();
        if (module instanceof TargetIndicatorModule) return ((TargetIndicatorModule) module).anchor();
        if (module instanceof ScoreboardModule) return ((ScoreboardModule) module).anchor();
        if (module instanceof KeystrokesModule) return ((KeystrokesModule) module).anchor();
        return null;
    }

    private int[] position(String id, int w, int h, int width, int height, int defX, int defY,
                           int offsetX, int offsetY) {
        HudLayout.Box box = placeWidget(layoutState, id, w, h, width, height, defX, defY,
                anchorFor(RootState.get(), id), offsetX, offsetY);
        return new int[]{box.x, box.y};
    }

    private int[] posOr(String id, int defX, int defY) {
        int[] p = layoutState.position(id);
        return p != null ? p : new int[] {defX, defY};
    }

    private void widgetOutline(boolean editor, String id, int x, int y, int ww, int wh) {
        if (!editor) return;
        rect(x - 1, y - 1, ww + 2, 1, C_ACCENT);
        rect(x - 1, y + wh, ww + 2, 1, C_ACCENT);
        rect(x - 1, y - 1, 1, wh + 2, C_ACCENT);
        rect(x + ww, y - 1, 1, wh + 2, C_ACCENT);
        hits.add(new Hit(HIT_HUD, id, x, y, ww, wh));
    }

    private void drawHudInternal(int w, int h, boolean editor) {
        if (!hudLogged) {
            hudLogged = true;
            AacLog.info("hud drawn first time on " + w + "x" + h);
        }
        loadLayout();
        layoutScreenW = w;
        layoutScreenH = h;
        RootState state = RootState.get();
        Predicate<String> visible = visibleWidgets(state.modules(), editor);
        if (!editor) drawBlocks(state.modules(), w, h);
        // Watermark (hidden when its module is disabled, except in the HUD editor).
        if (visible.test(HudEditorState.WATERMARK)) {
            WatermarkModule wm = enabledModule(state.modules(), "watermark", WatermarkModule.class);
            List<String> wmLines;
            int wmColor = C_ACCENT;
            boolean wmBackground = true, wmShadow = true;
            double wmOpacity = 1.0;
            if (wm != null) {
                int fps = 0;
                int ping = -1;
                try {
                    dev.aac.core.game.GameApi g = state.game();
                    if (g != null) fps = g.fps();
                    if (source != null) ping = source.ping();
                } catch (Throwable ignored) {
                }
                wmLines = wm.lines(fps, ping, System.currentTimeMillis(),
                        ZoneId.systemDefault().getId());
                wmColor = wm.color();
                wmBackground = wm.showBackground();
                wmShadow = wm.showShadow();
                wmOpacity = wm.opacity();
            } else if (editor) {
                WatermarkModule preview = widgetModule(state, HudEditorState.WATERMARK, WatermarkModule.class);
                String title = preview == null || preview.clientName() == null
                        || preview.clientName().trim().isEmpty() ? "AAC" : preview.clientName().trim();
                wmLines = Collections.singletonList(title);
                if (preview != null) {
                    wmColor = preview.color();
                    wmBackground = preview.showBackground();
                    wmShadow = preview.showShadow();
                    wmOpacity = preview.opacity();
                }
            } else {
                wmLines = Collections.emptyList();
            }
            if (!wmLines.isEmpty()) {
                int maxW = 0;
                for (String line : wmLines) maxW = Math.max(maxW, textWidth(line));
                int boxW = maxW + 16;
                int boxH = Math.max(14, wmLines.size() * 13 + 1);
                int[] wp = position(HudEditorState.WATERMARK, w, h, boxW, boxH, 4, 4, 0, 0);
                widgetOutline(editor, HudEditorState.WATERMARK, wp[0], wp[1], boxW, boxH);
                if (wmBackground) rect(wp[0], wp[1], boxW, boxH, applyOpacity(C_BG_DIM, wmOpacity));
                rect(wp[0], wp[1], 2, boxH, applyOpacity(wmColor, wmOpacity));
                for (int i = 0; i < wmLines.size(); i++) {
                    text(wmLines.get(i), wp[0] + 6, wp[1] + 3 + i * 13, 9f, false,
                            applyOpacity(wmColor, wmOpacity), wmShadow);
                }
            }
        }
        // Coordinates, facing direction and frame rate under the watermark.
        try {
            dev.aac.core.game.GameApi g = state.game();
            if (visible.test(HudEditorState.COORDS) && g != null && g.inWorld()) {
                CoordsFpsModule coords = widgetModule(state, HudEditorState.COORDS, CoordsFpsModule.class);
                List<String> lines;
                int color = C_TEXT;
                boolean background = true, shadow = true;
                double scale = 1.0;
                int fontSize = 10;
                int offsetX = 0, offsetY = 0;
                if (coords != null) {
                    int ping = source == null ? -1 : source.ping();
                    lines = coords.lines(g.playerX(), g.playerY(), g.playerZ(), g.yaw(), g.fps(), ping);
                    color = coords.color();
                    background = coords.showBackground();
                    shadow = coords.showShadow();
                    scale = coords.scale();
                    fontSize = coords.fontSize();
                    offsetX = coords.offsetX();
                    offsetY = coords.offsetY();
                } else {
                    lines = Collections.singletonList(HudFormats.formatCoords(g.playerX(), g.playerY(), g.playerZ())
                            + " " + HudFormats.direction(g.yaw()));
                }
                if (lines.isEmpty()) {
                    if (editor) lines = Collections.singletonList(
                            HudFormats.formatCoords(g.playerX(), g.playerY(), g.playerZ())
                                    + " " + HudFormats.direction(g.yaw()));
                    else lines = Collections.emptyList();
                }
                drawWidgetLines(editor, HudEditorState.COORDS, lines, 4, 20, 12,
                        scale, fontSize, 10, color, background, shadow, offsetX, offsetY);
            }
        } catch (Throwable ignored) {
        }
        NameProtectModule protection = enabledModule(state.modules(), "name_protect", NameProtectModule.class);
        FriendsModule friends = widgetModule(state, HudEditorState.FRIENDS, FriendsModule.class);
        drawExtraHudWidgets(state, w, h, editor, visible, protection, friends);
        drawScoreboard(state, w, h, editor);
        // Enabled module array list (right side, vertically stacked) built through TextGuiModel.
        TextGuiModule textGuiModule = enabledModule(state.modules(), "text_gui", TextGuiModule.class);
        dev.aac.core.modules.hud.TextGuiModel activeTextGui = textGuiModule == null
                ? textGui : textGuiModule.model();
        int arrayColor = textGuiModule == null ? C_ACCENT : textGuiModule.color();
        if (textGuiModule != null && "RAINBOW".equals(textGuiModule.colorMode())) {
            arrayColor = rainbowColor(System.currentTimeMillis(), 0);
        }
        int arrayFontSize = textGuiModule == null ? 10 : textGuiModule.fontSize();
        float arrayTextSize = hudTextSize(arrayFontSize, 10,
                textGuiModule == null ? 1.0 : textGuiModule.scale());
        int arrayLineH = hudLineHeight(arrayTextSize);
        boolean arrayBackground = textGuiModule == null || textGuiModule.showBackground();
        boolean arrayShadow = textGuiModule == null || textGuiModule.showShadow();
        int arrayOffsetX = textGuiModule == null ? 0 : textGuiModule.offsetX();
        int arrayOffsetY = textGuiModule == null ? 0 : textGuiModule.offsetY();
        List<dev.aac.core.modules.hud.TextGuiModel.ModuleView> views = new ArrayList<dev.aac.core.modules.hud.TextGuiModel.ModuleView>();
        if (visible.test(HudEditorState.ARRAYLIST)) {
            for (AacModule m : state.modules().enabled()) {
                views.add(new dev.aac.core.modules.hud.TextGuiModel.ModuleView(
                        m.id(), I18n.get().tr(m.nameKey()), I18n.get().tr(m.category().labelKey()), arrayColor));
            }
        }
        boolean arrayVisible = visible.test(HudEditorState.ARRAYLIST);
        if (arrayVisible && textGuiModule != null && textGuiModule.compact()) {
            List<dev.aac.core.modules.hud.TextGuiModel.Entry> compactEntries = activeTextGui.entries(views);
            StringBuilder joined = new StringBuilder();
            for (int i = 0; i < compactEntries.size(); i++) {
                if (i > 0) joined.append(' ');
                joined.append(compactEntries.get(i).name);
            }
            List<String> compactLines = joined.length() == 0
                    ? Collections.emptyList() : Collections.singletonList(joined.toString());
            int compactW = Math.max(40, Math.round(textWidthF(joined.toString(), arrayTextSize, false)) + 12);
            int[] lp = position(HudEditorState.ARRAYLIST, w, h, compactW, arrayLineH, w - compactW, 4, arrayOffsetX, arrayOffsetY);
            if (editor) widgetOutline(true, HudEditorState.ARRAYLIST, lp[0], lp[1], compactW, arrayLineH);
            if (!compactLines.isEmpty()) {
                int lw = Math.round(textWidthF(compactLines.get(0), arrayTextSize, false));
                if (arrayBackground) rect(lp[0] + compactW - lw - 12, lp[1], lw + 8, arrayLineH, C_BG_DIM);
                rect(lp[0] + compactW - 4, lp[1], 2, arrayLineH, arrayColor);
                text(compactLines.get(0), lp[0] + compactW - lw - 7, lp[1] + 2, arrayTextSize, false, arrayColor, arrayShadow);
            }
        } else {
            List<dev.aac.core.modules.hud.TextGuiModel.Entry> entries =
                    arrayVisible ? activeTextGui.entries(views) : Collections.emptyList();
            int listMaxW = 0;
            for (int i = 0; i < entries.size(); i++) {
                listMaxW = Math.max(listMaxW, Math.round(textWidthF(entries.get(i).name, arrayTextSize, false)) + 12);
            }
            int[] lp = position(HudEditorState.ARRAYLIST, w, h, Math.max(listMaxW, 40), Math.max(arrayLineH, entries.size() * arrayLineH), w - listMaxW, 4, arrayOffsetX, arrayOffsetY);
            if (editor) widgetOutline(true, HudEditorState.ARRAYLIST, lp[0], lp[1], Math.max(listMaxW, 40), Math.max(arrayLineH, entries.size() * arrayLineH));
            float y = lp[1];
            for (int i = 0; i < entries.size(); i++) {
                String name = entries.get(i).name;
                int nw = Math.round(textWidthF(name, arrayTextSize, false));
                if (arrayBackground) rect(lp[0] + listMaxW - nw - 12, y, nw + 8, arrayLineH, C_BG_DIM);
                rect(lp[0] + listMaxW - 4, y, 2, arrayLineH, arrayColor);
                text(name, lp[0] + listMaxW - nw - 7, y + 2, arrayTextSize, false, arrayColor, arrayShadow);
                y += arrayLineH;
            }
        }
        // Potion effects.
        PotionStatusModule potionModule = enabledModule(state.modules(), "potion_status", PotionStatusModule.class);
        List<String> potionLines = visible.test(HudEditorState.POTIONS)
                ? (potionModule != null ? potionModule.lines(potions) : potions.lines(true))
                : Collections.emptyList();
        if (potionModule == null && editor && visible.test(HudEditorState.POTIONS)) {
            potionLines = potions.lines(true);
        }
        int potionColor = potionModule == null ? C_TEXT : potionModule.color();
        boolean potionRainbow = potionModule != null && "RAINBOW".equals(potionModule.colorMode());
        boolean potionPerEffect = potionModule != null && "POTION".equals(potionModule.colorMode());
        List<Integer> potionLineColors = potionPerEffect
                ? potions.lineColors(potionModule.showDuration(), potionModule.showAmbient())
                : Collections.<Integer>emptyList();
        if (potionRainbow) {
            potionColor = rainbowColor(System.currentTimeMillis(), 1);
        }
        float potionSize = hudTextSize(potionModule == null ? 10 : potionModule.fontSize(), 10,
                potionModule == null ? 1.0 : potionModule.scale());
        int potionLineH = hudLineHeight(potionSize);
        boolean potionBackground = potionModule == null || potionModule.showBackground();
        boolean potionShadow = potionModule == null || potionModule.showShadow();
        boolean potionIcons = potionModule != null && "ICON".equals(potionModule.iconMode());
        int potionOffsetX = potionModule == null ? 0 : potionModule.offsetX();
        int potionOffsetY = potionModule == null ? 0 : potionModule.offsetY();
        int potMaxW = 0;
        for (int i = 0; i < potionLines.size(); i++) {
            potMaxW = Math.max(potMaxW, Math.round(textWidthF(potionLines.get(i), potionSize, false))
                    + (potionIcons ? 19 : 8));
        }
        int[] pp = position(HudEditorState.POTIONS, w, h, Math.max(potMaxW, 40), Math.max(potionLineH, potionLines.size() * potionLineH), 4, 36, potionOffsetX, potionOffsetY);
        if (editor) widgetOutline(true, HudEditorState.POTIONS, pp[0], pp[1], Math.max(potMaxW, 40), Math.max(potionLineH, potionLines.size() * potionLineH));
        float py = pp[1];
        for (int i = 0; i < potionLines.size(); i++) {
            String line = potionLines.get(i);
            int lineColor = potionColor;
            if (potionRainbow) {
                lineColor = rainbowColor(System.currentTimeMillis(), i);
            } else if (potionPerEffect && i < potionLineColors.size()) {
                lineColor = potionLineColors.get(i).intValue();
            }
            int lw = Math.round(textWidthF(line, potionSize, false)) + (potionIcons ? 11 : 0);
            if (potionBackground) rect(pp[0], py, lw + 8, potionLineH, C_BG_DIM);
            rect(pp[0], py, 2, potionLineH, lineColor | 0xFF000000);
            float lineTextX = pp[0] + 4;
            if (potionIcons) {
                rect(lineTextX, py + Math.max(1, (potionLineH - 8) / 2), 7, 7, lineColor | 0xFF000000);
                lineTextX += 11;
            }
            text(line, lineTextX, py + 2, potionSize, false, lineColor, potionShadow);
            py += potionLineH;
        }
        // Armor status.
        ArmorStatusModule armorModule = enabledModule(state.modules(), "armor_status", ArmorStatusModule.class);
        List<String> armorLines;
        if (visible.test(HudEditorState.ARMOR)) {
            if (armorModule != null) {
                armorLines = armorModule.lines(armor);
            } else if (editor) {
                armorLines = armor.lines(true, true);
            } else {
                armorLines = Collections.emptyList();
            }
        } else {
            armorLines = Collections.emptyList();
        }
        float armorSize = hudTextSize(armorModule == null ? 10 : armorModule.fontSize(), 10,
                armorModule == null ? 1.0 : armorModule.scale());
        int armorLineH = hudLineHeight(armorSize);
        int armorColor = armorModule == null ? C_TEXT : armorModule.textColor();
        boolean armorBackground = armorModule == null || armorModule.showBackground();
        boolean armorShadow = armorModule == null || armorModule.showShadow();
        int armorOffsetX = armorModule == null ? 0 : armorModule.offsetX();
        int armorOffsetY = armorModule == null ? 0 : armorModule.offsetY();
        int armorMaxW = 0;
        for (int i = 0; i < armorLines.size(); i++) {
            armorMaxW = Math.max(armorMaxW, Math.round(textWidthF(armorLines.get(i), armorSize, false)) + 8);
        }
        int[] ap = position(HudEditorState.ARMOR, w, h, Math.max(armorMaxW, 40), Math.max(armorLineH, armorLines.size() * armorLineH), w - armorMaxW, 20, armorOffsetX, armorOffsetY);
        if (editor) widgetOutline(true, HudEditorState.ARMOR, ap[0], ap[1], Math.max(armorMaxW, 40), Math.max(armorLineH, armorLines.size() * armorLineH));
        float ay = ap[1];
        for (int i = 0; i < armorLines.size(); i++) {
            String line = armorLines.get(i);
            if (armorBackground) rect(ap[0], ay, Math.round(textWidthF(line, armorSize, false)) + 8, armorLineH, C_BG_DIM);
            List<dev.aac.core.modules.hud.ArmorStatusModel.Slot> equippedSlots = armor.equippedSlots();
            int itemColor = armorModule != null && armorModule.useDurabilityColor() && i < equippedSlots.size()
                    ? armor.colorArgb(equippedSlots.get(i)) : armorColor;
            text(line, ap[0] + 4, ay + 2, armorSize, false, itemColor, armorShadow);
            ay += armorLineH;
        }
        // Target info (top center).
        if (visible.test(HudEditorState.TARGET_INFO)) drawTargetInfo(w, editor, protection);
        // ESP boxes, tracers and name tags share one projection per target.
        drawEsp(state.modules(), w, h);
        // Radar widget (bottom right).
        if (visible.test(HudEditorState.RADAR)) {
            drawRadar(w, h, editor, widgetModule(state, HudEditorState.RADAR, RadarModule.class), friends);
        }
        // Keystrokes widget.
        if (visible.test(HudEditorState.KEYSTROKES)) drawKeystrokes(h, editor);
    }

    static Predicate<String> visibleWidgets(ModuleManager modules, boolean editor) {
        Predicate<String> enabled = moduleId -> {
            AacModule module = modules.get(moduleId);
            return module != null && module.isEnabled();
        };
        return widgetId -> HudVisibilityModel.visible(widgetId, editor, enabled);
    }

    static String protectText(NameProtectModule protection, String text) {
        if (text == null || protection == null || !protection.isEnabled()
                || protection.setting("alias").asText().trim().isEmpty()) return text;
        // GameApi exposes no local player name. Leave the module's real name intact.
        return protection.protect(text);
    }

    static String protectHeading(NameProtectModule protection, String heading) {
        if (protection == null || heading == null) return heading;
        // TargetInfo and DuelInfo put the names after the heading's first ": ".
        int separator = heading.indexOf(": ");
        if (separator < 0) return heading;
        String names = heading.substring(separator + 2);
        String display = protectText(protection, names);
        return names.equals(display) ? heading : heading.substring(0, separator + 2) + display;
    }

    private void drawExtraHudWidgets(RootState state, int w, int h, boolean editor, Predicate<String> visible,
            NameProtectModule protection, FriendsModule friends) {
        if (visible.test(HudEditorState.CLOCK)) {
            ClockModule clock = enabledModule(state.modules(), "clock", ClockModule.class);
            if (clock != null) {
                String line = clock.line(System.currentTimeMillis());
                drawWidgetLines(editor, HudEditorState.CLOCK,
                        line.isEmpty() ? Collections.emptyList() : Collections.singletonList(line),
                        140, 20, 12, clock.scale(), clock.fontSize(), 10, clock.color(),
                        clock.showBackground(), clock.showShadow(), 0, 0);
            } else {
                ClockModule preview = widgetModule(state, HudEditorState.CLOCK, ClockModule.class);
                String line = editor ? clockText(System.currentTimeMillis(), preview) : "";
                drawHudLines(editor, HudEditorState.CLOCK, line, 140, 20, 12);
            }
        }

        if (visible.test(HudEditorState.COMPASS)) {
            dev.aac.core.game.GameApi game = state.game();
            CompassModule compass = enabledModule(state.modules(), "compass", CompassModule.class);
            String line = game == null ? "" : HudFormats.direction(game.yaw());
            if (compass != null && game != null) {
                line = compass.header(game.yaw());
            } else if (editor && line.isEmpty()) {
                line = "S";
            }
            if (compass != null) {
                if (compass.isBar()) drawCompassBar(compass, line, game, w, h, editor);
                else drawWidgetLines(editor, HudEditorState.COMPASS,
                        line.isEmpty() ? Collections.emptyList() : Collections.singletonList(line),
                        4, 52, 12, compass.scale(), compass.fontSize(), 10,
                        applyOpacity(compass.color(), compass.opacity()),
                        compass.showBackground(), compass.showShadow(),
                        compass.offsetX(), compass.offsetY());
            } else {
                drawHudLines(editor, HudEditorState.COMPASS, line, 4, 52, 12);
            }
        }

        if (visible.test(HudEditorState.REACH_DISPLAY)) {
            ReachDisplayModule reach = enabledModule(state.modules(), "reach_display", ReachDisplayModule.class);
            String line;
            if (reach != null) {
                line = reach.line(System.nanoTime());
            } else if (editor) {
                ReachDisplayModule preview = widgetModule(state, HudEditorState.REACH_DISPLAY, ReachDisplayModule.class);
                line = preview == null ? "" : preview.line(System.nanoTime());
                if (line.isEmpty()) line = "Reach --";
            } else {
                line = "";
            }
            if (reach != null) {
                drawWidgetLines(editor, HudEditorState.REACH_DISPLAY,
                        line.isEmpty() ? Collections.emptyList() : Collections.singletonList(line),
                        140, 36, 12, reach.scale(), reach.fontSize(), 10, reach.color(),
                        reach.showBackground(), reach.showShadow(), reach.offsetX(), reach.offsetY());
            } else {
                drawHudLines(editor, HudEditorState.REACH_DISPLAY, line, 140, 36, 12);
            }
        }

        if (visible.test(HudEditorState.DUEL_INFO)) {
            DuelInfoModule duel = enabledModule(state.modules(), "duel_info", DuelInfoModule.class);
            List<String> lines;
            if (duel != null) {
                lines = new ArrayList<String>(duel.lines());
            } else {
                DuelInfoModule preview = widgetModule(state, HudEditorState.DUEL_INFO, DuelInfoModule.class);
                lines = preview == null ? new ArrayList<String>() : new ArrayList<String>(preview.lines());
            }
            if (!lines.isEmpty()) lines.set(0, protectHeading(protection, lines.get(0)));
            if (editor && lines.isEmpty()) lines = new ArrayList<String>(Collections.singletonList("No duel"));
            if (duel != null) {
                drawWidgetLines(editor, HudEditorState.DUEL_INFO, lines, 140, 52, 120,
                        duel.scale(), duel.fontSize(), 10,
                        applyOpacity(duel.color(), duel.opacity()),
                        duel.showBackground(), duel.showShadow(),
                        duel.offsetX(), duel.offsetY());
            } else {
                drawHudLines(editor, HudEditorState.DUEL_INFO, lines, 140, 52, 120);
            }
        }

        if (visible.test(HudEditorState.FRIENDS)) {
            FriendsModule friendModule = friends == null ? null : friends;
            if (friendModule == null || friendModule.showTab() || editor) {
                List<String> lines = new ArrayList<String>();
                if (friends != null) {
                    List<String> names = friends.friends();
                    for (int i = 0; i < names.size() && i < 8; i++) {
                        lines.add(protectText(protection, names.get(i)));
                    }
                }
                if (editor && lines.isEmpty()) lines.add("Friends: --");
                drawHudLines(editor, HudEditorState.FRIENDS, lines, 140, 96, 100);
            }
        }
    }

    private void drawScoreboard(RootState state, int w, int h, boolean editor) {
        ScoreboardModule module = enabledModule(state.modules(), "scoreboard", ScoreboardModule.class);
        if (module == null) return;
        List<String> lines = scoreboard.lines();
        if (lines.isEmpty()) {
            if (!editor) return;
            lines = Collections.singletonList("Scoreboard");
        }
        float size = hudTextSize(module.fontSize(), 9, module.scale());
        int lineHeight = hudLineHeight(size);
        double opacity = module.opacity();
        int textColor = applyOpacity(module.textColor(), opacity);
        int maxWidth = 0;
        for (String line : lines) {
            maxWidth = Math.max(maxWidth, Math.round(textWidthF(line, size, false)) + 10);
        }
        int boxHeight = lines.size() * lineHeight + 4;
        int[] place = position("scoreboard", w, h, maxWidth, boxHeight,
                w - maxWidth - 4, h / 4, module.offsetX(), module.offsetY());
        int x = Math.max(0, Math.min(w - maxWidth, place[0]));
        int y = Math.max(0, Math.min(h - boxHeight, place[1]));
        if (module.showBackground()) rect(x, y, maxWidth, boxHeight, applyOpacity(C_BG_DIM, opacity));
        rect(x, y, 2, boxHeight, applyOpacity(C_ACCENT, opacity));
        for (int i = 0; i < lines.size(); i++) {
            text(lines.get(i), x + 5, y + 3 + i * lineHeight, size, false, textColor,
                    module.showShadow());
        }
    }

    static String clockText(long epochMillis) {
        return clockText(epochMillis, null);
    }

    static String clockText(long epochMillis, ClockModule clock) {
        HudClockModel model = new HudClockModel();
        if (clock != null) {
            String mode = clock.setting("mode").asModeName();
            model.setFormat24(!"12H".equals(mode));
            model.setShowSeconds(!"INTERVAL".equals(mode));
        }
        int offsetSeconds = ZoneId.systemDefault().getRules().getOffset(Instant.ofEpochMilli(epochMillis))
                .getTotalSeconds();
        model.setTimezoneOffsetMinutes(offsetSeconds / 60);
        return model.format(epochMillis);
    }

    private static <T> T widgetModule(RootState state, String widgetId, Class<T> type) {
        AacModule value = state.modules().get(HudVisibilityModel.moduleFor(widgetId));
        return type.isInstance(value) ? type.cast(value) : null;
    }

    private void drawCompassBar(CompassModule compass, String heading, dev.aac.core.game.GameApi game,
                                int w, int h, boolean editor) {
        float scale = Math.max(0.5f, Math.min(2f, (float) compass.scale()));
        int width = Math.max(80, Math.round(140 * scale));
        int height = Math.max(24, Math.round(28 * scale));
        int[] p = position(HudEditorState.COMPASS, w, h, width, height, 4, 52,
                compass.offsetX(), compass.offsetY());
        int color = applyOpacity(compass.color(), compass.opacity());
        if (compass.showBackground()) rect(p[0], p[1], width, height, applyOpacity(C_BG_DIM, compass.opacity()));
        if (editor) widgetOutline(true, HudEditorState.COMPASS, p[0], p[1], width, height);
        text(heading, p[0] + 4, p[1] + 2, 9f * scale, false, color, compass.showShadow());
        int center = p[0] + width / 2;
        int baseY = p[1] + height - 4;
        line(p[0] + 4, baseY, p[0] + width - 4, baseY, color);
        if (compass.showTicks() && game != null) {
            float yaw = game.yaw();
            for (int degrees = -180; degrees <= 180; degrees += 15) {
                float x = center + degrees / 360f * (width - 12);
                boolean major = degrees % 45 == 0;
                line(x, baseY, x, baseY - (major ? 6 : 3), color);
                if (major && compass.showDegrees()) {
                    text(Integer.toString((Math.round(yaw + degrees) % 360 + 360) % 360),
                            x - 7, baseY - 14, 7f * scale, false, color, compass.showShadow());
                }
            }
        }
        if (compass.showMarkers() && source != null && source.hasTarget()) {
            double targetYaw = source.targetYaw();
            if (Double.isFinite(targetYaw) && game != null) {
                float relative = dev.aac.core.modules.hud.CompassModel.relativeYaw(game.yaw(), (float) targetYaw);
                float markerX = center + relative / 360f * (width - 12);
                line(markerX, p[1] + height - 2, markerX, baseY - 8, compass.markerColor(), 2f);
            }
        }
    }

    private void drawHudLines(boolean editor, String widgetId, String line,
            int defaultX, int defaultY, int minimumWidth) {
        List<String> lines = line == null || line.isEmpty() ? Collections.emptyList() : Collections.singletonList(line);
        drawHudLines(editor, widgetId, lines, defaultX, defaultY, minimumWidth);
    }

    private void drawHudLines(boolean editor, String widgetId, List<String> lines,
            int defaultX, int defaultY, int minimumWidth) {
        drawWidgetLines(editor, widgetId, lines, defaultX, defaultY, minimumWidth,
                1.0, 10, 10, C_TEXT, true, true, 0, 0);
    }

    private void drawWidgetLines(boolean editor, String widgetId, List<String> lines,
            int defaultX, int defaultY, int minimumWidth, double scale, int fontSize,
            int referenceFontSize, int color, boolean background, boolean shadow,
            int offsetX, int offsetY) {
        List<String> visibleLines = lines == null ? Collections.emptyList() : lines;
        float textSize = hudTextSize(fontSize, referenceFontSize, scale);
        int lineHeight = hudLineHeight(textSize);
        int width = minimumWidth;
        for (String line : visibleLines) {
            if (line != null) width = Math.max(width, Math.round(textWidthF(line, textSize, false)) + 8);
        }
        int height = Math.max(lineHeight, visibleLines.size() * lineHeight);
        int[] pos = position(widgetId, layoutScreenW, layoutScreenH, width, height, defaultX, defaultY, offsetX, offsetY);
        widgetOutline(editor, widgetId, pos[0], pos[1], width, height);
        float y = pos[1];
        for (String line : visibleLines) {
            if (line != null && !line.isEmpty()) {
                int lineWidth = Math.round(textWidthF(line, textSize, false));
                if (background) rect(pos[0], y, lineWidth + 8, lineHeight, C_BG_DIM);
                text(line, pos[0] + 4, y + 2, textSize, false, color, shadow);
            }
            y += lineHeight;
        }
    }

    static int radarSize(RadarModule radar) {
        double scale = radar == null ? 1.0 : radar.setting("scale").asNumber();
        return (int) Math.round(RADAR_BASE_SIZE * scale);
    }

    static RadarModel.Blip radarBlip(RadarModule radar, boolean editor, EspTarget t,
            double px, double py, double pz, float yaw) {
        if (radar != null && radar.isEnabled()) {
            return radar.blip(t.name, px, py, pz, yaw, t.x, t.y, t.z, t.player);
        }
        // Preview disabled widgets without changing the module's enabled state.
        if (!editor) return null;
        if (radar != null && !radar.setting(t.player ? "players" : "mobs").asBool()) return null;
        double range = radar == null ? RADAR_DEFAULT_RANGE : radar.range();
        float blipYaw = radar != null && radar.rotate() ? yaw : 0f;
        return RadarModel.blip(t.name, px, py, pz, blipYaw, t.x, t.y, t.z, range, t.player);
    }

    private void drawRadar(int w, int h, boolean editor, RadarModule radar, FriendsModule friends) {
        int size = radarSize(radar);
        int[] rp = position(HudEditorState.RADAR, w, h, size, size, w - size - 4, h - size - 4, 0, 0);
        widgetOutline(editor, HudEditorState.RADAR, rp[0], rp[1], size, size);
        float cx = rp[0] + size / 2f;
        float cy = rp[1] + size / 2f;
        boolean circle = radar != null && radar.circle();
        boolean background = radar == null || radar.showBackground();
        if (circle) {
            radarCircle(cx, cy, size / 2f, GL_TRIANGLE_FAN, background ? C_BG_DIM : 0x00000000);
            radarCircle(cx, cy, size / 2f - 0.5f, GL_LINE_LOOP, C_ACCENT_DIM);
        } else {
            if (background) rect(rp[0], rp[1], size, size, C_BG_DIM);
            rect(rp[0], rp[1], size, 1, C_ACCENT_DIM);
            rect(rp[0], rp[1] + size - 1, size, 1, C_ACCENT_DIM);
            rect(rp[0], rp[1], 1, size, C_ACCENT_DIM);
            rect(rp[0] + size - 1, rp[1], 1, size, C_ACCENT_DIM);
        }
        if (radar == null || radar.showCrosshair()) rect(cx - 1, cy - 1, 2, 2, C_ACCENT);
        if (source == null) return;
        try {
            List<EspTarget> targets = source.espTargets();
            if (targets == null) return;
            double px = source.eyeX();
            double py = source.eyeY();
            double pz = source.eyeZ();
            float yaw = source.cameraYaw();
            float radius = size / 2f - 4f;
            int dot = radar == null ? 3 : Math.max(1, radar.dotSize());
            for (int i = 0; i < targets.size(); i++) {
                EspTarget t = targets.get(i);
                RadarModel.Blip blip = radarBlip(radar, editor, t, px, py, pz, yaw);
                float[] pos = RadarModel.blipPosition(blip, cx, cy, radius);
                if (pos == null) continue;
                int color = friendColor(friends, t, t.player ? C_ON : C_MUTED,
                        friends == null || friends.showRadar());
                if (radar != null && radar.showTracers()) line(cx, cy, pos[0], pos[1], color);
                rect(pos[0] - dot / 2f, pos[1] - dot / 2f, dot, dot, color);
                if (radar != null && radar.showNames() && t.name != null && !t.name.isEmpty()) {
                    text(t.name, pos[0] + dot * 0.5f + 1, pos[1] - 3, color);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void radarCircle(float cx, float cy, float radius, int primitive, int argb) {
        setTextMode(false);
        try {
            setColor(argb);
            glBegin.invoke(null, primitive);
            final int segments = 48;
            boolean fill = primitive == GL_TRIANGLE_FAN;
            if (fill) glVertex2f.invoke(null, cx, cy);
            for (int i = 0; i < (fill ? segments + 1 : segments); i++) {
                double angle = i * 2.0 * Math.PI / segments;
                glVertex2f.invoke(null, cx + radius * (float) Math.cos(angle),
                        cy + radius * (float) Math.sin(angle));
            }
            glEnd.invoke(null);
        } catch (Throwable ignored) {
        }
    }

    static boolean espVisible(float[] view, double dx, double dy, double dz) {
        return espVisible(view, dx, dy, dz, ESP_RANGE);
    }

    private static boolean espVisible(float[] view, double dx, double dy, double dz, double range) {
        if (!RenderCullingModel.inRange(dx, dy, dz, range)) return false;
        // Eye-relative offsets need only the Z row of the view rotation, without its translation.
        double viewZ = view[2] * dx + view[6] * dy + view[10] * dz;
        return RenderCullingModel.inFront(viewZ, ESP_NEAR);
    }

    enum EspGeometry { NONE, BOX, BOX_AND_TRACER }

    static EspGeometry espGeometry(EspTracersModule tracers, PlayerEspModule players, EspTarget t) {
        if (tracers != null && tracers.shouldDraw(t.distance, t.player, t.lineOfSight, t.invisible, t.self)) {
            return EspGeometry.BOX_AND_TRACER;
        }
        return playerVisible(players, t) ? EspGeometry.BOX : EspGeometry.NONE;
    }

    private static boolean playerVisible(PlayerEspModule players, EspTarget t) {
        return players != null && players.shouldDraw(t.player, t.distance, t.lineOfSight, t.invisible, t.self)
                && (players.drawBox() || players.drawOutline());
    }

    static int friendColor(FriendsModule friends, EspTarget t, int fallback) {
        if (friends == null || !friends.isEnabled() || !friends.highlight() || t == null || !t.player) {
            return fallback;
        }
        return friends.isFriend(t.name) ? friends.color() : fallback;
    }

    static int friendColor(FriendsModule friends, EspTarget t, int fallback, boolean showEsp) {
        if (!showEsp) return fallback;
        return friendColor(friends, t, fallback);
    }

    static String nametagLabel(NameProtectModule protection, EspTarget t) {
        String name = protectText(protection, t.name);
        return name + (t.health > 0 ? " " + HudFormats.formatHealth(t.health) + "hp" : "");
    }

    static int nametagColor(NametagsModule tags, EspTarget t) {
        return nametagColor(tags, t, null);
    }

    static int nametagColor(NametagsModule tags, EspTarget t, FriendsModule friends) {
        if (tags == null || !tags.isEnabled() || t == null || t.self || t.name == null || t.name.isEmpty() || !(t.distance > 0)) {
            return 0;
        }
        if (!tags.visibleAt(t.distance)) {
            return 0;
        }
        int color = friendColor(friends, t, tags.color(), friends == null || friends.showEsp());
        int range = Math.max(1, (int) Math.round(tags.range()));
        int fade = NAMETAG_SCALE.alpha(t.distance, range / 2, range);
        int alpha = ((color >>> 24) * fade + 127) / 255;
        // The 1.8.9 font renderer treats alpha values below 4 as opaque.
        return alpha < 4 ? 0 : (alpha << 24) | (color & 0x00FFFFFF);
    }

    static List<String> nametagLabels(NameProtectModule protection, NametagsModule tags, EspTarget t) {
        if (tags != null && tags.isEnabled() && t != null) {
            String name = protectText(protection, t.name == null ? "" : t.name);
            List<String> lines = tags.lines(name, t.health, t.maxHealth, t.distance,
                    t.armorPoints, t.heldItem == null ? null : protectText(protection, t.heldItem));
            if (!lines.isEmpty()) return lines;
        }
        return Collections.singletonList(nametagLabel(protection, t));
    }

    private static <T extends AacModule> T enabledModule(ModuleManager modules, String id, Class<T> type) {
        AacModule module = modules.get(id);
        return type.isInstance(module) && module.isEnabled() ? type.cast(module) : null;
    }

    static final class BlockMarker {
        final float x, y;
        final double distance;
        final int color;
        final boolean outline, fill, tracer;
        final boolean showDistance;
        final float lineWidth;

        BlockMarker(RenderMath.Projected point, double distance, int color,
                    boolean outline, boolean fill, boolean tracer) {
            this(point, distance, color, outline, fill, tracer, true, 1f);
        }

        BlockMarker(RenderMath.Projected point, double distance, int color,
                    boolean outline, boolean fill, boolean tracer, boolean showDistance, float lineWidth) {
            this.x = point.screenX;
            this.y = point.screenY;
            this.distance = distance;
            this.color = color;
            this.outline = outline;
            this.fill = fill;
            this.tracer = tracer;
            this.showDistance = showDistance;
            this.lineWidth = lineWidth <= 0 ? 1f : lineWidth;
        }
    }

    static List<BlockMarker> blockMarkers(HudSource source, ModuleManager modules, int w, int h) {
        if (source == null || modules == null || w <= 0 || h <= 0) return Collections.emptyList();
        BlockEspModule blocks = enabledModule(modules, "block_esp", BlockEspModule.class);
        SearchModule search = enabledModule(modules, "search", SearchModule.class);
        SpawnerFinderModule spawners = enabledModule(modules, "spawner_finder", SpawnerFinderModule.class);
        if (blocks == null && search == null && spawners == null) return Collections.emptyList();

        List<VanillaBridge.BlockRecord> records;
        double eyeX, eyeY, eyeZ;
        float[] view, proj;
        try {
            records = source.blockRecords();
            if (records == null || records.isEmpty()) return Collections.emptyList();
            eyeX = source.eyeX();
            eyeY = source.eyeY();
            eyeZ = source.eyeZ();
            view = CameraMath.viewMatrix(eyeX, eyeY, eyeZ, source.cameraYaw(), source.cameraPitch());
            proj = CameraMath.perspective(source.fovDegrees(), (float) w / h, ESP_NEAR, 1000f);
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }

        int limit = blocks == null ? MAX_BLOCK_MARKERS : RenderCullingModel.cap(blocks.maxBlocks(), MAX_BLOCK_MARKERS);
        limit = Math.max(1, Math.min(MAX_BLOCK_MARKERS, limit));
        if (search != null) limit = Math.max(1, Math.min(limit, Math.max(1, search.limit())));
        if (spawners != null) limit = Math.max(1, Math.min(limit, Math.max(1, spawners.limit())));
        double range = blocks == null ? 0 : blocks.setting("distance").asNumber();
        if (spawners != null) range = Math.max(range, spawners.setting("distance").asNumber());
        // SearchModule.shouldShow uses exact IDs. Parse substring and exclusion terms once per frame.
        SearchQueryModel.Query query = null;
        double chance = 100;
        if (search != null) {
            query = SearchQueryModel.parse(search.setting("list").asText());
            range = search.setting("distance").asNumber();
            chance = search.setting("chance").asNumber();
        }
        EspModel.Viewport viewport = new EspModel.Viewport(w, h);
        List<BlockMarker> markers = new ArrayList<>();
        // Prefer recent records. Rejected and off-screen points do not consume the draw budget.
        for (int i = records.size() - 1; i >= 0 && markers.size() < limit; i--) {
            VanillaBridge.BlockRecord block = records.get(i);
            if (block == null || block.state == null) continue;
            double x = block.x + 0.5, y = block.y + 0.5, z = block.z + 0.5;
            double dx = x - eyeX, dy = y - eyeY, dz = z - eyeZ;
            if (!espVisible(view, dx, dy, dz, range)) continue;
            if (query != null && !SearchQueryModel.matches(query, block.state)) continue;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            boolean highlight = spawners != null && spawners.shouldDraw(block.state, distance);
            if (!highlight && (blocks != null ? !blocks.shouldDraw(block.state, distance) : search == null)) continue;
            if (chance < 100 && ThreadLocalRandom.current().nextDouble(100) >= chance) continue;

            RenderMath.Projected point = RenderMath.project(new RenderMath.Vec3(x, y, z), view, proj, 0, 0, w, h);
            if (!point.visible || !viewport.contains(point.screenX, point.screenY)) continue;
            if (highlight) {
                markers.add(new BlockMarker(point, distance, spawners.colorFor(distance),
                        spawners.drawBox(), false, spawners.drawTracer(),
                        spawners.showDistance(), spawners.lineWidth()));
            } else {
                boolean box = search == null || search.drawBox();
                boolean tracer = (search != null && search.drawTracer())
                        || (blocks != null && blocks.tracers());
                int color = search != null && blocks == null ? search.colorFor(distance)
                        : (blocks == null ? SEARCH_COLOR : blocks.colorFor(distance));
                boolean showDistance = search == null || search.showDistance();
                float width = search != null ? search.lineWidth()
                        : (blocks == null ? 1f : blocks.lineWidth());
                markers.add(new BlockMarker(point, distance, color,
                        box && (blocks == null || blocks.drawOutline()), box && blocks != null && blocks.drawFill(),
                        tracer, showDistance, width));
            }
        }
        return markers;
    }

    private void drawBlocks(ModuleManager modules, int w, int h) {
        for (BlockMarker marker : blockMarkers(source, modules, w, h)) {
            float x = marker.x, y = marker.y;
            int color = marker.color;
            if (marker.tracer) line(w * 0.5f, h, x, y, color, marker.lineWidth);
            if (marker.fill) rect(x - 2, y - 2, 4, 4, color);
            if (marker.outline) {
                line(x - 3, y - 3, x + 3, y - 3, color, marker.lineWidth);
                line(x + 3, y - 3, x + 3, y + 3, color, marker.lineWidth);
                line(x + 3, y + 3, x - 3, y + 3, color, marker.lineWidth);
                line(x - 3, y + 3, x - 3, y - 3, color, marker.lineWidth);
            }
            if (marker.showDistance && (color >>> 24) >= 4) {
                text(HudFormats.formatDistance(marker.distance), x + 5, y - 4, color);
            }
        }
    }

    /** Use one camera snapshot per HUD pass. Subtract in double precision before projection. */
    private static final class EspCamera {
        final double x, y, z;
        final float[] view, proj;
        final int w, h;

        EspCamera(HudSource source, int w, int h) {
            this.w = w;
            this.h = h;
            x = source.eyeX();
            y = source.eyeY();
            z = source.eyeZ();
            view = CameraMath.viewMatrix(0, 0, 0, source.cameraYaw(), source.cameraPitch());
            proj = CameraMath.perspective(source.fovDegrees(), (float) w / h, ESP_NEAR, 1000f);
        }

        static EspCamera read(HudSource source, int w, int h) {
            try {
                return new EspCamera(source, w, h);
            } catch (Throwable ignored) {
                return null;
            }
        }

        boolean inFront(double dx, double dy, double dz) {
            return RenderCullingModel.inFront(view[2] * dx + view[6] * dy + view[10] * dz, ESP_NEAR);
        }

        EspModel.ScreenRect box(EspTarget t, double bottom, double width, double height) {
            EspModel.ScreenRect r = EspModel.projectBox(t.x - x, bottom - y, t.z - z,
                    width, height, view, proj, w, h);
            if (!r.valid) return null;
            float left = Math.max(0, r.x), top = Math.max(0, r.y);
            float right = Math.min(w, r.right()), end = Math.min(h, r.bottom());
            if (!(right > left && end > top)) return null;
            if (left == r.x && top == r.y && right == r.right() && end == r.bottom()) return r;
            return new EspModel.ScreenRect(left, top, right - left, end - top, true);
        }
    }

    /** Projects bed blocks from recent render records for the Bed Plates overlay. */
    static List<EspMarker> bedMarkers(HudSource source, ModuleManager modules, int w, int h) {
        if (source == null || modules == null || w <= 0 || h <= 0) return Collections.emptyList();
        BedPlatesModule bed = enabledModule(modules, "bed_plates", BedPlatesModule.class);
        if (bed == null) return Collections.emptyList();
        EspCamera camera = EspCamera.read(source, w, h);
        return camera == null ? Collections.emptyList() : bedMarkers(source, bed, camera);
    }

    private static List<EspMarker> bedMarkers(HudSource source, BedPlatesModule bed, EspCamera camera) {
        List<VanillaBridge.BlockRecord> records;
        try {
            records = source.blockRecords();
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
        if (records == null || records.isEmpty()) return Collections.emptyList();
        // Oldest first. A later non-bed record at the same position invalidates a stale bed.
        java.util.Map<Long, VanillaBridge.BlockRecord> beds = new java.util.LinkedHashMap<>();
        for (VanillaBridge.BlockRecord record : records) {
            if (record == null || record.state == null) continue;
            String state = record.state;
            int bracket = state.indexOf('[');
            int end = bracket < 0 ? state.length() : bracket;
            boolean isBed = (end == 3 || (end > 3 && state.charAt(end - 4) == ':'))
                    && state.regionMatches(true, end - 3, "bed", 0, 3);
            if (!isBed && beds.isEmpty()) continue;
            long key = blockKey(record.x, record.y, record.z);
            if (isBed) beds.put(key, record);
            else beds.remove(key);
        }
        if (beds.isEmpty()) return Collections.emptyList();
        boolean text = bed.showText();
        int limit = Math.max(1, bed.maxCount());
        float markerScale = Math.max(0.25f, bed.scale());
        EspModel.Viewport viewport = new EspModel.Viewport(camera.w, camera.h);
        List<EspMarker> markers = new ArrayList<>();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (VanillaBridge.BlockRecord record : beds.values()) {
            if (markers.size() >= limit) break;
            // Canonicalize both halves to the foot and anchor the label halfway to the head.
            String state = record.state.toLowerCase(java.util.Locale.ROOT);
            int sx = state.contains("facing=east") ? 1 : state.contains("facing=west") ? -1 : 0;
            int sz = state.contains("facing=south") ? 1 : state.contains("facing=north") ? -1 : 0;
            boolean head = state.contains("part=head");
            if (!head && !state.contains("part=foot")) sx = sz = 0;
            int x = record.x - (head ? sx : 0), z = record.z - (head ? sz : 0);
            if (!seen.add(blockKey(x, record.y, z))) continue;
            double dx = x + 0.5 + sx * 0.5 - camera.x, dy = record.y + 1.0 - camera.y;
            double dz = z + 0.5 + sz * 0.5 - camera.z;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (!camera.inFront(dx, dy, dz) || !bed.shouldShow(distance)) continue;
            RenderMath.Projected point = RenderMath.project(new RenderMath.Vec3(dx, dy, dz),
                    camera.view, camera.proj, 0, 0, camera.w, camera.h);
            if (!point.visible || !viewport.contains(point.screenX, point.screenY)) continue;
            float radius = (text ? 0f : 2f) * markerScale;
            markers.add(new EspMarker(new EspModel.ScreenRect(point.screenX - radius, point.screenY - radius,
                    2 * radius, 2 * radius, true), bed.color(),
                    text ? "Bed" + (bed.showDistance() ? " " + HudFormats.formatDistance(distance) : "") : "",
                    bed.outline() || !text, false, false, markerScale,
                    bed.background() ? Math.round(255 * bed.backgroundOpacity()) << 24 : 0));
        }
        return markers;
    }

    private static long blockKey(int x, int y, int z) {
        return ((long) x & 0x3ffffffL) << 38 | ((long) z & 0x3ffffffL) << 12 | (y & 0xfff);
    }

    /** One projected item/storage marker for the 2D ESP overlay. */
    static final class EspMarker {
        final float x, y, width, height;
        final int color;
        final String label;
        final float labelScale;
        final int background;
        final boolean outline, fill, tracer;

        EspMarker(EspModel.ScreenRect rect, int color, String label,
                  boolean outline, boolean fill, boolean tracer) {
            this(rect, color, label, outline, fill, tracer, 1f, 0);
        }

        EspMarker(EspModel.ScreenRect rect, int color, String label, boolean outline, boolean fill,
                  boolean tracer, float labelScale, int background) {
            this.labelScale = labelScale;
            this.background = background;
            this.x = rect.x;
            this.y = rect.y;
            this.width = rect.width;
            this.height = rect.height;
            this.color = color;
            this.label = label == null ? "" : label;
            this.outline = outline;
            this.fill = fill;
            this.tracer = tracer;
        }

        float centerX() { return x + width / 2.0f; }
        float centerY() { return y + height / 2.0f; }
    }

    /** Projects dropped items and storage tile entities; shared by the overlay and tests. */
    static List<EspMarker> itemStorageMarkers(HudSource source, ModuleManager modules, int w, int h) {
        if (source == null || modules == null || w <= 0 || h <= 0) return Collections.emptyList();
        ItemEspModule itemEsp = enabledModule(modules, "item_esp", ItemEspModule.class);
        StorageEspModule storageEsp = enabledModule(modules, "storage_esp", StorageEspModule.class);
        if (itemEsp == null && storageEsp == null) return Collections.emptyList();
        EspCamera camera = EspCamera.read(source, w, h);
        return camera == null ? Collections.emptyList() : itemStorageMarkers(source, itemEsp, storageEsp, camera);
    }

    private static List<EspMarker> itemStorageMarkers(HudSource source, ItemEspModule itemEsp,
                                                       StorageEspModule storageEsp, EspCamera camera) {
        List<EspMarker> markers = new ArrayList<>();
        if (itemEsp != null) {
            List<EspTarget> items;
            try {
                items = source.itemTargets(!itemEsp.throughWalls());
            } catch (Throwable ignored) {
                items = null;
            }
            if (items != null) {
                int shown = 0;
                int limit = Math.max(1, itemEsp.limit());
                for (EspTarget t : items) {
                    if (shown >= limit) break;
                    if (t == null || !t.finite() || !camera.inFront(t.x - camera.x, t.y - camera.y, t.z - camera.z)) continue;
                    double distance = t.distanceFrom(camera.x, camera.y, camera.z);
                    if ((!itemEsp.throughWalls() && !t.lineOfSight)
                            || !itemEsp.shouldShow(t.identifier(), distance)) continue;
                    EspModel.ScreenRect r = camera.box(t, t.y, t.boxWidth(false), t.boxHeight(false));
                    if (r == null) continue;
                    String label = RenderFacts.itemLabel(t, itemEsp.showName(), itemEsp.showCount());
                    markers.add(new EspMarker(r, itemEsp.colorFor(t.identifier(), distance), label,
                            true, false, itemEsp.tracers()));
                    shown++;
                }
            }
        }
        if (storageEsp != null) {
            List<EspTarget> storages;
            try {
                storages = source.storageTargets();
            } catch (Throwable ignored) {
                storages = null;
            }
            if (storages != null) {
                java.util.Set<Long> seen = new java.util.HashSet<>();
                int limit = markers.size() + Math.max(1, storageEsp.maxBlocks());
                for (EspTarget t : storages) {
                    if (markers.size() >= limit) break;
                    if (t == null || !t.finite() || !camera.inFront(t.x - camera.x, t.y - camera.y, t.z - camera.z)) continue;
                    String id = t.identifier();
                    double distance = t.distanceFrom(camera.x, camera.y, camera.z);
                    if (!WorldMarkers.showStorage(storageEsp, t, distance)) continue;
                    EspModel.ScreenRect r = camera.box(t, t.boxBottom(true), t.boxWidth(true), t.boxHeight(true));
                    if (r == null || !seen.add(blockKey((int) Math.floor(t.x), (int) Math.floor(t.y),
                            (int) Math.floor(t.z)))) continue;
                    String label = storageEsp.labels() ? t.identifier() : "";
                    if (storageEsp.labels() && t.name != null && !t.name.trim().isEmpty()) label = t.name;
                    markers.add(new EspMarker(r, storageEsp.colorFor(id, distance), label,
                            storageEsp.drawOutline(), storageEsp.drawFill(), storageEsp.tracers()));
                }
            }
        }
        return markers;
    }

    /** Projects in-flight projectiles accepted by ProjectilesModule; shared with tests. */
    static List<EspMarker> projectileMarkers(HudSource source, ModuleManager modules, int w, int h) {
        if (source == null || modules == null || w <= 0 || h <= 0) return Collections.emptyList();
        ProjectilesModule projectiles = enabledModule(modules, "projectiles", ProjectilesModule.class);
        if (projectiles == null) return Collections.emptyList();
        EspCamera camera = EspCamera.read(source, w, h);
        return camera == null ? Collections.emptyList()
                : projectileMarkers(source, projectiles, camera);
    }

    private static List<EspMarker> projectileMarkers(HudSource source, ProjectilesModule projectiles,
                                                      EspCamera camera) {
        List<EspMarker> markers = new ArrayList<>();
        List<EspTarget> targets;
        try {
            targets = source.projectileTargets(!projectiles.throughWalls());
        } catch (Throwable ignored) {
            targets = null;
        }
        if (targets == null) return markers;
        int limit = Math.max(1, projectiles.limit());
        for (EspTarget t : targets) {
            if (markers.size() >= limit) break;
            if (t == null || !t.finite()) continue;
            double dx = t.x - camera.x, dy = t.y - camera.y, dz = t.z - camera.z;
            if (!camera.inFront(dx, dy, dz)) continue;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if ((!projectiles.throughWalls() && !t.lineOfSight) || !projectiles.shouldDraw(t.name, distance)) continue;
            EspModel.ScreenRect r = camera.box(t, t.y, t.boxWidth(false), t.boxHeight(false));
            if (r == null) continue;
            markers.add(new EspMarker(r, projectiles.colorFor(t.name, distance),
                    t.name == null ? "" : t.name, projectiles.drawBox(), false, projectiles.drawLine()));
        }
        return markers;
    }

    void drawEsp(ModuleManager modules, int w, int h) {
        if (source == null || modules == null || w <= 0 || h <= 0) return;
        EspTracersModule tracers = enabledModule(modules, "tracers", EspTracersModule.class);
        PlayerEspModule players = enabledModule(modules, "player_esp", PlayerEspModule.class);
        NametagsModule tags = enabledModule(modules, "nametags", NametagsModule.class);
        ItemEspModule itemEsp = enabledModule(modules, "item_esp", ItemEspModule.class);
        StorageEspModule storageEsp = enabledModule(modules, "storage_esp", StorageEspModule.class);
        BedPlatesModule beds = enabledModule(modules, "bed_plates", BedPlatesModule.class);
        ProjectilesModule projectiles = enabledModule(modules, "projectiles", ProjectilesModule.class);
        if (tracers == null && players == null && tags == null && itemEsp == null && storageEsp == null
                && beds == null && projectiles == null) return;
        NameProtectModule protection = enabledModule(modules, "name_protect", NameProtectModule.class);
        FriendsModule friends = enabledModule(modules, "friends", FriendsModule.class);
        List<EspTarget> targets = null;
        if (tracers != null || players != null || tags != null) {
            try {
                targets = source.espTargets(new RenderRequest(tracers, players, tags));
            } catch (Throwable ignored) {
                targets = null;
            }
        }
        if ((targets == null || targets.isEmpty()) && itemEsp == null && storageEsp == null && beds == null
                && projectiles == null) return;
        EspCamera camera = EspCamera.read(source, w, h);
        if (camera == null) return;
        double visibleRange = ESP_RANGE;
        if (players != null) visibleRange = Math.max(visibleRange, players.distance());
        if (tracers != null) visibleRange = Math.max(visibleRange, tracers.distance());
        if (tags != null) visibleRange = Math.max(visibleRange, tags.range());
        int traceCount = 0;
        int traceLimit = tracers == null ? 0 : Math.max(0, tracers.maxTargets());
        if (targets != null) {
            for (int i = 0; i < targets.size(); i++) {
                EspTarget t = targets.get(i);
                if (t == null || !t.finite() || !espVisible(camera.view,
                        t.x - camera.x, t.y - camera.y, t.z - camera.z, visibleRange)) continue;
                EspGeometry geometry = espGeometry(traceCount < traceLimit ? tracers : null, players, t);
                int tagColor = nametagColor(tags, t, friends);
                if (geometry == EspGeometry.NONE && tagColor == 0) continue;
                EspModel.ScreenRect r = camera.box(t, t.y, t.width, t.height);
                if (r == null) continue;
                if (geometry != EspGeometry.NONE) {
                    boolean trace = geometry == EspGeometry.BOX_AND_TRACER;
                    boolean playerBox = playerVisible(players, t);
                    double healthRatio = t.healthRatio();
                    int traceColor = trace ? tracers.colorForFade(t.distance, healthRatio) : 0;
                    int color = playerBox ? players.colorFor(t.distance, healthRatio) : traceColor;
                    float width = playerBox ? 1f : tracers.width();
                    float scale = playerBox ? players.scale() : 1f;
                    float x0 = r.centerX() - r.width * scale * 0.5f;
                    float y0 = r.centerY() - r.height * scale * 0.5f;
                    float x1 = x0 + r.width * scale;
                    float y1 = y0 + r.height * scale;
                    if (playerBox && players.drawOutline()) {
                        if (players.drawBox()) frame(x0, y0, x1, y1, color & 0xFF000000, 3f);
                        else width = 2f;
                    }
                    frame(x0, y0, x1, y1, color, width);
                    if (trace) {
                        float sy = tracers.originAtCrosshair() ? h * 0.5f : h;
                        float ey = tracers.originAtFeet() ? y1 : (y0 + y1) * 0.5f;
                        line(w * 0.5f, sy, r.centerX(), ey, traceColor, tracers.width());
                        traceCount++;
                    } else if (playerBox && players.tracers()) {
                        line(w * 0.5f, h, r.centerX(), y1, color, 1f);
                    }
                    if (playerBox && players.showHealth() && t.health > 0) {
                        float barH = y1 - y0;
                        float filled = barH * (float) healthRatio;
                        rect(x0 - 4, y1 - filled, 2, filled, color);
                    }
                }
                if (tagColor != 0) {
                    List<String> labels = nametagLabels(protection, tags, t);
                    float scale = tags == null ? 1f : Math.max(0.25f, Math.min(4f, tags.scale()));
                    float textSize = 9f * scale;
                    int lineHeight = Math.max(8, Math.round(textSize + 1f));
                    int totalHeight = labels.size() * lineHeight;
                    float top = r.y - totalHeight - 1f;
                    int widest = 0;
                    for (String line : labels) {
                        widest = Math.max(widest, Math.round(textWidthF(line, textSize, false)));
                    }
                    float left = r.centerX() - widest * 0.5f;
                    if (tags.background()) {
                        rect(left - 2, top, widest + 4, totalHeight + 2, tags.backgroundColor());
                    }
                    if (tags.border()) {
                        frame(left - 2, top, left + widest + 2, top + totalHeight + 2, tagColor, tags.borderWidth());
                    }
                    for (int line = 0; line < labels.size(); line++) {
                        text(labels.get(line), left, top + line * lineHeight, textSize, false, tagColor);
                    }
                }
            }
        }
        if (itemEsp != null || storageEsp != null) {
            drawMarkers(itemStorageMarkers(source, itemEsp, storageEsp, camera), w, h);
        }
        if (beds != null) drawMarkers(bedMarkers(source, beds, camera), w, h);
        if (projectiles != null) drawMarkers(projectileMarkers(source, projectiles, camera), w, h);
    }

    private void frame(float left, float top, float right, float bottom, int color, float width) {
        line(left, top, right, top, color, width);
        line(right, top, right, bottom, color, width);
        line(right, bottom, left, bottom, color, width);
        line(left, bottom, left, top, color, width);
    }

    private void drawMarkers(List<EspMarker> markers, int w, int h) {
        for (EspMarker m : markers) {
            int color = m.color;
            if (m.fill) rect(m.x, m.y, m.width, m.height, (color & 0x00FFFFFF) | (((color >>> 24) / 4) << 24));
            if (m.outline && m.width > 0) {
                float right = m.x + m.width, bottom = m.y + m.height;
                line(m.x, m.y, right, m.y, color);
                line(right, m.y, right, bottom, color);
                line(right, bottom, m.x, bottom, color);
                line(m.x, bottom, m.x, m.y, color);
            }
            if (m.tracer) line(w * 0.5f, h, m.centerX(), m.centerY(), color);
            if (!m.label.isEmpty() && (color >>> 24) >= 4) {
                float size = 9f * m.labelScale;
                float width = textWidthF(m.label, size, false);
                float x = Math.max(0, Math.min(w - width, m.centerX() - width * 0.5f));
                float y = Math.max(0, m.y - size - 1);
                if (m.background != 0) rect(x - 2, y - 1, width + 4, size + 2, m.background);
                if (m.outline && m.width == 0) frame(x - 2, y - 1, x + width + 2, y + size + 1, color, 1f);
                text(m.label, x, y, size, false, color);
            }
        }
    }

    private void line(float x1, float y1, float x2, float y2, int argb) {
        line(x1, y1, x2, y2, argb, 1f);
    }

    private void line(float x1, float y1, float x2, float y2, int argb, float width) {
        setTextMode(false);
        try {
            float a = ((argb >>> 24) & 0xFF) / 255f;
            float r = ((argb >>> 16) & 0xFF) / 255f;
            float g = ((argb >>> 8) & 0xFF) / 255f;
            float b = (argb & 0xFF) / 255f;
            glColor4f.invoke(null, Float.valueOf(r), Float.valueOf(g), Float.valueOf(b), Float.valueOf(a));
            if (glLineWidth != null && width > 0f) {
                glLineWidth.invoke(null, Float.valueOf(width));
            }
            glBegin.invoke(null, Integer.valueOf(GL_LINES));
            glVertex2f.invoke(null, Float.valueOf(x1), Float.valueOf(y1));
            glVertex2f.invoke(null, Float.valueOf(x2), Float.valueOf(y2));
            glEnd.invoke(null);
            if (glLineWidth != null && width > 0f) {
                glLineWidth.invoke(null, Float.valueOf(1f));
            }
        } catch (Throwable ignored) {
        }
    }

    private void drawTargetInfo(int w, boolean editor, NameProtectModule protection) {
        if (source == null) return;
        if (!source.hasTarget() && !editor) return;
        dev.aac.core.modules.hud.TargetInfoModel.Snapshot snap = targetInfo.snapshot(System.nanoTime());
        TargetIndicatorModule indicator = widgetModule(RootState.get(), HudEditorState.TARGET_INFO,
                TargetIndicatorModule.class);
        List<String> lines = targetInfo.lines(snap);
        if (indicator != null && source.hasTarget()) {
            dev.aac.core.modules.hud.TargetIndicatorModel.Indicator value = indicator.model().build(
                    source.targetName(), source.targetHealth(), source.targetDistance(),
                    dev.aac.core.modules.hud.CompassModel.relativeYaw(source.cameraYaw(),
                            (float) source.targetYaw()));
            lines = value.line.isEmpty() ? Collections.emptyList()
                    : new ArrayList<>(Collections.singletonList(value.line));
        }
        if (lines.isEmpty()) return;
        if (snap.name != null) lines.set(0, protectHeading(protection, lines.get(0)));
        float scale = indicator == null ? 1f : (float) indicator.model().scale();
        float textSize = 9f * scale;
        int lineHeight = Math.max(8, Math.round(10f * scale));
        int headerColor = C_ACCENT;
        boolean background = true;
        boolean shadow = true;
        int offsetX = 0, offsetY = 0;
        if (indicator != null) {
            double ratio = source.hasTarget() ? Math.max(0.0, Math.min(1.0, source.targetHealth() / 20.0)) : 1.0;
            headerColor = indicator.resolvedColor(ratio);
            background = indicator.showBackground();
            shadow = indicator.showShadow();
            offsetX = indicator.offsetX();
            offsetY = indicator.offsetY();
        }
        int maxW = 0;
        for (int i = 0; i < lines.size(); i++) {
            maxW = Math.max(maxW, Math.round(textWidthF(lines.get(i), textSize, false)));
        }
        int boxW = maxW + 14;
        int boxH = lines.size() * lineHeight + 8;
        int[] tp = position(HudEditorState.TARGET_INFO, w, layoutScreenH, boxW, boxH, (w - boxW) / 2, 4, offsetX, offsetY);
        int x = tp[0];
        int y0 = tp[1];
        widgetOutline(editor, HudEditorState.TARGET_INFO, x, y0, boxW, boxH);
        if (background) rect(x, y0, boxW, boxH, C_BG);
        rect(x, y0, boxW, 2, headerColor);
        for (int i = 0; i < lines.size(); i++) {
            text(lines.get(i), x + 7, y0 + 6 + i * lineHeight, textSize, false,
                    i == 0 ? headerColor : C_TEXT, shadow);
        }
    }

    /** Feeds HUD models from the game bridge once per rendered frame. */
    private void updateHudModels() {
        if (source == null) return;
        try {
            source.fillArmor(armor);
            source.fillPotions(potions);
            try {
                TargetIndicatorModule indicator = enabledModule(RootState.get().modules(),
                        "target_indicator", TargetIndicatorModule.class);
                if (indicator != null) {
                    dev.aac.core.modules.hud.TargetIndicatorModel indicatorModel = indicator.model();
                    targetInfo.setShowHealth(indicatorModel.showHealth());
                    targetInfo.setShowDistance(indicatorModel.showDistance());
                    targetInfo.setScale(indicatorModel.scale());
                }
            } catch (Throwable ignored) {
            }
            try {
                ScoreboardModule sb = enabledModule(RootState.get().modules(), "scoreboard",
                        ScoreboardModule.class);
                if (sb == null) {
                    scoreboard.clear();
                } else {
                    scoreboard.setLines(sb.parse(source.scoreboardLines()).lines());
                }
            } catch (Throwable ignored) {
                scoreboard.clear();
            }
            String name = source.hasTarget() ? source.targetName() : null;
            if (name == null) {
                targetInfo.end();
                lastTargetName = null;
            } else {
                if (!name.equals(lastTargetName)) {
                    targetInfo.begin(name);
                    lastTargetName = name;
                }
                targetInfo.setTargetHealth(source.targetHealth());
            }
            long now = System.nanoTime();
            hudTicks++;
            dev.aac.core.game.GameApi g = RootState.get().game();
            if (g != null) {
                int hurt = g.playerHurtTime();
                if (hurt > lastHurt) targetInfo.onTakenDamage(now);
                lastHurt = hurt;
            }
            if (lastPotionTick == 0L) lastPotionTick = now;
            long ticks = (now - lastPotionTick) / 50_000_000L;
            if (ticks > 0) {
                if (ticks > 20) ticks = 20;
                potions.tick((int) ticks);
                lastPotionTick += ticks * 50_000_000L;
            }
        } catch (Throwable ignored) {
        }
    }

    private long lastPotionTick;

    private void drawKeystrokes(int h, boolean editor) {
        long now = System.nanoTime();
        KeystrokesModule module = enabledModule(RootState.get().modules(), "keystrokes",
                KeystrokesModule.class);
        int offsetX = module == null ? 0 : module.offsetX();
        int offsetY = module == null ? 0 : module.offsetY();
        int[] kp = position(HudEditorState.KEYSTROKES, layoutScreenW, h, 56, 74,
                4, h - 80, offsetX, offsetY);
        int bx = kp[0];
        int by = kp[1];
        if (module == null) {
            if (editor) widgetOutline(true, HudEditorState.KEYSTROKES, bx, by, 56, 74);
            int k = 16, gap = 2;
            keyBox("W", bx + k + gap, by, k, k, keys.isDown(KeystrokesModel.Key.W), C_ACCENT, true, true, true);
            keyBox("A", bx, by + k + gap, k, k, keys.isDown(KeystrokesModel.Key.A), C_ACCENT, true, true, true);
            keyBox("S", bx + k + gap, by + k + gap, k, k, keys.isDown(KeystrokesModel.Key.S), C_ACCENT, true, true, true);
            keyBox("D", bx + (k + gap) * 2, by + k + gap, k, k, keys.isDown(KeystrokesModel.Key.D), C_ACCENT, true, true, true);
            keyBox("SPACE", bx, by + (k + gap) * 2, k * 3 + gap * 2, 12, keys.isDown(KeystrokesModel.Key.SPACE), C_ACCENT, true, true, true);
            int mouseY = by + (k + gap) * 2 + 14;
            keyBox("LMB " + (int) Math.round(keys.cps(KeystrokesModel.Key.LMB, now)),
                    bx, mouseY, k * 2, 12, keys.isDown(KeystrokesModel.Key.LMB), C_ACCENT, true, true, true);
            keyBox("RMB " + (int) Math.round(keys.cps(KeystrokesModel.Key.RMB, now)),
                    bx + k * 3 + gap * 2 + 4, mouseY, k * 2, 12, keys.isDown(KeystrokesModel.Key.RMB),
                    C_ACCENT, true, true, true);
            return;
        }
        if (!module.isEnabled()) {
            if (editor) {
                KeystrokesModule preview = widgetModule(RootState.get(), HudEditorState.KEYSTROKES,
                        KeystrokesModule.class);
                List<KeystrokesLayout.KeyBox> previewBoxes = preview == null
                        ? KeystrokesLayout.boxes(bx, by, 16, 2)
                        : preview.boxes(bx, by, 16, 2);
                if (editor) widgetOutline(true, HudEditorState.KEYSTROKES, bx, by, 56, 74);
                for (KeystrokesLayout.KeyBox box : previewBoxes) {
                    keyBox(box.label, box.x, box.y, box.width, box.height, false,
                            C_ACCENT, true, true, true);
                }
            }
            return;
        }
        double scale = module.scale();
        int key = Math.max(4, Math.round(module.keySize() * (float) scale));
        int gap = Math.max(1, Math.round(2f * (float) scale));
        List<KeystrokesLayout.KeyBox> boxes = module.boxes(bx, by, key, gap);
        int maxX = bx, maxY = by;
        for (KeystrokesLayout.KeyBox box : boxes) {
            maxX = Math.max(maxX, box.x + box.width);
            maxY = Math.max(maxY, box.y + box.height);
        }
        if (editor) widgetOutline(true, HudEditorState.KEYSTROKES, bx, by,
                Math.max(24, maxX - bx), Math.max(24, maxY - by));
        int accent = module.color();
        for (KeystrokesLayout.KeyBox box : boxes) {
            String label = box.label;
            boolean down;
            if ("W".equals(label)) {
                down = keys.isDown(KeystrokesModel.Key.W);
            } else if ("A".equals(label)) {
                down = keys.isDown(KeystrokesModel.Key.A);
            } else if ("S".equals(label)) {
                down = keys.isDown(KeystrokesModel.Key.S);
            } else if ("D".equals(label)) {
                down = keys.isDown(KeystrokesModel.Key.D);
            } else if ("SPACE".equals(label)) {
                down = keys.isDown(KeystrokesModel.Key.SPACE);
            } else if ("LMB".equals(label)) {
                down = keys.isDown(KeystrokesModel.Key.LMB);
                if (module.showCps()) label = "LMB " + (int) Math.round(keys.cps(KeystrokesModel.Key.LMB, now));
            } else if ("RMB".equals(label)) {
                down = keys.isDown(KeystrokesModel.Key.RMB);
                if (module.showCps()) label = "RMB " + (int) Math.round(keys.cps(KeystrokesModel.Key.RMB, now));
            } else {
                continue;
            }
            keyBox(label, box.x, box.y, box.width, box.height, down, accent,
                    module.showBackground(), module.outline(), module.showShadow());
        }
    }

    private void keyBox(String label, int x, int y, int bw, int bh, boolean down,
            int accent, boolean background, boolean outline, boolean shadow) {
        if (background || down) rect(x, y, bw, bh, down ? accent : C_BG_DIM);
        if (outline) {
            line(x, y, x + bw, y, C_ACCENT_DIM);
            line(x + bw, y, x + bw, y + bh, C_ACCENT_DIM);
            line(x + bw, y + bh, x, y + bh, C_ACCENT_DIM);
            line(x, y + bh, x, y, C_ACCENT_DIM);
        }
        int lw = textWidth(label);
        text(label, x + Math.max(1, (bw - lw) / 2), y + Math.max(1, (bh - 7) / 2),
                9f, false, down ? 0xFF121620 : C_TEXT, shadow);
    }

    private void setTextMode(boolean text) {
        if (text == textMode) return;
        textMode = text;
        try {
            if (text) glEnable.invoke(null, Integer.valueOf(GL_TEXTURE_2D));
            else glDisable.invoke(null, Integer.valueOf(GL_TEXTURE_2D));
        } catch (Throwable ignored) {
        }
    }

    private void setColor(int argb) throws ReflectiveOperationException {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        glColor4f.invoke(null, r, g, b, a);
    }

    @Override
    public void addHit(int kind, Object payload, float x, float y, float w, float h) {
        int i = hits.size();
        if (i == clickHits.size()) clickHits.add(new Hit(kind, null, 0, 0, 0, 0));
        Hit hit = clickHits.get(i);
        hit.set(kind, payload, tx + x * ts, ty + y * ts, w * ts, h * ts);
        hits.add(hit);
    }

    @Override
    public void roundRect(float x, float y, float w, float h, float radius, int argb) {
        if (w <= 0 || h <= 0) return;
        x = tx + x * ts;
        y = ty + y * ts;
        w *= ts;
        h *= ts;
        radius *= ts;
        float r = Math.max(0f, Math.min(radius, Math.min(w, h) / 2f));
        setTextMode(false);
        try {
            setColor(argb);
            glBegin.invoke(null, Integer.valueOf(GL_TRIANGLE_FAN));
            glVertex2f.invoke(null, Float.valueOf(x + w / 2f), Float.valueOf(y + h / 2f));
            if (r <= 0.01f) {
                glVertex2f.invoke(null, Float.valueOf(x), Float.valueOf(y));
                glVertex2f.invoke(null, Float.valueOf(x + w), Float.valueOf(y));
                glVertex2f.invoke(null, Float.valueOf(x + w), Float.valueOf(y + h));
                glVertex2f.invoke(null, Float.valueOf(x), Float.valueOf(y + h));
                glVertex2f.invoke(null, Float.valueOf(x), Float.valueOf(y));
            } else {
                int steps = 6;
                float firstX = 0f, firstY = 0f;
                for (int c = 0; c < 4; c++) {
                    float cx = c < 2 ? x + w - r : x + r;
                    float cy = c == 0 || c == 3 ? y + r : y + h - r;
                    float start = (c - 1) * 90f;
                    for (int sc = 0; sc <= steps; sc++) {
                        double a = Math.toRadians(start + 90.0 * sc / steps);
                        float px = (float) (cx + Math.cos(a) * r);
                        float py = (float) (cy + Math.sin(a) * r);
                        if (c == 0 && sc == 0) {
                            firstX = px;
                            firstY = py;
                        }
                        glVertex2f.invoke(null, Float.valueOf(px), Float.valueOf(py));
                    }
                }
                glVertex2f.invoke(null, Float.valueOf(firstX), Float.valueOf(firstY));
            }
            glEnd.invoke(null);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void gradientRectH(float x, float y, float w, float h, int left, int right) {
        if (w <= 0 || h <= 0) return;
        x = tx + x * ts;
        y = ty + y * ts;
        w *= ts;
        h *= ts;
        setTextMode(false);
        try {
            glBegin.invoke(null, Integer.valueOf(GL_QUADS));
            setColor(left);
            glVertex2f.invoke(null, Float.valueOf(x), Float.valueOf(y));
            glVertex2f.invoke(null, Float.valueOf(x), Float.valueOf(y + h));
            setColor(right);
            glVertex2f.invoke(null, Float.valueOf(x + w), Float.valueOf(y + h));
            glVertex2f.invoke(null, Float.valueOf(x + w), Float.valueOf(y));
            glEnd.invoke(null);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void rect(float x, float y, float w, float h, int argb) {
        if (w <= 0 || h <= 0) return;
        if (ts != 1f || tx != 0f || ty != 0f) {
            x = tx + x * ts;
            y = ty + y * ts;
            w *= ts;
            h *= ts;
        }
        setTextMode(false);
        try {
            setColor(argb);
            glBegin.invoke(null, Integer.valueOf(GL_QUADS));
            glVertex2f.invoke(null, Float.valueOf(x), Float.valueOf(y));
            glVertex2f.invoke(null, Float.valueOf(x + w), Float.valueOf(y));
            glVertex2f.invoke(null, Float.valueOf(x + w), Float.valueOf(y + h));
            glVertex2f.invoke(null, Float.valueOf(x), Float.valueOf(y + h));
            glEnd.invoke(null);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void setTransform(float tx, float ty, float ts) {
        this.tx = tx;
        this.ty = ty;
        this.ts = ts;
    }

    @Override
    public void textSmooth(String s, float x, float y, float size, boolean bold, int color) {
        float adjusted = guiFontSize(size);
        text(s, x, y + (size - adjusted) * .5f, adjusted, bold, color, false);
    }

    private float guiFontSize(float size) {
        return Math.max(7f, Math.round(size * ts)) / ts;
    }

    @Override public boolean pressed() { return prevLeft || System.currentTimeMillis() < pressedUntil; }
    @Override public boolean dragging(Setting setting) { return setting == dragSetting; }

    @Override
    public float measureText(String s, float size, boolean bold) {
        float measured = textWidthF(s, guiFontSize(size), bold);
        return smoothFont != null && smoothFont.available() ? measured : measured / ts;
    }

    @Override
    public boolean hasPointer() {
        return gui.isOpen() && guiDrawW > 0 && guiDrawH > 0 && !gui.isHudEditor();
    }

    @Override
    public float pointerX() {
        return guiCanvasX();
    }

    @Override
    public float pointerY() {
        return guiCanvasY();
    }

    private void ensureSmooth() {
        if (smoothTried) return;
        smoothTried = true;
        try {
            if (loader != null) smoothFont = new SmoothFont(loader);
        } catch (Throwable ignored) {
        }
    }

    private float textWidthF(String s, float size, boolean bold) {
        if (s == null || s.isEmpty()) return 0f;
        ensureSmooth();
        if (smoothFont != null && smoothFont.available()) {
            float w = smoothFont.width(s, size * ts, bold);
            if (w > 0f) return w / ts;
            return 0f;
        }
        return textWidthLegacy(s);
    }

    private void text(String s, float x, float y, int color) {
        text(s, x, y, 9f, false, color);
    }

    private void text(String s, float x, float y, float size, boolean bold, int color) {
        text(s, x, y, size, bold, color, true);
    }

    private void text(String s, float x, float y, float size, boolean bold, int color, boolean shadow) {
        if (s == null || s.isEmpty()) return;
        float dx = tx + x * ts;
        float dy = ty + y * ts;
        ensureSmooth();
        if (smoothFont != null && smoothFont.available()) {
            if (shadow) {
                int shadowColor = (color & 0x00FFFFFF) | (((color >>> 24) * 3 / 8) << 24);
                smoothFont.draw(s, dx + 1f, dy + (size * ts) * 0.06f + 1f, size * ts, bold, shadowColor);
            }
            smoothFont.draw(s, dx, dy + (size * ts) * 0.06f, size * ts, bold, color);
            textMode = true;
            return;
        }
        if (cbMode) {
            if (cbFont == null || cbDrawString == null) return;
            setTextMode(true);
            try {
                cbDrawString.invoke(cbFont, s, Float.valueOf(dx), Float.valueOf(dy), Integer.valueOf(color));
            } catch (Throwable ignored) {
            }
            return;
        }
        if (font == null) return;
        setTextMode(true);
        try {
            if (shadow && mDrawShadow != null) {
                mDrawShadow.invoke(font, s, Float.valueOf(dx), Float.valueOf(dy), Integer.valueOf(color));
            } else if (mDrawString != null) {
                mDrawString.invoke(font, s, Integer.valueOf((int) dx), Integer.valueOf((int) dy), Integer.valueOf(color));
            } else if (mDrawShadow != null) {
                mDrawShadow.invoke(font, s, Float.valueOf(dx), Float.valueOf(dy), Integer.valueOf(color));
            }
        } catch (Throwable ignored) {
        }
    }

    private int textWidth(String s) {
        return Math.round(textWidthF(s, 9f, false));
    }

    private float textWidthLegacy(String s) {
        if (s == null || s.isEmpty()) return 0f;
        if (cbMode) {
            if (cbFont == null || cbStringWidth == null) return s.length() * 6;
            try {
                return ((Integer) cbStringWidth.invoke(cbFont, s)).intValue();
            } catch (Throwable t) {
                return s.length() * 6;
            }
        }
        if (mWidth == null) return 0f;
        try {
            return ((Integer) mWidth.invoke(font, s)).intValue();
        } catch (Throwable t) {
            return s.length() * 6;
        }
    }

    // ---- reflection helpers ------------------------------------------------

    private boolean keyDown(int code) {
        try {
            return ((Boolean) kIsKeyDown.invoke(null, Integer.valueOf(code))).booleanValue();
        } catch (Throwable t) {
            return false;
        }
    }

    private Object currentScreen() {
        try {
            return fScreen == null ? null : fScreen.get(activeMc != null ? activeMc : mc);
        } catch (Throwable t) {
            return null;
        }
    }

    /** The title screen is the one non-null screen that does not block the overlay. */
    private boolean isMainMenu(Object screen) {
        return screen != null && ("GuiMainMenu".equals(screen.getClass().getSimpleName())
                || screen.getClass().getName().equals(cbMainMenu));
    }

    private Field find(String mcpOwner, String mcpField, Class<?> onClass) {
        String runtime = names.fieldName(mcpOwner, mcpField);
        return runtime == null ? null : findField(onClass, runtime);
    }

    private static Field findField(Class<?> start, String name) {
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

    private static Method findMethod(Class<?> start, String name, Class<?>[] params) {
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

    private static Object getField(Object on, String name) {
        Field f = findField(on == null ? null : on.getClass(), name);
        if (f == null) return null;
        try {
            return f.get(on);
        } catch (Throwable t) {
            return null;
        }
    }
}
