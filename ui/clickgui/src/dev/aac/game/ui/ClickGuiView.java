package dev.aac.game.ui;

import dev.aac.core.RootState;
import dev.aac.core.i18n.I18n;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.KeyNames;
import dev.aac.core.state.Setting;
import dev.aac.core.state.SettingAvailability;
import dev.aac.core.ui.ClickGuiState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * Floating-panel ClickGUI modeled after Raven XD: every category is an independent panel that
 * can be dragged by its header and collapsed with the header chevron, settings expand inline
 * under the selected module, and the top toolbar (brand, search, profile, language, HUD, menu
 * key and reset) can be dragged anywhere on the canvas.
 */
public final class ClickGuiView {
    // Hit kinds consumed by the input layer; keep in sync with OverlayRenderer.
    public static final int HIT_CATEGORY = 0;
    public static final int HIT_MODULE = 1;
    public static final int HIT_BOOL = 2;
    public static final int HIT_MODE = 3;
    public static final int HIT_SLIDER = 4;
    public static final int HIT_LANG = 5;
    public static final int HIT_PROFILE = 6;
    public static final int HIT_SEARCH = 7;
    public static final int HIT_KEYBIND = 8;
    public static final int HIT_HUD = 9;
    public static final int HIT_HUDEDIT = 10;
    public static final int HIT_MENUKEY = 11;
    public static final int HIT_EXPAND = 12;
    public static final int HIT_SETTING_KEY = 13;
    public static final int HIT_PROFILE_NEW = 14;
    public static final int HIT_COLOR = 15;
    public static final int HIT_TEXT = 16;
    /** Panel body background: blocks hits below it and routes the wheel to its own scroll. */
    public static final int HIT_PANEL = 17;
    /** Draggable header surface; payload is {@code "toolbar"} or a category id. */
    public static final int HIT_DRAG = 18;
    /** Resets all floating panel and toolbar positions. */
    public static final int HIT_RESET = 19;
    /** Profile dropdown surface: owns its wheel and dismisses outside clicks. */
    public static final int HIT_PROFILE_MENU = 20;

    public interface Host {
        void setTransform(float tx, float ty, float scale);
        void rect(float x, float y, float w, float h, int argb);
        void roundRect(float x, float y, float w, float h, float radius, int argb);
        void gradientRectH(float x, float y, float w, float h, int left, int right);
        void textSmooth(String s, float x, float y, float size, boolean bold, int color);
        float measureText(String s, float size, boolean bold);
        void addHit(int kind, Object payload, float x, float y, float w, float h);
        /** Canvas-space pointer position for hover feedback; hosts may omit it. */
        default boolean hasPointer() { return false; }
        default float pointerX() { return -1f; }
        default float pointerY() { return -1f; }
    }

    private static final float CANVAS_W = 820f;
    private static final float CANVAS_H = 470f;
    private static final float PANEL_W = 124f;
    private static final float PANEL_HEADER_H = 22f;
    private static final float ROW_H = 17f;
    private static final float TOOLBAR_W = 344f;
    private static final float TOOLBAR_H = 26f;
    private static final float SCROLL_STEP = 16f;

    private static final int PANEL = 0xF2111828;
    private static final int PANEL_B = 0xFF26344C;
    private static final int HEADER = 0xF5192639;
    private static final int CARD = 0xFF17243A;
    private static final int INPUT = 0xFF0B1020;
    private static final int LINE = 0xFF26344C;
    private static final int TEXT = 0xFFF2F7FF;
    private static final int MUTED = 0xFFB3C3D9;
    private static final int DIM = 0xFF7F93AD;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int ACCENT_GREEN = 0xFF34D399;
    private static final int ACCENT = 0xFF67E8F9;
    private static final int ACCENT_VIOLET = 0xFFA78BFA;
    private static final int ACCENT_DIM = 0xFF1B5B63;
    private static final int SELECT = 0xD92A3B4E;
    private static final int CARD_HOVER = 0xFF1F2B40;
    private static final int HOT_EDGE = 0xFF3A5878;

    private static final int ROW_MODULE = 0;
    private static final int ROW_BOOL = 1;
    private static final int ROW_MODE = 2;
    private static final int ROW_NUMBER = 3;
    private static final int ROW_KEY = 4;
    private static final int ROW_COLOR = 5;
    private static final int ROW_TEXT = 6;
    private static final int ROW_BIND = 7;
    private static final int ROW_SPACER = 8;

    private static final class Row {
        final int type;
        final AacModule module;
        final Setting setting;
        final float height;
        final SettingAvailability availability;

        Row(int type, AacModule module, Setting setting, float height) {
            this(type, module, setting, height, SettingAvailability.AVAILABLE);
        }

        Row(int type, AacModule module, Setting setting, float height, SettingAvailability availability) {
            this.availability = availability;
            this.type = type;
            this.module = module;
            this.setting = setting;
            this.height = availability == SettingAvailability.AVAILABLE ? height : 25f;
        }
    }

    public static float canvasScale(int w, int h) {
        if (w <= 0 || h <= 0) return 0f;
        return Math.min(2f, Math.min((w - 8f) / CANVAS_W, (h - 8f) / CANVAS_H));
    }

    public static float canvasOriginX(int w, int h) {
        float scale = canvasScale(w, h);
        return (w - CANVAS_W * scale) / 2f;
    }

