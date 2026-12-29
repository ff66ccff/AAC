package dev.aac.game;

import dev.aac.core.AacLog;
import dev.aac.core.RootState;
import dev.aac.core.i18n.I18n;
import dev.aac.core.modules.hud.HudFormats;
import dev.aac.core.modules.hud.KeystrokesModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.ui.ClickGuiState;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * In-game HUD and ClickGUI renderer for 1.8.9. It is called from the GuiIngame overlay hook
 * (see {@code Hooks.guiRender}) and draws through LWJGL's GL11 + the game's FontRenderer via
 * reflection, so neither the agent nor the core needs a compile-time Minecraft dependency.
 * Input (RSHIFT to open/close, mouse buttons, cursor) is polled directly from LWJGL; while the
 * GUI is open the game loses input focus and the cursor is released.
 */
final class OverlayRenderer {
    private static final int GL_TEXTURE_2D = 0x0DE1;
    private static final int GL_BLEND = 0x0BE2;
    private static final int GL_SRC_ALPHA = 0x0302;
    private static final int GL_ONE_MINUS_SRC_ALPHA = 0x0303;
    private static final int GL_QUADS = 7;

    private static final int KEY_RSHIFT = 54;
    private static final int KEY_ESCAPE = 1;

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

    private static final int HIT_CATEGORY = 0;
    private static final int HIT_MODULE = 1;
    private static final int HIT_BOOL = 2;
    private static final int HIT_MODE = 3;
    private static final int HIT_SLIDER = 4;

    /** One clickable rectangle recorded while drawing. */
    private static final class Hit {
        final int kind;
        final Object payload;
        final float x, y, w, h;