    public static float canvasOriginY(int w, int h) {
        float scale = canvasScale(w, h);
        return (h - CANVAS_H * scale) / 2f;
    }

    public void render(Host host, ClickGuiState gui, boolean listeningBind, boolean searching, int w, int h, long now) {
        if (w <= 0 || h <= 0) return;
        float scale = canvasScale(w, h);
        if (scale <= 0.01f) return;
        host.setTransform(0, 0, 1);
        host.rect(0, 0, w, h, 0x66050709);
        host.setTransform(canvasOriginX(w, h), canvasOriginY(w, h), scale);
        try {
            RootState state = RootState.get();
            List<AacModule> all = state.modules().all();
            String query = gui.search() == null ? "" : gui.search().trim().toLowerCase(Locale.ROOT);
            float pulse = motionPulse(now);
            boolean caretVisible = ((now / 500L) & 1L) == 0L;
            boolean pointer = host.hasPointer();
            float hoverX = pointer ? host.pointerX() : -1f;
            float hoverY = pointer ? host.pointerY() : -1f;
            panels(host, gui, all, query, pulse, listeningBind, hoverX, hoverY);
            toolbar(host, state, gui, searching, pulse, caretVisible, hoverX, hoverY);
            if (gui.isProfileMenuOpen()) profileMenu(host, state, gui, pulse, hoverX, hoverY);
            hint(host);
        } finally {
            host.setTransform(0, 0, 1);
        }
    }

    private static void panels(Host g, ClickGuiState gui, List<AacModule> all, String query, float pulse,
                               boolean listeningBind, float hoverX, float hoverY) {
        int[] order = gui.panelOrder();
        Category[] categories = Category.values();
        for (int orderIndex = 0; orderIndex < order.length; orderIndex++) {
            Category cat = categories[order[orderIndex]];
            List<AacModule> mods = new ArrayList<AacModule>();
            for (AacModule m : all) {
                if (m.category() != cat) continue;
                if (!query.isEmpty()) {
                    String name = I18n.get().tr(m.nameKey()).toLowerCase(Locale.ROOT);
                    if (!name.contains(query) && !m.id().toLowerCase(Locale.ROOT).contains(query)) continue;
                }
                mods.add(m);
            }
            if (!query.isEmpty() && mods.isEmpty()) continue;
            // While searching, matching panels auto-expand even if the player collapsed them.
            boolean open = gui.isCategoryOpen(cat) || !query.isEmpty();
            float px = gui.panelX(cat);
            float py = gui.panelY(cat);
            AacModule selected = selectedModule(gui, all);
            boolean offhand = cat == Category.INVENTORY && RootState.get().game() != null
                    && RootState.get().game().hasOffhand();
            List<Row> rows = open ? buildRows(mods, selected, offhand) : new ArrayList<Row>();
            float contentHeight = 0f;
            for (Row row : rows) contentHeight += row.height;
            float maxContent = Math.max(24f, CANVAS_H - py - PANEL_HEADER_H - 12f);
            float viewport = open ? Math.min(Math.max(24f, contentHeight), maxContent) : 0f;
            float panelH = PANEL_HEADER_H + (open ? viewport + 8f : 0f);
            int maxScroll = Math.max(0, (int) Math.ceil(contentHeight - viewport));
            // A visibility condition or selection change can shorten the list at any time.
            gui.scrollColumnBy(cat, 0, maxScroll);
            int scroll = Math.min(gui.scrollColumn(cat), maxScroll);

            boolean hotHeader = inside(hoverX, hoverY, px, py, PANEL_W, PANEL_HEADER_H);
            boolean hotChevron = inside(hoverX, hoverY, px + 2f, py + 2f, 18f, PANEL_HEADER_H - 4f);
            g.roundRect(px - 1f, py - 1f, PANEL_W + 2f, panelH + 2f, 4f, 0x55000000);
            box(g, px, py, PANEL_W, panelH, 3, PANEL, hotHeader ? 0xFF3A5878 : PANEL_B);
            // Header strip, squared off at the bottom when the body is visible.
            g.roundRect(px + 1f, py + 1f, PANEL_W - 2f, PANEL_HEADER_H, 2f, hotHeader ? 0xF51E2E44 : HEADER);
            accentLine(g, px + 9f, py + 1f, PANEL_W - 18f, 1f, pulse);
            g.rect(px + 1f, py + PANEL_HEADER_H, PANEL_W - 2f, 1f, LINE);
            if (hotChevron) g.roundRect(px + 3f, py + 3f, 16f, PANEL_HEADER_H - 6f, 2f, 0x1FFFFFFF);

            // Header drag surface first; the collapse chevron is added after so it wins clicks.
            g.addHit(HIT_DRAG, cat.id(), px, py, PANEL_W, PANEL_HEADER_H);
            g.addHit(HIT_CATEGORY, cat, px + 2f, py + 2f, 18f, PANEL_HEADER_H - 4f);
            chevron(g, px + 10f, py + PANEL_HEADER_H / 2f, 3f, open ? ACCENT : (hotChevron ? WHITE : MUTED), open);
            categoryIcon(g, cat, px + 20f, py + 5f, 11f, open ? ACCENT : DIM);
            label(g, I18n.get().tr(cat.labelKey()), px + 35f, py + PANEL_HEADER_H / 2f + .5f,
                    PANEL_W - 66f, 8.5f, true, open ? WHITE : (hotHeader ? TEXT : MUTED));
            int enabled = 0;
            for (AacModule m : mods) {
                if (m.isEnabled() && (offhand || !"auto_totem".equals(m.id()))) enabled++;
            }
            label(g, enabled + "/" + mods.size(), px + PANEL_W - 29f, py + PANEL_HEADER_H / 2f + .5f,
                    24f, 6.5f, false, MUTED);

            if (!open) continue;
            float bodyX = px + 5f;
            float bodyW = PANEL_W - 10f;
            float clipTop = py + PANEL_HEADER_H + 4f;
            float clipBottom = clipTop + viewport;
            g.addHit(HIT_PANEL, (IntConsumer) delta -> gui.scrollColumnBy(cat, (int) (delta * SCROLL_STEP), maxScroll),
                    px, py + PANEL_HEADER_H, PANEL_W, panelH - PANEL_HEADER_H);
            scrollThumb(g, px + PANEL_W - 3f, clipTop, viewport, scroll, maxScroll);

            if (rows.isEmpty()) {
                center(g, tr("hud.no_modules", "No matches"), px, clipTop + 14f, PANEL_W, 7.5f, false, DIM);
                continue;
            }
            float y = clipTop - scroll;
            for (Row row : rows) {
                float rowTop = y;
                float rowBottom = y + row.height;
                y = rowBottom;
                if (rowBottom <= clipTop + 0.5f || rowTop >= clipBottom - 0.5f) continue;
                if (rowTop < clipTop - 0.5f || rowBottom > clipBottom + 0.5f) continue;
                if (row.availability != SettingAvailability.AVAILABLE) {
                    disabledRow(g, row, bodyX, rowTop, bodyW, selected == row.module);
                    continue;
                }
                if (row.type != ROW_MODULE && row.type != ROW_SPACER
                        && inside(hoverX, hoverY, bodyX, rowTop, bodyW, row.height - 1f)) {
                    g.roundRect(bodyX, rowTop, bodyW, row.height - 1f, 2f, 0x14FFFFFF);
                }
                switch (row.type) {
                    case ROW_MODULE:
                        moduleRow(g, gui, row.module, bodyX, rowTop, bodyW, pulse, hoverX, hoverY);
                        break;
                    case ROW_BOOL:
                        boolRow(g, row.setting, bodyX, rowTop, bodyW);
                        break;
                    case ROW_MODE:
                        modeRow(g, row.setting, bodyX, rowTop, bodyW);
                        break;
                    case ROW_NUMBER:
                        numberRow(g, row.setting, bodyX, rowTop, bodyW);
                        break;
                    case ROW_KEY:
                        keyRow(g, gui, row.setting, bodyX, rowTop, bodyW);
                        break;
                    case ROW_COLOR:
                        colorRow(g, row.setting, bodyX, rowTop, bodyW);
                        break;
                    case ROW_TEXT:
                        textRow(g, gui, row.setting, bodyX, rowTop, bodyW);
                        break;
                    case ROW_BIND:
                        bindRow(g, row.module, listeningBind, bodyX, rowTop, bodyW);
                        break;
                    default:
                        break;
                }
            }
        }
    }

    private static List<Row> buildRows(List<AacModule> mods, AacModule selected, boolean offhand) {
        List<Row> rows = new ArrayList<Row>();
        RootState state = RootState.get();
        for (AacModule m : mods) {
            boolean totem = "auto_totem".equals(m.id());
            SettingAvailability moduleState = totem && !offhand
                    ? SettingAvailability.NO_OFFHAND : SettingAvailability.AVAILABLE;
            rows.add(new Row(ROW_MODULE, m, null, ROW_H + 2f, moduleState));
            if (selected == null || !m.id().equals(selected.id())) continue;
            if (moduleState == SettingAvailability.AVAILABLE) rows.add(new Row(ROW_BIND, m, null, ROW_H + 1f));
            for (Setting s : m.settings()) {
                if (!s.isVisible()) continue;
                rows.add(new Row(settingRowType(s), m, s, settingRowHeight(s),
                        m.settingAvailability(s, state.environment(), offhand)));
            }
            rows.add(new Row(ROW_SPACER, null, null, 4f));
        }
        return rows;
    }

    private static void disabledRow(Host g, Row row, float x, float y, float w, boolean selected) {
        String name = row.setting == null ? I18n.get().tr(row.module.nameKey())
                : tr(row.setting.labelKey(), row.setting.id());
        g.roundRect(x, y, w, row.height - 1f, 2f, INPUT);
        label(g, name, x + 6f, y + 7f, w - 18f, 7.4f, false, DIM);
        label(g, row.availability.label(I18n.get().language()), x + 6f, y + 17f, w - 10f, 6.8f, false, MUTED);
        if (row.type == ROW_MODULE) {
            chevron(g, x + w - 7f, y + 7f, 2.2f, DIM, selected);
            g.addHit(HIT_EXPAND, row.module, x, y, w, row.height - 1f);
        }
    }

    private static int settingRowType(Setting s) {
        switch (s.kind()) {
            case BOOL: return ROW_BOOL;
            case MODE: return ROW_MODE;
            case NUMBER: return ROW_NUMBER;
            case KEY: return ROW_KEY;
            case COLOR: return ROW_COLOR;
            case TEXT: return ROW_TEXT;
            default: return ROW_BOOL;
        }
    }