        Hit(int kind, Object payload, float x, float y, float w, float h) {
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
    private final List<Hit> hits = new ArrayList<Hit>();

    private boolean bound;
    private boolean failed;
    private Object font;
    private Field fScreen, fInGameHasFocus, fFont;
    private Field fScaledW, fScaledH;
    private Constructor<?> ctScaled;
    private Method mDrawShadow, mDrawString, mWidth;
    private Object mouseHelper;
    private Method mGrabCursor, mUngrabCursor;

    private Method glPush, glPop, glEnable, glDisable, glBlendFunc, glColor4f, glBegin, glEnd, glVertex2f;
    private Method kIsKeyDown, mIsButtonDown, mGetMouseX, mGetMouseY, mSetGrabbed;
    private Method dGetWidth, dGetHeight;

    private Object activeMc;
    private boolean inWorldNow;
    private boolean hudLogged;
    private boolean guiLogged;
    private boolean textMode;
    private boolean prevLeft, prevRight;
    private boolean rshiftDown, escDown;
    private boolean guiWasOpen;
    private int mouseX, mouseY;
    private Setting dragSetting;
    private float dragX, dragW;
    private final KeystrokesModel keys = new KeystrokesModel();
    private boolean prevLmb, prevRmb;
    private dev.aac.core.state.BindManager binds;

    OverlayRenderer(Object minecraft, Class<?> mcClass, ClassLoader loader, NameResolver names) {
        this.mc = minecraft;
        this.mcClass = mcClass;
        this.loader = loader;
        this.names = names;
    }

    /** Entry point from the GuiIngame overlay hook. Must never throw into the game. */
    void render(Object receiver) {
        if (failed) return;
        try {
            if (!bound) bind(receiver);
            if (!bound) return;
            pollInput();
            boolean inWorld = false;
            try {
                dev.aac.core.game.GameApi api = RootState.get().game();
                inWorld = api != null && api.inGame() && api.inWorld();
            } catch (RuntimeException ignored) {
            }
            inWorldNow = inWorld;
            if (gui.isOpen() || (inWorld && currentScreen() == null)) drawFrame();
        } catch (Throwable t) {
            failed = true;
            AacLog.error("overlay renderer disabled after error", t);
        }
    }

    private void bind(Object receiver) {
        bound = true;
        // The receiver is either the GuiIngame instance (renderGameOverlay hook) or a GuiScreen
        // (drawScreen hook); both hold the Minecraft client in a field typed as Minecraft.
        Object mcObj = findMcField(receiver);
        if (mcObj == null) mcObj = mc;
        activeMc = mcObj;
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
            Class<?> gl = Class.forName("org.lwjgl.opengl.GL11", false, loader);
            glPush = gl.getMethod("glPushMatrix");
            glPop = gl.getMethod("glPopMatrix");
            glEnable = gl.getMethod("glEnable", int.class);
            glDisable = gl.getMethod("glDisable", int.class);
            glBlendFunc = gl.getMethod("glBlendFunc", int.class, int.class);
            glColor4f = gl.getMethod("glColor4f", float.class, float.class, float.class, float.class);
            glBegin = gl.getMethod("glBegin", int.class);
            glEnd = gl.getMethod("glEnd");
            glVertex2f = gl.getMethod("glVertex2f", float.class, float.class);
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

    // ---- input -------------------------------------------------------------

    private void pollInput() {
        boolean screenOpen = currentScreen() != null;
        boolean guiOpenBefore = gui.isOpen();
        boolean rshift = keyDown(KEY_RSHIFT);
        boolean esc = keyDown(KEY_ESCAPE);
        if (!screenOpen && rshift && !rshiftDown) {
            setOpen(!gui.isOpen());
        }
        if (gui.isOpen() && esc && !escDown) {
            setOpen(false);
        }
        rshiftDown = rshift;
        escDown = esc;
        if (screenOpen && gui.isOpen()) {
            setOpen(false);
        }
        if (gui.isOpen() || guiOpenBefore) {
            updateMouse();
        }
        updateKeystrokes();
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
        if (lmb && !prevLmb) keys.click(KeystrokesModel.Key.LMB, now);
        else if (!lmb) keys.release(KeystrokesModel.Key.LMB);
        if (rmb && !prevRmb) keys.click(KeystrokesModel.Key.RMB, now);
        else if (!rmb) keys.release(KeystrokesModel.Key.RMB);
        prevLmb = lmb;
        prevRmb = rmb;
        pollModuleBinds();
    }

    /** Toggles modules whose keybind is pressed; ignored while the ClickGUI is open. */
    private void pollModuleBinds() {
        if (gui.isOpen()) return;
        try {
            if (binds == null) binds = new dev.aac.core.state.BindManager(RootState.get().modules());
            java.util.Map<Integer, java.util.List<String>> map = binds.bindings();
            if (map.isEmpty()) return;
            for (Integer code : map.keySet()) {
                int k = code.intValue();
                if (k == KEY_RSHIFT || k == KEY_ESCAPE) continue;
                if (keyDown(k)) binds.onKeyDown(k);
                else binds.onKeyUp(k);
            }
        } catch (Throwable ignored) {
        }
    }

    private void setOpen(boolean open) {
        if (gui.isOpen() == open) return;
        gui.setOpen(open);
        if (open) {
            hits.clear();
            dragSetting = null;
            prevLeft = false;
            prevRight = false;
        }
        try {
            Object m = activeMc != null ? activeMc : mc;
            if (fInGameHasFocus != null) fInGameHasFocus.setBoolean(m, !open);
            if (open) {
                if (mUngrabCursor != null) mUngrabCursor.invoke(mouseHelper);
                else mSetGrabbed.invoke(null, Boolean.FALSE);
            } else {
                if (mGrabCursor != null) mGrabCursor.invoke(mouseHelper);
                else mSetGrabbed.invoke(null, Boolean.TRUE);
                RootState.get().saveActiveProfile();
            }
        } catch (Throwable ignored) {
        }
        guiWasOpen = open;
    }

    private void updateMouse() {
        try {
            int dw = ((Integer) dGetWidth.invoke(null)).intValue();
            int dh = ((Integer) dGetHeight.invoke(null)).intValue();
            if (dw <= 0 || dh <= 0) return;
            Object res = ctScaled.newInstance(activeMc != null ? activeMc : mc);
            int sw = fScaledW.getInt(res);
            int sh = fScaledH.getInt(res);
            int mx = ((Integer) mGetMouseX.invoke(null)).intValue();
            int my = ((Integer) mGetMouseY.invoke(null)).intValue();
            mouseX = (int) (mx * sw / (float) dw);
            mouseY = (int) (sh - my * sh / (float) dh - 1);
            mouseW = sw;
            mouseH = sh;
            boolean left = ((Boolean) mIsButtonDown.invoke(null, Integer.valueOf(0))).booleanValue();
            boolean right = ((Boolean) mIsButtonDown.invoke(null, Integer.valueOf(1))).booleanValue();
            if (gui.isOpen()) handleMouse(left, right);
            prevLeft = left;
            prevRight = right;
        } catch (Throwable ignored) {
        }
    }

    private int mouseW, mouseH;

    private void handleMouse(boolean left, boolean right) {
        if (left && !prevLeft) {
            Hit hit = hitAt(mouseX, mouseY);
            if (hit != null) {
                if (hit.kind == HIT_CATEGORY) {
                    gui.selectCategory((Category) hit.payload);
                    hits.clear();
                } else if (hit.kind == HIT_MODULE) {
                    ((AacModule) hit.payload).toggle();
                } else if (hit.kind == HIT_BOOL) {
                    Setting s = (Setting) hit.payload;
                    s.setBool(!s.asBool());
                } else if (hit.kind == HIT_MODE) {
                    Setting s = (Setting) hit.payload;
                    String[] modes = s.modes();
                    if (modes.length > 0) s.setMode((s.asMode() + 1) % modes.length);
                } else if (hit.kind == HIT_SLIDER) {
                    dragSetting = (Setting) hit.payload;
                    dragX = hit.x;
                    dragW = hit.w;
                    applySlider(dragSetting, mouseX);
                }
            }
        }
        if (left && dragSetting != null) applySlider(dragSetting, mouseX);
        if (!left) dragSetting = null;
        if (right && !prevRight) {
            Hit hit = hitAt(mouseX, mouseY);
            if (hit != null && (hit.kind == HIT_BOOL || hit.kind == HIT_MODE || hit.kind == HIT_SLIDER)) {
                ((Setting) hit.payload).reset();
            }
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
        }
        return null;
    }

    // ---- drawing -----------------------------------------------------------

    private void drawFrame() throws Exception {
        Object res = ctScaled.newInstance(activeMc != null ? activeMc : mc);
        int w = fScaledW.getInt(res);
        int h = fScaledH.getInt(res);
        glPush.invoke(null);
        glEnable.invoke(null, Integer.valueOf(GL_BLEND));
        glBlendFunc.invoke(null, Integer.valueOf(GL_SRC_ALPHA), Integer.valueOf(GL_ONE_MINUS_SRC_ALPHA));
        textMode = true;
        try {
            if (inWorldNow && currentScreen() == null) drawHud(w, h);
            if (gui.isOpen()) {
                // Hover selection is resolved before drawing so the settings column matches the cursor.
                Hit hovered = hitAt(mouseX, mouseY);
                if (hovered != null && hovered.kind == HIT_MODULE) {
                    gui.selectModule(((AacModule) hovered.payload).id());
                }
                drawClickGui(w, h);
            }
        } finally {
            setTextMode(true);
            glDisable.invoke(null, Integer.valueOf(GL_BLEND));
            glPop.invoke(null);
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

    private void drawHud(int w, int h) {
        if (!hudLogged) {
            hudLogged = true;
            AacLog.info("hud drawn first time on " + w + "x" + h);
        }
        RootState state = RootState.get();
        // Watermark.
        String title = "AAC";
        int tw = textWidth(title);
        rect(4, 4, tw + 16, 14, C_BG_DIM);
        rect(4, 4, 2, 14, C_ACCENT);
        text(title, 10, 7, C_ACCENT);
        // Coordinates + facing direction under the watermark.
        try {
            dev.aac.core.game.GameApi g = state.game();
            if (g != null && g.inWorld()) {
                String coords = HudFormats.formatCoords(g.playerX(), g.playerY(), g.playerZ())
                        + " " + HudFormats.direction(g.yaw());
                int cw = textWidth(coords);
                rect(4, 20, cw + 8, 12, C_BG_DIM);
                text(coords, 8, 22, C_TEXT);
            }
        } catch (Throwable ignored) {
        }
        // Enabled module array list (top right).
        List<AacModule> enabled = state.modules().enabled();
        float y = 4;
        for (int i = 0; i < enabled.size(); i++) {
            AacModule m = enabled.get(i);
            String name = I18n.get().tr(m.nameKey());
            int nw = textWidth(name);
            rect(w - nw - 12, y, nw + 8, 12, C_BG_DIM);
            rect(w - 4, y, 2, 12, C_ACCENT);
            text(name, w - nw - 7, y + 2, C_TEXT);
            y += 13;
        }
        // Keystrokes widget (bottom left).
        drawKeystrokes(h);
    }

    private void drawKeystrokes(int h) {
        long now = System.nanoTime();
        int bx = 4;
        int by = h - 80;
        int k = 16, gap = 2;
        keyBox("W", bx + k + gap, by, k, k, keys.isDown(KeystrokesModel.Key.W));
        keyBox("A", bx, by + k + gap, k, k, keys.isDown(KeystrokesModel.Key.A));
        keyBox("S", bx + k + gap, by + k + gap, k, k, keys.isDown(KeystrokesModel.Key.S));
        keyBox("D", bx + (k + gap) * 2, by + k + gap, k, k, keys.isDown(KeystrokesModel.Key.D));
        keyBox("SPACE", bx, by + (k + gap) * 2, k * 3 + gap * 2, 12, keys.isDown(KeystrokesModel.Key.SPACE));
        int lmbX = bx;
        int rmbX = bx + k * 3 + gap * 2 + 4;
        int mouseY = by + (k + gap) * 2 + 14;
        keyBox("LMB " + (int) Math.round(keys.cps(KeystrokesModel.Key.LMB, now)), lmbX, mouseY, k * 2, 12,
                keys.isDown(KeystrokesModel.Key.LMB));
        keyBox("RMB " + (int) Math.round(keys.cps(KeystrokesModel.Key.RMB, now)), rmbX, mouseY, k * 2, 12,
                keys.isDown(KeystrokesModel.Key.RMB));
    }

    private void keyBox(String label, int x, int y, int bw, int bh, boolean down) {
        rect(x, y, bw, bh, down ? C_ACCENT : C_BG_DIM);
        int lw = textWidth(label);
        text(label, x + Math.max(1, (bw - lw) / 2), y + Math.max(1, (bh - 7) / 2), down ? 0xFF121620 : C_TEXT);
    }

    private void drawClickGui(int w, int h) {
        if (!guiLogged) {
            guiLogged = true;
            AacLog.info("clickgui drawn first time on " + w + "x" + h + " at mouse " + mouseX + "," + mouseY);
        }
        hits.clear();
        RootState state = RootState.get();
        int pw = Math.min(500, w - 8);
        int ph = Math.min(330, h - 8);
        int x0 = (w - pw) / 2;
        int y0 = (h - ph) / 2;
        rect(0, 0, w, h, 0x40000000);
        rect(x0, y0, pw, ph, C_BG);
        rect(x0, y0, pw, 2, C_ACCENT);

        // Header.
        text("AAC", x0 + 12, y0 + 10, C_ACCENT);
        text("ClickGUI", x0 + 12 + textWidth("AAC") + 6, y0 + 10, C_MUTED);

        // Category column.
        int leftW = 92;
        List<Category> cats = Category.ordered();
        int cy = y0 + 30;
        for (int i = 0; i < cats.size(); i++) {
            Category c = cats.get(i);
            boolean sel = c == gui.selectedCategory();
            if (sel) {
                rect(x0 + 6, cy, leftW, 18, C_ROW);
                rect(x0 + 6, cy, 2, 18, C_ACCENT);
            }
            text(I18n.get().tr(c.labelKey()), x0 + 14, cy + 5, sel ? C_TEXT : C_MUTED);
            hits.add(new Hit(HIT_CATEGORY, c, x0 + 6, cy, leftW, 18));
            cy += 20;
        }

        // Module column.
        int modX = x0 + 6 + leftW + 8;
        int modW = 150;
        int rowY = y0 + 30;
        List<AacModule> mods = gui.visibleModules(state.modules().all());
        if (mods.isEmpty()) {
            text(I18n.get().tr("hud.no_modules"), modX + 4, rowY + 4, C_MUTED);
        }
        for (int i = 0; i < mods.size() && rowY + 18 < y0 + ph - 10; i++) {
            AacModule m = mods.get(i);
            boolean on = m.isEnabled();
            boolean selected = m.id().equals(gui.selectedModuleId());
            rect(modX, rowY, modW, 16, on ? 0xFF232B45 : (selected ? C_ROW : 0x661A1F2E));
            rect(modX, rowY, 2, 16, on ? C_ON : C_OFF);
            text(I18n.get().tr(m.nameKey()), modX + 8, rowY + 4, on ? C_TEXT : C_MUTED);
            hits.add(new Hit(HIT_MODULE, m, modX, rowY, modW, 16));
            rowY += 18;
        }

        // Settings column.
        int setX = modX + modW + 10;
        int setW = x0 + pw - setX - 10;
        AacModule selectedModule = selectedModule(mods);
        if (selectedModule != null) {
            text(I18n.get().tr(selectedModule.nameKey()), setX, y0 + 30, C_TEXT);
            text(I18n.get().tr(selectedModule.descKey()), setX, y0 + 42, C_MUTED);
            int sy = y0 + 60;
            List<Setting> settings = gui.visibleSettings(selectedModule, 10);
            for (int i = 0; i < settings.size() && sy + 22 < y0 + ph - 16; i++) {
                Setting s = settings.get(i);
                String label = I18n.get().has(s.labelKey()) ? I18n.get().tr(s.labelKey()) : s.id();
                switch (s.kind()) {
                    case BOOL: {
                        text(label, setX, sy + 2, C_TEXT);
                        int bx = setX + setW - 12;
                        rect(bx, sy + 2, 12, 12, s.asBool() ? C_ACCENT : C_OFF);
                        hits.add(new Hit(HIT_BOOL, s, setX, sy, setW, 16));
                        break;
                    }
                    case MODE: {
                        text(label, setX, sy + 2, C_TEXT);
                        String mode = s.asModeName();
                        text(mode, setX + setW - textWidth(mode), sy + 2, C_ACCENT);
                        hits.add(new Hit(HIT_MODE, s, setX, sy, setW, 16));
                        sy += 4;
                        break;
                    }
                    case NUMBER: {
                        String val = formatNumber(s.asNumber());
                        text(label, setX, sy + 2, C_TEXT);
                        text(val, setX + setW - textWidth(val), sy + 2, C_ACCENT);
                        float frac = s.max() > s.min() ? (float) ((s.asNumber() - s.min()) / (s.max() - s.min())) : 0f;
                        if (frac < 0f) frac = 0f;
                        if (frac > 1f) frac = 1f;
                        rect(setX, sy + 14, setW, 3, C_SEP);
                        rect(setX, sy + 14, setW * frac, 3, C_ACCENT);
                        hits.add(new Hit(HIT_SLIDER, s, setX, sy + 10, setW, 12));
                        sy += 10;
                        break;
                    }
                    default: {
                        text(label, setX, sy + 2, C_TEXT);
                        break;
                    }
                }
                sy += 18;
            }
        } else {
            text(I18n.get().tr("hud.select_module"), setX, y0 + 34, C_MUTED);
        }
        // Footer.
        rect(x0 + 6, y0 + ph - 20, pw - 12, 1, C_SEP);
        text(I18n.get().tr("hud.gui_hint"), x0 + 12, y0 + ph - 14, C_MUTED);
    }

    private AacModule selectedModule(List<AacModule> mods) {
        String id = gui.selectedModuleId();
        if (id == null) return null;
        for (int i = 0; i < mods.size(); i++) {
            if (mods.get(i).id().equals(id)) return mods.get(i);
        }
        // Selection may survive a category switch; resolve from the full registry.
        return RootState.get().modules().get(id);
    }

    private static String formatNumber(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.001) return String.valueOf((long) Math.rint(v));
        return String.format(java.util.Locale.ROOT, "%.2f", v);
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

    private void rect(float x, float y, float w, float h, int argb) {
        if (w <= 0 || h <= 0) return;
        setTextMode(false);
        try {
            float a = ((argb >>> 24) & 0xFF) / 255f;
            float r = ((argb >>> 16) & 0xFF) / 255f;
            float g = ((argb >>> 8) & 0xFF) / 255f;
            float b = (argb & 0xFF) / 255f;
            glColor4f.invoke(null, Float.valueOf(r), Float.valueOf(g), Float.valueOf(b), Float.valueOf(a));
            glBegin.invoke(null, Integer.valueOf(GL_QUADS));
            glVertex2f.invoke(null, Float.valueOf(x), Float.valueOf(y));
            glVertex2f.invoke(null, Float.valueOf(x + w), Float.valueOf(y));
            glVertex2f.invoke(null, Float.valueOf(x + w), Float.valueOf(y + h));
            glVertex2f.invoke(null, Float.valueOf(x), Float.valueOf(y + h));
            glEnd.invoke(null);
        } catch (Throwable ignored) {
        }
    }

    private void text(String s, float x, float y, int color) {
        if (s == null || s.isEmpty() || font == null) return;
        setTextMode(true);
        try {
            if (mDrawShadow != null) {
                mDrawShadow.invoke(font, s, Float.valueOf(x), Float.valueOf(y), Integer.valueOf(color));
            } else if (mDrawString != null) {
                mDrawString.invoke(font, s, Integer.valueOf((int) x), Integer.valueOf((int) y), Integer.valueOf(color));
            }
        } catch (Throwable ignored) {
        }
    }

    private int textWidth(String s) {
        if (s == null || s.isEmpty() || mWidth == null) return 0;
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