    private static float settingRowHeight(Setting s) {
        switch (s.kind()) {
            case NUMBER: return 27f;
            case TEXT: return 25f;
            default: return 17f;
        }
    }

    private static void moduleRow(Host g, ClickGuiState gui, AacModule m, float x, float y, float w, float pulse,
                                  float hoverX, float hoverY) {
        boolean on = m.isEnabled();
        boolean selected = m.id().equals(gui.selectedModuleId());
        boolean hot = inside(hoverX, hoverY, x, y + 1f, w, ROW_H - 1f);
        float ry = y + 1f;
        if (selected) {
            g.roundRect(x, ry, w, ROW_H - 1f, 2f, SELECT);
            accentLine(g, x, ry + 3f, 2f, ROW_H - 7f, pulse);
        } else {
            if (hot) g.roundRect(x, ry, w, ROW_H - 1f, 2f, 0xFF1E2B40);
            if (on) g.roundRect(x + 1f, ry, w - 2f, ROW_H - 1f, 2f,
                    alpha(ACCENT_GREEN, (hot ? 26 : 14) + Math.round(8 * pulse)));
        }
        if (on) dot(g, x + 8f, ry + ROW_H / 2f, 1.7f, ACCENT_GREEN);
        else dot(g, x + 8f, ry + ROW_H / 2f, 1.4f, hot ? 0xFF8EA4C0 : 0xFF4D6078);
        String name = I18n.get().tr(m.nameKey());
        float right = x + w - 14f;
        if (m.keybind() != -1) {
            String key = KeyNames.name(m.keybind());
            float kw = Math.min(24f, g.measureText(key, 5.8f, true) + 4f);
            badge(g, key, right - kw, ry + ROW_H / 2f, kw, 9f, 5.8f, CARD, hot ? WHITE : MUTED);
            right -= kw + 2f;
        }
        label(g, name, x + 14f, ry + ROW_H / 2f, right - x - 14f, 8.2f, on || selected || hot,
                on || selected || hot ? WHITE : MUTED);
        chevron(g, x + w - 7f, ry + ROW_H / 2f, 2.2f, selected ? ACCENT : (hot ? MUTED : DIM), selected);
        g.addHit(HIT_MODULE, m, x, ry, w - 14f, ROW_H - 1f);
        g.addHit(HIT_EXPAND, m, x + w - 15f, ry, 15f, ROW_H - 1f);
    }

    private static void boolRow(Host g, Setting s, float x, float y, float w) {
        float cy = y + 8.5f;
        label(g, tr(s.labelKey(), s.id()), x + 6f, cy, w - 34f, 7.6f, false, TEXT);
        boolean on = s.asBool();
        float tw = 18f, th = 9f, tx = x + w - tw - 5f, ty = cy - th / 2f;
        g.roundRect(tx, ty, tw, th, th / 2f, on ? ACCENT_DIM : 0xFF30425A);
        dot(g, on ? tx + tw - th / 2f : tx + th / 2f, cy, th * .36f, on ? ACCENT : MUTED);
        g.addHit(HIT_BOOL, s, x, y, w, 17f);
    }

    private static void modeRow(Host g, Setting s, float x, float y, float w) {
        float cy = y + 8.5f;
        label(g, tr(s.labelKey(), s.id()), x + 6f, cy, w - 50f, 7.6f, false, TEXT);
        String value = s.asModeName();
        if (value == null || value.isEmpty()) value = "-";
        float mw = 40f;
        box(g, x + w - mw - 5f, cy - 6.5f, mw, 13f, 2f, INPUT, LINE);
        center(g, fit(g, value, mw - 12f, 6.8f, true, false), x + w - mw - 5f, cy, mw - 10f, 6.8f, true, ACCENT);
        chevron(g, x + w - 9f, cy, 2f, MUTED, true);
        g.addHit(HIT_MODE, s, x, y, w, 17f);
    }

    private static void numberRow(Host g, Setting s, float x, float y, float w) {
        String name = tr(s.labelKey(), s.id());
        String value = formatNumber(s.asNumber());
        label(g, name, x + 6f, y + 8f, w - 42f, 7.6f, false, TEXT);
        label(g, value, x + w - 30f, y + 8f, 26f, 7.2f, true, ACCENT);
        float tx = x + 6f, tw = w - 12f, ty = y + 19f;
        double frac = s.max() > s.min() ? (s.asNumber() - s.min()) / (s.max() - s.min()) : 0;
        frac = Math.max(0, Math.min(1, frac));
        g.roundRect(tx, ty - 1.5f, tw, 3f, 1.5f, 0xFF3B3E48);
        if (frac > 0.01) g.roundRect(tx, ty - 1.5f, (float) (tw * frac), 3f, 1.5f, ACCENT);
        dot(g, tx + (float) (tw * frac), ty, 3f, WHITE);
        g.addHit(HIT_SLIDER, s, tx, ty - 7f, tw, 14f);
    }

    private static void keyRow(Host g, ClickGuiState gui, Setting s, float x, float y, float w) {
        float cy = y + 8.5f;
        label(g, tr(s.labelKey(), s.id()), x + 6f, cy, w - 44f, 7.6f, false, TEXT);
        boolean listening = gui.isListeningSetting(s);
        String key = listening ? tr("gui.binding.press_key", "Press key...") : KeyNames.name(s.asKey());
        float kw = Math.min(40f, g.measureText(key, 6.8f, true) + 8f);
        box(g, x + w - kw - 5f, cy - 6f, kw, 12f, 2f, listening ? 0xFF183A43 : INPUT, listening ? ACCENT : LINE);
        center(g, fit(g, key, kw - 6f, 6.8f, true, false), x + w - kw - 5f, cy, kw, 6.8f, true,
                listening ? ACCENT : TEXT);
        g.addHit(HIT_SETTING_KEY, s, x, y, w, 17f);
    }

    private static void colorRow(Host g, Setting s, float x, float y, float w) {
        float cy = y + 8.5f;
        label(g, tr(s.labelKey(), s.id()), x + 6f, cy, w - 58f, 7.6f, false, TEXT);
        int rgb = s.asColor() & 0xFFFFFF;
        float sw = 15f, sh = 9f, sx = x + w - sw - 5f;
        box(g, sx, cy - sh / 2f, sw, sh, 2f, rgb | 0xFF000000, 0xFF7C818C);
        String hex = "#" + Integer.toHexString(0x1000000 | rgb).substring(1).toUpperCase(Locale.ROOT);
        label(g, hex, sx - 38f, cy, 36f, 5.8f, true, MUTED);
        g.addHit(HIT_COLOR, s, x, y, w, 17f);
    }

    private static void textRow(Host g, ClickGuiState gui, Setting s, float x, float y, float w) {
        boolean editing = gui.isEditingText(s);
        label(g, tr(s.labelKey(), s.id()), x + 6f, y + 7f, w - 12f, 7.2f, false, MUTED);
        String text = editing ? gui.textEditingBuffer() : s.asText();
        if (text == null) text = "";
        String shown = editing ? text + "|" : text;
        if (shown.isEmpty()) shown = "-";
        box(g, x + 5f, y + 13f, w - 10f, 10f, 1f, INPUT, editing ? ACCENT : LINE);
        label(g, fit(g, shown, w - 18f, 6.6f, false, editing), x + 9f, y + 18f, w - 18f, 6.6f, false,
                editing ? WHITE : (s.asText() == null || s.asText().isEmpty() ? DIM : TEXT));
        g.addHit(HIT_TEXT, s, x, y, w, 25f);
    }

    private static void bindRow(Host g, AacModule m, boolean listening, float x, float y, float w) {
        float cy = y + 8f;
        label(g, tr("gui.binding", "Key Binding"), x + 6f, cy, w - 48f, 7.2f, false, MUTED);
        String keyText = listening ? tr("gui.binding.press_key", "Press key...")
                : (m.keybind() == -1 ? tr("gui.binding.none", "None") : KeyNames.name(m.keybind()));
        float kw = Math.min(42f, g.measureText(keyText, 6.8f, true) + 8f);
        box(g, x + w - kw - 5f, cy - 6f, kw, 12f, 2f, listening ? 0xFF183A43 : CARD, listening ? ACCENT : LINE);
        center(g, fit(g, keyText, kw - 6f, 6.8f, true, false), x + w - kw - 5f, cy, kw, 6.8f, true,
                listening ? ACCENT : TEXT);
        g.addHit(HIT_KEYBIND, m, x, y, w, 17f);
    }

    private static void scrollThumb(Host g, float x, float y, float height, int first, int max) {
        if (max > 0 && height > 8f) g.rect(x, y + (height - 14f) * first / max, 1f, 14f, ACCENT);
    }

    private static void toolbar(Host g, RootState state, ClickGuiState gui, boolean searching, float pulse,
                                boolean caretVisible, float hoverX, float hoverY) {
        float x = gui.toolbarX(), y = gui.toolbarY(), w = TOOLBAR_W, h = TOOLBAR_H;
        boolean hotBar = inside(hoverX, hoverY, x, y, w, h);
        g.roundRect(x - 1f, y - 1f, w + 2f, h + 2f, 4f, 0x66000000);
        box(g, x, y, w, h, 3, PANEL, hotBar ? 0xFF3A5878 : PANEL_B);
        g.addHit(HIT_DRAG, ClickGuiState.TOOLBAR_ID, x, y, w, h);
        accentLine(g, x + 8f, y + 1f, w - 16f, 1f, pulse);

        logoMark(g, x + 6f, y + 6f, 14f);
        label(g, "AAC", x + 24f, y + h / 2f + .5f, 22f, 9f, true, WHITE);

        // Search field.
        float sx = x + 48f, sw = 86f, sy = y + 4f, sh = 18f;
        boolean hotSearch = inside(hoverX, hoverY, sx, sy, sw, sh);
        box(g, sx, sy, sw, sh, 2f, INPUT, searching ? ACCENT : (hotSearch ? HOT_EDGE : LINE));
        magnifier(g, sx + 5f, sy + 5f, 8f, searching ? ACCENT : (hotSearch ? WHITE : MUTED));
        String q = gui.search() == null ? "" : gui.search();
        String shown = q.isEmpty() ? tr("gui.search", "Search...") : q;
        String fit = fit(g, shown, sw - 26f, 7.2f, false, !q.isEmpty());
        label(g, fit, sx + 17f, sy + sh / 2f, sw - 22f, 7.2f, false,
                q.isEmpty() ? (hotSearch ? MUTED : DIM) : (searching ? WHITE : TEXT));
        if (searching && caretVisible) {
            g.rect(sx + 17f + Math.min(g.measureText(fit, 7.2f, false), sw - 26f) + 1f, sy + 5f, 1f, 8f, ACCENT);
        }
        g.addHit(HIT_SEARCH, null, sx, sy, sw, sh);

        // Profile chip.
        float px = x + 138f, pw = 74f;
        boolean hotProfile = inside(hoverX, hoverY, px, sy, pw, sh);
        box(g, px, sy, pw, sh, 2f, INPUT, gui.isProfileMenuOpen() ? ACCENT : (hotProfile ? HOT_EDGE : LINE));
        dot(g, px + 8f, sy + sh / 2f, 2.2f, ACCENT_GREEN);
        String profile = state.activeProfile() == null ? "default" : state.activeProfile();
        label(g, fit(g, profile, pw - 26f, 7.4f, false, false), px + 14f, sy + sh / 2f, pw - 24f, 7.4f, true,
                hotProfile ? WHITE : TEXT);
        chevron(g, px + pw - 7f, sy + sh / 2f, 2.2f, hotProfile ? WHITE : MUTED, true);
        g.addHit(HIT_PROFILE, null, px, sy, pw, sh);

        // Language chip.
        float lx = x + 216f, lw = 26f;
        boolean hotLang = inside(hoverX, hoverY, lx, sy, lw, sh);
        box(g, lx, sy, lw, sh, 2f, hotLang ? CARD_HOVER : CARD, hotLang ? HOT_EDGE : LINE);
        center(g, languageCode(), lx, sy + sh / 2f, lw, 7f, true, hotLang ? WHITE : TEXT);
        g.addHit(HIT_LANG, null, lx, sy, lw, sh);

        // HUD editor chip.
        float hx = x + 246f, hw = 30f;
        boolean hotHud = inside(hoverX, hoverY, hx, sy, hw, sh);
        box(g, hx, sy, hw, sh, 2f, hotHud ? CARD_HOVER : CARD, hotHud ? HOT_EDGE : LINE);
        center(g, "HUD", hx, sy + sh / 2f, hw, 7f, true, hotHud ? WHITE : TEXT);
        g.addHit(HIT_HUDEDIT, null, hx, sy, hw, sh);

        // Menu key chip.
        float mx = x + 280f, mw = 30f;
        boolean listening = gui.isMenuKeyListening();
        boolean hotMenu = inside(hoverX, hoverY, mx, sy, mw, sh);
        box(g, mx, sy, mw, sh, 2f, listening ? 0xFF183A43 : INPUT,
                listening ? ACCENT : (hotMenu ? HOT_EDGE : LINE));
        String keyText = listening ? "..." : KeyNames.menuName(RootState.get().menuKey());
        center(g, fit(g, keyText, mw - 4f, 6.8f, true, false), mx, sy + sh / 2f, mw, 6.8f, true,
                listening ? ACCENT : (hotMenu ? WHITE : MUTED));
        g.addHit(HIT_MENUKEY, null, mx, sy, mw, sh);

        // Reset positions chip.
        float rx = x + 314f, rw = 14f;
        boolean hotReset = inside(hoverX, hoverY, rx, sy, rw, sh);
        box(g, rx, sy, rw, sh, 2f, hotReset ? CARD_HOVER : CARD, hotReset ? HOT_EDGE : LINE);
        center(g, "R", rx, sy + sh / 2f, rw, 7f, true, hotReset ? WHITE : MUTED);
        g.addHit(HIT_RESET, null, rx, sy, rw, sh);
    }

    private static void profileMenu(Host g, RootState state, ClickGuiState gui, float pulse,
                                    float hoverX, float hoverY) {
        List<String> names = state.profiles() == null ? new ArrayList<String>() : new ArrayList<String>(state.profiles().list());
        int count = Math.min(8, names.size());
        int max = names.size() - count;
        int first = Math.min(gui.scrollProfiles(), max);
        float w = 142f;
        float x = gui.toolbarX() + 138f;
        if (x + w > CANVAS_W - 6f) x = CANVAS_W - 6f - w;
        if (x < 6f) x = 6f;
        float listH = count * 18f;
        float h = 20f + Math.max(18f, listH) + 6f + 18f + 6f + 18f + 6f;
        float y = gui.toolbarY() + TOOLBAR_H + 4f;
        if (y + h > CANVAS_H - 6f) y = Math.max(6f, CANVAS_H - 6f - h);
        g.roundRect(x - 1f, y - 1f, w + 2f, h + 2f, 3f, 0x88000000);
        box(g, x, y, w, h, 3, INPUT, PANEL_B);
        g.addHit(HIT_PROFILE_MENU, (IntConsumer) delta -> gui.scrollProfilesBy(delta, max), x, y, w, h);
        scrollThumb(g, x + w - 3f, y + 22f, Math.max(18f, listH), first, max);
        label(g, tr("gui.profile", "Profile").toUpperCase(Locale.ROOT), x + 10f, y + 11f, w - 20f, 6.5f, true, DIM);
        float iy = y + 20f;
        if (names.isEmpty()) {
            center(g, tr("gui.profile.default", "Default"), x, iy + 9f, w, 8f, false, MUTED);
            iy += 18f;
        } else {
            for (String name : names.subList(first, first + count)) {
                boolean active = name.equals(state.activeProfile());
                boolean hot = inside(hoverX, hoverY, x + 5f, iy, w - 10f, 18f);
                if (active) {
                    g.roundRect(x + 5f, iy, w - 10f, 16f, 2f, SELECT);
                    accentLine(g, x + 5f, iy + 4f, 2f, 8f, pulse);
                } else if (hot) {
                    g.roundRect(x + 5f, iy, w - 10f, 16f, 2f, 0x14FFFFFF);
                }
                dot(g, x + 14f, iy + 9f, 2f, active ? ACCENT_GREEN : (hot ? WHITE : DIM));
                label(g, fit(g, name, w - 34f, 8f, active, false), x + 21f, iy + 9f, w - 30f, 8f, active || hot,
                        active || hot ? WHITE : TEXT);
                g.addHit(HIT_PROFILE, name, x + 5f, iy, w - 10f, 18f);
                iy += 18f;
            }
        }
        g.rect(x + 8f, iy, w - 16f, 1f, LINE);
        iy += 6f;
        boolean hotNew = inside(hoverX, hoverY, x + 5f, iy, w - 10f, 18f);
        if (hotNew) g.roundRect(x + 5f, iy, w - 10f, 16f, 2f, 0x14FFFFFF);
        label(g, "+ " + tr("gui.profile.new", "New Profile"), x + 10f, iy + 9f, w - 20f, 7.6f, true,
                hotNew ? WHITE : ACCENT);
        g.addHit(HIT_PROFILE_NEW, null, x + 5f, iy, w - 10f, 18f);
        iy += 18f;
        g.rect(x + 8f, iy, w - 16f, 1f, LINE);
        iy += 6f;
        boolean listening = gui.isMenuKeyListening();
        boolean hotMenu = inside(hoverX, hoverY, x + 6f, iy, w - 12f, 16f);
        String menuText = listening ? tr("gui.binding.press_key", "Press key...")
                : "MENU: " + KeyNames.menuName(RootState.get().menuKey());
        box(g, x + 6f, iy, w - 12f, 16f, 2f, listening ? 0xFF183A43 : PANEL,
                listening ? ACCENT : (hotMenu ? HOT_EDGE : LINE));
        center(g, fit(g, menuText, w - 24f, 7.2f, true, false), x + 6f, iy + 8f, w - 12f, 7.2f, true,
                listening ? ACCENT : (hotMenu ? WHITE : MUTED));
        g.addHit(HIT_MENUKEY, Boolean.TRUE, x + 6f, iy, w - 12f, 16f);
    }

    private static void hint(Host g) {
        String text = "Drag headers to move | Click arrow to collapse | R reset";
        float w = g.measureText(text, 6.2f, false);
        g.textSmooth(text, CANVAS_W - w - 8f, CANVAS_H - 10f, 6.2f, false, 0x99A1A1AA);
    }

    private static void logoMark(Host g, float x, float y, float size) {
        g.roundRect(x, y, size, size, 3f, 0xFF26344C);
        g.roundRect(x + 1f, y + 1f, size - 2f, size - 2f, 2f, 0xFF0B1020);
        float cx = x + size / 2f;
        stroke(g, x + 4f, y + size - 4f, cx, y + 4f, 1.8f, ACCENT_GREEN, ACCENT);
        stroke(g, cx, y + 4f, x + size - 4f, y + size - 4f, 1.8f, ACCENT, ACCENT_VIOLET);
        float dy = 1.1f;
        float diamondY = y + size * .43f;
        stroke(g, cx, diamondY - dy, cx + dy, diamondY, .9f, ACCENT, ACCENT_VIOLET);
        stroke(g, cx + dy, diamondY, cx, diamondY + dy, .9f, ACCENT_VIOLET, ACCENT);
        stroke(g, cx, diamondY + dy, cx - dy, diamondY, .9f, ACCENT, ACCENT_VIOLET);
        stroke(g, cx - dy, diamondY, cx, diamondY - dy, .9f, ACCENT_VIOLET, ACCENT);
    }

    private static void categoryIcon(Host g, Category cat, float x, float y, float s, int c) {
        float cx = x + s / 2f, cy = y + s / 2f;
        switch (cat) {
            case COMBAT:
                dot(g, cx, cy, s * .34f, c);
                dot(g, cx, cy, s * .18f, INPUT);
                break;
            case MOVEMENT:
                chevron(g, x + 1f, cy, s * .28f, c, true);
                chevron(g, x + s * .45f, cy, s * .28f, c, true);
                break;
            case RENDER:
                dot(g, cx, cy, s * .38f, c);
                dot(g, cx, cy, s * .2f, INPUT);
                break;
            case WORLD:
                dot(g, cx, cy, s * .4f, c);
                g.rect(cx - s * .06f, y, s * .12f, s, INPUT);
                g.rect(x, cy - s * .06f, s, s * .12f, INPUT);
                break;
            case INVENTORY:
                box(g, x + 1f, y + 1f, s - 2f, s - 2f, 1f, INPUT, c);
                g.rect(x + 2f, y + s * .45f, s - 4f, 1.1f, c);
                break;
            case HUD:
            default:
                box(g, x, y + s * .15f, s, s * .7f, 1f, INPUT, c);
                g.rect(x + s * .2f, y + s * .38f, s * .6f, 1.1f, c);
        }
    }

    private static void magnifier(Host g, float x, float y, float s, int c) {
        dot(g, x + s * .38f, y + s * .38f, s * .32f, c);
        dot(g, x + s * .38f, y + s * .38f, s * .2f, INPUT);
        g.rect(x + s * .62f, y + s * .62f, s * .34f, 1.5f, c);
    }

    private static String languageCode() {
        String id = I18n.get().language().id();
        return id != null && id.toLowerCase(Locale.ROOT).startsWith("zh") ? "ZH" : "EN";
    }

    private static AacModule selectedModule(ClickGuiState gui, List<AacModule> all) {
        String id = gui.selectedModuleId();
        if (id == null) return null;
        for (AacModule m : all) if (m.id().equals(id)) return m;
        return RootState.get().modules().get(id);
    }

    private static boolean inside(float px, float py, float x, float y, float w, float h) {
        return px >= x && px <= x + w && py >= y && py <= y + h;
    }

    private static void box(Host g, float x, float y, float w, float h, float r, int fill, int edge) {
        g.roundRect(x + 1f, y + 1f, w, h, r, 0x44000000);
        g.roundRect(x, y, w, h, r, edge);
        g.roundRect(x + 1f, y + 1f, w - 2f, h - 2f, Math.max(0f, r - 1f), fill);
    }

    private static void accentLine(Host g, float x, float y, float w, float h, float pulse) {
        if (w <= 0 || h <= 0) return;
        float first = w * .48f;
        g.gradientRectH(x, y, first, h, ACCENT_GREEN, ACCENT);
        g.gradientRectH(x + first, y, w - first, h, ACCENT, ACCENT_VIOLET);
        if (w > 4 && pulse > .05f) {
            float highlight = x + w * (.08f + .84f * pulse);
            g.rect(highlight, y, Math.max(1f, w * .05f), h, alpha(WHITE, 16));
        }
    }

    private static float motionPulse(long now) {
        long tick = now % 4000L;
        if (tick < 0) tick += 4000L;
        return .5f + .5f * (float) Math.sin(tick * 0.0015707963f);
    }

    private static int alpha(int rgb, int a) {
        int clamped = Math.max(0, Math.min(255, a));
        return (rgb & 0x00FFFFFF) | (clamped << 24);
    }

    private static void badge(Host g, String text, float x, float cy, float w, float h, float size, int bg, int color) {
        g.roundRect(x, cy - h / 2f, w, h, 2f, bg);
        center(g, text, x + 1f, cy, w - 2f, size, true, color);
    }

    private static void dot(Host g, float x, float y, float r, int c) {
        g.roundRect(x - r, y - r, 2 * r, 2 * r, r, c);
    }

    private static void chevron(Host g, float x, float y, float r, int c, boolean down) {
        float t = Math.max(1.1f, r * .35f);
        if (down) {
            stroke(g, x - r, y - r * .5f, x, y + r * .5f, t, c, c);
            stroke(g, x, y + r * .5f, x + r, y - r * .5f, t, c, c);
        } else {
            stroke(g, x - r * .5f, y - r, x + r * .5f, y, t, c, c);
            stroke(g, x + r * .5f, y, x - r * .5f, y + r, t, c, c);
        }
    }

    private static void stroke(Host g, float x, float y, float x2, float y2, float t, int a, int b) {
        int steps = Math.max(1, (int) Math.ceil(Math.max(Math.abs(x2 - x), Math.abs(y2 - y)) * 1.5f));
        for (int i = 0; i <= steps; i++) {
            float f = i / (float) steps;
            g.rect(x + f * (x2 - x) - t / 2f, y + f * (y2 - y) - t / 2f, t, t, mix(a, b, f));
        }
    }

    private static float label(Host g, String s, float x, float cy, float max, float size, boolean bold, int c) {
        String text = fit(g, s, max, size, bold, false);
        if (text.isEmpty()) return x;
        g.textSmooth(text, x, cy - .5f * size, size, bold, c);
        return x + g.measureText(text, size, bold);
    }

    private static void center(Host g, String s, float x, float cy, float w, float size, boolean bold, int c) {
        String text = fit(g, s, w, size, bold, false);
        if (!text.isEmpty()) {
            g.textSmooth(text, x + (w - g.measureText(text, size, bold)) / 2f, cy - .5f * size, size, bold, c);
        }
    }

    private static String fit(Host g, String s, float w, float size, boolean bold, boolean tail) {
        if (s == null || w <= 0) return "";
        if (g.measureText(s, size, bold) <= w) return s;
        float dotW = g.measureText("...", size, bold);
        float room = w - dotW;
        if (room <= 0) return "";
        int n = 0;
        while (n < s.length()) {
            String part = tail ? s.substring(s.length() - n - 1) : s.substring(0, n + 1);
            if (g.measureText(part, size, bold) > room) break;
            n++;
        }
        if (n <= 0) return "...";
        return tail ? "..." + s.substring(s.length() - n) : s.substring(0, n) + "...";
    }

    private static String tr(String key, String fallback) {
        return I18n.get().has(key) ? I18n.get().tr(key) : fallback;
    }

    private static String formatNumber(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.001) return String.valueOf((long) Math.rint(v));
        return String.format(Locale.ROOT, "%.2f", v);
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int gr = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (gr << 8) | bl;
    }
}
