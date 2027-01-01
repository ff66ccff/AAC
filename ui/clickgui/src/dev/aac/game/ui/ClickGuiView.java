package dev.aac.game.ui;

import dev.aac.core.RootState;
import dev.aac.core.i18n.I18n;
import dev.aac.core.state.Category;
import dev.aac.core.state.KeyNames;
import dev.aac.core.state.Setting;
import dev.aac.core.state.AacModule;
import dev.aac.core.ui.ClickGuiState;
import dev.aac.core.ui.ClickGuiState.Filter;
import dev.aac.core.ui.ClickGuiEditor;
import dev.aac.core.ui.ClickGuiEditor.Channel;
import dev.aac.core.ui.ClickGuiEditor.Popup;
import dev.aac.core.ui.ClickGuiPreferences;
import dev.aac.game.ui.ClickGuiRows.Panel;
import dev.aac.game.ui.ClickGuiRows.Module;
import dev.aac.game.ui.ClickGuiRows.Row;
import dev.aac.game.ui.ClickGuiRows.Ease;
import java.awt.Color;
import java.util.List;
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

    public static final int HIT_NUMBER = 21, HIT_CLEAR = 22, HIT_PAGE = 23, HIT_THEME = 24, HIT_FILTER = 25;
    public static final int HIT_POPUP = 26, HIT_CHANNEL = 27, HIT_CLOSE = 28, HIT_APPLY = 29;
    public static final int HIT_RECENT_COLOR = 30, HIT_ACCENT = 31, HIT_SOUND = 32, HIT_MOTION = 33, HIT_DEFAULTS = 34;

    public interface Host {
        default boolean pressed() { return false; }
        default boolean dragging(Setting setting) { return false; }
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

    private static final float CANVAS_W = 820f, CANVAS_H = 470f;
    private static final float COMPACT_W = 412f, COMPACT_H = 228f;
    private static final float PANEL_W = 124f;
    private static final float TOOLBAR_H = 26f;
    private static final int PANEL_B = 0xFF253148, HEADER = 0xF5192639, CARD = 0xFF151F31;
    private static final int INPUT = 0xFF0B1020, LINE = PANEL_B, TEXT = 0xFFF2F7FF;
    private static final int MUTED = 0xFFB3C3D9, DIM = 0xFF9BADC8, WHITE = 0xFFFFFFFF;
    private static final int ACCENT_GREEN = 0xFF34D399, ACCENT_VIOLET = 0xFFA78BFA;
    private static final int SELECT = 0xFF2A3B4E, CARD_HOVER = 0xFF23334C, HOT_EDGE = 0xFF496786;
    private static final int DANGER = 0xFFFF8999;
    private static final Object[] NO_ARGS = {};
    private static final Filter[] FILTERS = Filter.values();
    private final ClickGuiRows rows = new ClickGuiRows();
    // ModuleManager.all() is a live, unmodifiable view of the backing registry.
    private final List<AacModule> modules = RootState.get().modules().all();
    private final Ease[] chips = new Ease[32];
    private final TextFit textFit = new TextFit();
    private List<String> profiles;
    private final IntConsumer profileScroll = this::scrollProfiles;
    private ClickGuiState gui;
    private Host g;
    private long now;
    private boolean compact, motion, pressed;
    private float width, height, mx, my, pulse;
    private int accent, panel;
    private String hint, detail;
    private int menuCode = -1;
    private String menuLabel;
    private int profileMax;
    private String bubble;
    private float bubbleY;

    public ClickGuiView() {
        for (int i = 0; i < chips.length; i++) chips[i] = new Ease();
    }

    public static boolean compact(int w, int h) {
        return w < 620 || h < 355;
    }

    public static float canvasScale(int w, int h) {
        if (w <= 0 || h <= 0) return 0f;
        boolean small = compact(w, h);
        return Math.min(2f, Math.min((w - 8f) / (small ? COMPACT_W : CANVAS_W),
                (h - 8f) / (small ? COMPACT_H : CANVAS_H)));
    }

    public static float canvasOriginX(int w, int h) {
        return (w - (compact(w, h) ? COMPACT_W : CANVAS_W) * canvasScale(w, h)) / 2f;
    }

    public static float canvasOriginY(int w, int h) {
        return (h - (compact(w, h) ? COMPACT_H : CANVAS_H) * canvasScale(w, h)) / 2f;
    }

    public void render(Host host, ClickGuiState state, boolean listeningBind, boolean searching, int w, int h, long time) {
        float scale = canvasScale(w, h);
        if (scale <= .01f) return;
        gui = state;
        g = host;
        now = time;
        compact = compact(w, h);
        width = compact ? COMPACT_W : CANVAS_W;
        height = compact ? COMPACT_H : CANVAS_H;
        ClickGuiPreferences prefs = gui.preferences();
        motion = prefs.motion();
        accent = prefs.accent();
        panel = alpha(0xFF0E1422, Math.round(prefs.opacity() * 2.55f));
        pulse = motion ? motionPulse(now) : 0;
        gui.advance(now);
        boolean pointer = g.hasPointer();
        mx = pointer ? g.pointerX() : -1;
        my = pointer ? g.pointerY() : -1;
        pressed = g.pressed();
        bubble = detail = null;
        hint = tr("gui.click.hint");
        textFit.begin(host, scale);
        RootState root = RootState.get();
        if (root.menuKey() != menuCode) {
            menuCode = root.menuKey();
            menuLabel = KeyNames.menuName(menuCode);
        }
        rows.update(gui, modules, menuCode, now);
        g.setTransform(0, 0, 1);
        g.rect(0, 0, w, h, 0x66050709);
        g.setTransform(canvasOriginX(w, h), canvasOriginY(w, h), scale);
        try {
            boolean modal = gui.editor().active() || gui.isProfileMenuOpen();
            float px = mx, py = my;
            if (modal) mx = my = -1;
            panels(listeningBind, searching);
            toolbar(root, searching);
            if (bubble != null && !modal) {
                float bw = Math.min(110, g.measureText(bubble, 8, true) + 14);
                float x = Math.max(1, Math.min(width - bw - 1, mx - bw / 2));
                box(g, x, bubbleY, bw, 16, 3, INPUT, accent);
                center(g, bubble, x + 2, bubbleY + 8, bw - 4, 8, true, TEXT);
            }
            if (listeningBind || gui.listeningSettingId() != null || gui.isMenuKeyListening()) {
                tip(gui.isMenuKeyListening() ? "gui.click.menu_capture" : "gui.click.capture", null);
            }
            mx = px;
            my = py;
            if (gui.isProfileMenuOpen()) profileMenu(root);
            else profiles = null;
            if (gui.editor().active()) popup();
            else if (!gui.isProfileMenuOpen()) footer();
        } finally {
            g.setTransform(0, 0, 1);
        }
    }

    private void panels(boolean listening, boolean searching) {
        int first = 0;
        if (compact) {
            first = gui.page() * 3;
            if (gui.filtering() && rows.matches > 0 && emptyPage(first)) {
                gui.switchPage();
                first = gui.page() * 3;
            }
        }
        for (int i = 0; i < rows.panels.length; i++) {
            int index = gui.panelAt(i);
            if (compact && (index < first || index >= first + 3)) continue;
            Panel p = rows.panels[index];
            if (gui.filtering() && p.total == 0) continue;
            panel(p, compact ? 10 + 134 * (index - first) : gui.panelX(p.category),
                    compact ? 56 : gui.panelY(p.category), listening, searching);
        }
        if (gui.filtering() && rows.matches == 0) {
            box(g, width / 2 - 122, height / 2 - 18, 244, 36, 4, INPUT, LINE);
            center(g, tr("gui.click.empty"), width / 2 - 118, height / 2, 236, 9, true, MUTED);
        }
        if (!compact && gui.guideX() >= 0) g.rect(gui.guideX(), 0, 1, height, alpha(accent, 170));
        if (!compact && gui.guideY() >= 0) g.rect(0, gui.guideY(), width, 1, alpha(accent, 170));
    }

    private boolean emptyPage(int first) {
        return rows.panels[first].total + rows.panels[first + 1].total + rows.panels[first + 2].total == 0;
    }

    private void panel(Panel p, float x, float y, boolean listening, boolean searching) {
        Category cat = p.category;
        boolean open = gui.isCategoryOpen(cat) || gui.filtering();
        float expansion = p.expansion.to(open, now, 160, motion);
        float viewport = Math.min(Math.max(27, p.height), height - y - 48);
        float body = (viewport + 8) * expansion;
        float top = y + 26, bottom = top + body - 8;
        boolean hot = over(x, y, PANEL_W, 22);
        float hover = p.hover.to(hot, now, 140, motion);
        if (over(x, y, PANEL_W, 22 + body)) tip(compact ? "gui.click.compact" : "gui.click.header", p.label);
        surface(x, y, PANEL_W, 22 + body, mix(PANEL_B, HOT_EDGE, hover));
        g.roundRect(x + 1, y + 1, PANEL_W - 2, 20, 2, mix(HEADER, pressed ? SELECT : CARD_HOVER, hover));
        accentLine(g, x + 9, y + 1, PANEL_W - 18, 1, pulse);
        g.addHit(HIT_DRAG, cat.id(), x, y, PANEL_W, 22);
        g.addHit(HIT_CATEGORY, cat, x + 2, y + 2, 18, 18);
        chevron(g, x + 10, y + 11, 3, open ? accent : MUTED, open);
        categoryIcon(g, cat, x + 20, y + 5, 11, open ? accent : DIM);
        label(g, p.label, x + 35, y + 11, 56, 9, true, open ? WHITE : MUTED);
        center(g, p.count, x + 92, y + 11, 30, 8, false, MUTED);
        if (body <= 0) return;
        p.maxScroll = Math.max(0, (int) Math.ceil(p.height - viewport));
        p.step = Math.max(1, Math.min(16, (int) viewport - 26));
        if (open) {
            for (int i = 0; i < p.modules.size(); i++) {
                Module row = p.modules.get(i);
                if (row.visible && gui.reveal(row.module)) {
                    gui.scrollColumnBy(cat, (int) row.top - gui.scrollColumn(cat), p.maxScroll);
                }
            }
            gui.scrollColumnBy(cat, 0, p.maxScroll);
        }
        int scroll = gui.scrollColumn(cat);
        g.addHit(HIT_PANEL, p, x, y + 22, PANEL_W, body);
        if (body < 25) return;
        if (p.total == 0) center(g, tr("hud.no_modules"), x, top + 9, PANEL_W, 8, false, DIM);
        for (int i = 0; i < p.modules.size(); i++) {
            Module m = p.modules.get(i);
            if (!m.visible) continue;
            float ry = top + m.top - scroll;
            if (ry >= top && ry + 19 <= bottom + .01f) {
                moduleRow(m, x + 5, ry + 1, open, searching);
            }
            if (m.detailHeight <= 0) continue;
            ry += 19;
            float limit = Math.min(bottom, ry + m.detailHeight);
            boolean active = open && m.selected;
            if (ry >= top && ry + 18 <= limit) bindRow(m, x + 5, ry, active, listening && active);
            ry += 18;
            for (int j = 0; j < m.details.size(); j++) {
                Row r = m.details.get(j);
                if (!r.visible) continue;
                if (ry >= top && ry + r.height <= limit + .01f) setting(r, x + 5, ry, active);
                ry += r.height;
            }
        }
        scrollThumb(g, x + 121, top, body - 8, scroll, p.maxScroll);
        for (int i = 0; i < 5; i++) {
            if (scroll > 0) g.rect(x + 3, top + i, 118, 1, alpha(panel, 185 - i * 36));
            if (scroll < p.maxScroll) g.rect(x + 3, bottom - i - 1, 118, 1, alpha(panel, 185 - i * 36));
        }
    }

    private void moduleRow(Module row, float x, float y, boolean active, boolean searching) {
        AacModule m = row.module;
        boolean hot = active && over(x, y, 114, 16);
        boolean focus = searching && gui.focused() == m;
        boolean favorite = gui.preferences().favorite(m.id());
        float hover = row.hover.to(hot, now, 140, motion);
        if (hot || focus) {
            tip(row.conflict ? "gui.click.conflict" : "gui.click.module", row.description);
        }
        if (focus) g.roundRect(x - 1, y - 1, 116, 18, 3, accent);
        int base = row.selected ? SELECT : m.isEnabled() ? 0xFF18323C : 0xFF101828;
        g.roundRect(x, y, 114, 16, 2, mix(base, pressed ? HOT_EDGE : 0xFF2C4058, hover));
        if (row.selected) accentLine(g, x, y + 2, 2, 12, pulse);
        if (favorite) center(g, "*", x + 3, y + 9, 10, 10, true, 0xFFF7C56B);
        else dot(g, x + 8, y + 8, m.isEnabled() ? 2 : 1.5f, m.isEnabled() ? ACCENT_GREEN : DIM);
        if (m.isEnabled() && favorite) g.rect(x + 4, y + 13, 8, 1, ACCENT_GREEN);
        float right = x + 98;
        if (m.keybind() > 0) {
            float kw = Math.min(36, g.measureText(row.key, 8, true) + 6);
            badge(g, row.key, right - kw, y + 8, kw, 12, 8, CARD, row.conflict ? DANGER : MUTED);
            right -= kw + 2;
        }
        boolean match = !gui.query().isEmpty();
        label(g, row.label, x + 14, y + 8, right - x - 14, 8.5f, m.isEnabled() || row.selected || hot,
                match ? accent : mix(m.isEnabled() || row.selected ? WHITE : MUTED, WHITE, hover));
        if (match) g.rect(x + 14, y + 14, right - x - 14, 1, alpha(accent, 125));
        chevron(g, x + 107, y + 8, 2.2f, row.selected ? accent : DIM, row.selected);
        if (active) {
            g.addHit(HIT_MODULE, m, x, y, 99, 16);
            g.addHit(HIT_EXPAND, m, x + 99, y, 15, 16);
        }
    }

    private void bindRow(Module row, float x, float y, boolean active, boolean listening) {
        boolean conflict = row.conflict && !listening;
        if (over(x, y, 114, 17)) tip(conflict ? "gui.click.conflict" : "gui.click.bind", row.key);
        label(g, tr("gui.binding"), x + 5, y + 8, 39, 8, false, MUTED);
        float w = conflict ? 48 : 64;
        box(g, x + 46, y + 1, w, 14, 2, CARD, listening ? accent : conflict ? DANGER : LINE);
        center(g, listening ? tr("gui.click.listen") : row.key, x + 48, y + 8, w - 4, 8, true,
                listening ? accent : conflict ? DANGER : TEXT);
        if (active) g.addHit(HIT_KEYBIND, row.module, x, y, conflict ? 96 : 114, 17);
        if (conflict) {
            center(g, "x", x + 96, y + 8, 16, 9, true, DANGER);
            if (active) g.addHit(HIT_CLEAR, row.module, x + 96, y, 18, 17);
        }
    }

    private void setting(Row r, float x, float y, boolean active) {
        Setting s = r.setting;
        boolean disabled = !active || s.kind() == Setting.Kind.MODE && s.asModeName().isEmpty()
                || s.kind() == Setting.Kind.NUMBER && s.max() <= s.min();
        boolean hot = over(x, y, 114, r.height);
        float hover = r.hover.to(hot && !disabled, now, 140, motion);
        if (hover > 0) g.roundRect(x, y, 114, r.height - 1, 2, alpha(WHITE, Math.round(hover * (pressed ? 42 : 20))));
        int color = disabled ? DIM : TEXT;
        float cy = y + 8;
        int kind;
        String help;
        switch (s.kind()) {
            case BOOL:
                kind = HIT_BOOL;
                help = "gui.click.toggle";
                label(g, r.label, x + 6, cy, 80, 8, false, color);
                float on = r.toggle.to(s.asBool(), now, 160, motion);
                g.roundRect(x + 91, cy - 4.5f, 18, 9, 4.5f, mix(0xFF30425A, 0xFF1B5B63, on));
                dot(g, x + 95.5f + 9 * on, cy, 3.2f, mix(MUTED, accent, on));
                break;
            case MODE:
                kind = HIT_MODE;
                help = "gui.click.mode";
                label(g, r.label, x + 6, cy, 54, 8, false, color);
                box(g, x + 62, cy - 6.5f, 47, 13, 2, INPUT, LINE);
                center(g, disabled ? "-" : s.asModeName(), x + 63, cy, 36, 8, true, disabled ? DIM : accent);
                if (!disabled) chevron(g, x + 104, cy, 2, MUTED, true);
                break;
            case NUMBER:
                kind = HIT_NUMBER;
                help = "gui.click.number";
                label(g, r.label, x + 6, cy, 62, 8, false, color);
                center(g, r.value(), x + 70, cy, 40, 8, true, disabled ? DIM : accent);
                float track = x + 6, ty = y + 19;
                float f = disabled ? 0 : (float) ((s.asNumber() - s.min()) / (s.max() - s.min()));
                g.roundRect(track, ty - 1.5f, 102, 3, 1.5f, 0xFF64768F);
                if (f > 0) g.roundRect(track, ty - 1.5f, 102 * f, 3, 1.5f, accent);
                dot(g, track + 102 * f, ty, 3, disabled ? DIM : WHITE);
                if (g.dragging(s)) {
                    bubble = r.value();
                    bubbleY = y - 2;
                }
                if (!disabled) g.addHit(HIT_SLIDER, s, track, ty - 7, 102, 14);
                break;
            case KEY:
                kind = HIT_SETTING_KEY;
                help = "gui.click.bind";
                label(g, r.label, x + 6, cy, 44, 8, false, color);
                boolean listening = gui.isListeningSetting(s);
                box(g, x + 52, cy - 6, 57, 12, 2, INPUT, listening ? accent : LINE);
                center(g, listening ? tr("gui.click.listen") : r.value(), x + 54, cy, 53, 8, true,
                        listening ? accent : TEXT);
                break;
            case COLOR:
                kind = HIT_COLOR;
                help = "gui.click.color";
                label(g, r.label, x + 6, cy, 40, 8, false, color);
                box(g, x + 96, cy - 5, 14, 10, 2, s.asColor() | 0xFF000000, MUTED);
                label(g, r.value(), x + 48, cy, 46, 7.5f, false, MUTED);
                break;
            case TEXT:
                kind = HIT_TEXT;
                help = "gui.click.text";
                boolean editing = gui.isEditingText(s);
                label(g, r.label, x + 6, y + 6, 102, 8, false, MUTED);
                String text = editing ? r.editing(gui.textEditingBuffer()) : s.asText();
                box(g, x + 5, y + 12, 104, 12, 1, INPUT, editing ? accent : LINE);
                label(g, fit(g, text.isEmpty() ? "-" : text, 96, 8, false, editing), x + 9, y + 18, 96, 8, false, TEXT);
                break;
            default: return;
        }
        if (hot) tip(disabled ? "gui.click.disabled" : help, r.context());
        if (!disabled) g.addHit(kind, s, x, y, 114, kind == HIT_NUMBER ? 12 : r.height);
    }

    private void scrollThumb(Host host, float x, float y, float h, int first, int max) {
        if (max > 0 && h >= 14) host.rect(x, y + (h - 14) * first / max, 1, 14, accent);
    }

    private void toolbar(RootState state, boolean searching) {
        float x = compact ? 10 : gui.toolbarX(), y = compact ? 4 : gui.toolbarY();
        float w = compact ? 392 : ClickGuiState.TOOLBAR_WIDTH;
        float sy = y + 4;
        surface(x, y, w, TOOLBAR_H, PANEL_B);
        if (!compact) g.addHit(HIT_DRAG, ClickGuiState.TOOLBAR_ID, x, y, w, TOOLBAR_H);
        accentLine(g, x + 8, y + 1, w - 16, 1, pulse);
        logoMark(g, x + 6, y + 6, 14);
        label(g, "AAC", x + 24, y + 13, 22, 9, true, WHITE);
        float sx = x + 48;
        boolean hot = over(sx, sy, 86, 18);
        if (hot) tip("gui.click.search", null);
        box(g, sx, sy, 86, 18, 2, INPUT, searching ? accent : edge(0, hot));
        magnifier(g, sx + 5, sy + 5, 8, searching ? accent : MUTED);
        String q = gui.search();
        String shown = fit(g, q.isEmpty() ? tr("gui.search") : q, 62, 8, false, !q.isEmpty());
        label(g, shown, sx + 17, sy + 9, 62, 8, false, q.isEmpty() ? DIM : WHITE);
        if (searching && ((now / 500L) & 1L) == 0L) {
            g.rect(sx + 18 + (q.isEmpty() ? 0 : g.measureText(shown, 8, false)), sy + 5, 1, 8, accent);
        }
        g.addHit(HIT_SEARCH, null, sx, sy, 86, 18);
        chip(1, HIT_PROFILE, null, x + 138, sy, 74, state.activeProfile() == null
                ? tr("gui.profile.default") : state.activeProfile(), gui.isProfileMenuOpen(), "gui.profile");
        chip(2, HIT_LANG, null, x + 216, sy, 26, tr("gui.click.locale"), false, "gui.language");
        chip(3, HIT_HUDEDIT, null, x + 246, sy, 30, tr("gui.click.hud"), false, "gui.hud_editor");
        chip(4, HIT_MENUKEY, null, x + 280, sy, 30, gui.isMenuKeyListening() ? "..." : menuLabel,
                gui.isMenuKeyListening(), "gui.click.menu");
        chip(5, HIT_RESET, null, x + 314, sy, 18, tr("gui.click.reset"), false, "gui.click.layout");
        chip(6, HIT_THEME, null, x + 336, sy, 46, tr("gui.click.theme"), false, "gui.click.theme");
        if (compact) {
            chip(7, HIT_PAGE, null, x, y + 30, 60, gui.page() == 0 ? "1 / 2  >" : "<  2 / 2",
                    false, "gui.click.page");
            for (int i = 0; i < FILTERS.length; i++) {
                chip(8 + i, HIT_FILTER, FILTERS[i], x + 64 + i * 55, y + 30, 52,
                        filterName(FILTERS[i]), gui.filter() == FILTERS[i], "gui.click.filter");
            }
        } else {
            chip(7, HIT_FILTER, null, x + 386, sy, 48, filterName(gui.filter()),
                    gui.filter() != Filter.ALL, "gui.click.filter");
        }
    }

    private void chip(int index, int kind, Object payload, float x, float y, float w,
                      String label, boolean selected, String help) {
        boolean hot = over(x, y, w, 18);
        float t = chips[index].to(hot, now, 140, motion);
        box(g, x, y, w, 18, 2, mix(CARD, pressed ? HOT_EDGE : CARD_HOVER, t),
                selected ? accent : mix(LINE, HOT_EDGE, t));
        center(g, label, x + 2, y + 9 + (pressed && hot ? 1 : 0), w - 4, 8, true,
                selected ? accent : mix(TEXT, WHITE, t));
        g.addHit(kind, payload, x, y, w, 18);
        if (hot && help != null) tip(help, null);
    }

    private int edge(int i, boolean hot) {
        return mix(LINE, HOT_EDGE, chips[i].to(hot, now, 140, motion));
    }

    private static String filterName(Filter f) {
        switch (f) {
            case RECENT: return tr("gui.click.recent");
            case FAVORITES: return tr("gui.click.favorites");
            case ENABLED: return tr("gui.click.enabled");
            case BOUND: return tr("gui.click.bound");
            case PENDING: return tr("gui.click.pending");
            default: return tr("gui.category.all");
        }
    }

    private void scrollProfiles(int delta) { gui.scrollProfilesBy(delta, profileMax); }

    private void profileMenu(RootState state) {
        if (profiles == null) profiles = state.profiles() == null
                ? java.util.Collections.<String>emptyList() : state.profiles().list();
        int count = Math.min(8, profiles.size());
        profileMax = profiles.size() - count;
        int first = Math.min(gui.scrollProfiles(), profileMax);
        float w = 142, x = (compact ? 10 : gui.toolbarX()) + 138;
        float h = 74 + Math.max(18, count * 18);
        float y = Math.min(height - h - 5, (compact ? 4 : gui.toolbarY()) + TOOLBAR_H + 4);
        box(g, x, y, w, h, 3, INPUT, PANEL_B);
        g.addHit(HIT_PROFILE_MENU, profileScroll, x, y, w, h);
        scrollThumb(g, x + w - 3, y + 20, count * 18, first, profileMax);
        label(g, tr("gui.profile"), x + 10, y + 11, w - 20, 8, true, MUTED);
        float iy = y + 20;
        if (profiles.isEmpty()) {
            center(g, tr("gui.profile.default"), x, iy + 9, w, 8, false, MUTED);
            iy += 18;
        }
        for (int i = 0; i < count; i++) {
            String name = profiles.get(first + i);
            chip(14 + i, HIT_PROFILE, name, x + 5, iy, w - 10, name, name.equals(state.activeProfile()), null);
            iy += 18;
        }
        chip(22, HIT_PROFILE_NEW, null, x + 5, iy + 6, w - 10, tr("gui.profile.new"), false, null);
        label(g, tr("gui.click.menu_key"), x + 8, iy + 39, 64, 8, false, MUTED);
        chip(23, HIT_MENUKEY, Boolean.TRUE, x + 74, iy + 30, 62, menuLabel, false, null);
    }

    private boolean over(float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void tip(String key, String context) {
        hint = tr(key);
        detail = context;
    }

    private void footer() {
        float y = height - 16;
        if (!compact && gui.toolbarY() + TOOLBAR_H > y) y = 0;
        g.roundRect(3, y, width - 6, 16, 3, INPUT);
        float left = 9;
        if (detail != null) {
            left = label(g, detail, left, y + 8, width * .35f, 8, true, accent) + 10;
        }
        label(g, hint, left, y + 8, width - left - 8, 8, false, TEXT);
    }

    private void popup() {
        ClickGuiEditor e = gui.editor();
        float x = width / 2 - 108, y = height / 2 - 104;
        g.rect(0, 0, width, height, 0x77080C16);
        box(g, x, y, 216, 208, 5, INPUT, HOT_EDGE);
        g.addHit(HIT_POPUP, null, x, y, 216, 208);
        switch (e.popup()) {
            case COLOR: picker(e, x, y); break;
            case THEME: theme(x, y); break;
            case FILTER:
                label(g, tr("gui.click.filter"), x + 10, y + 13, 196, 9, true, TEXT);
                for (int i = 0; i < FILTERS.length; i++) {
                    chip(8 + i, HIT_FILTER, FILTERS[i], x + 10, y + 26 + 24 * i, 196,
                            filterName(FILTERS[i]), gui.filter() == FILTERS[i], null);
                }
                break;
            case NUMBER:
                label(g, tr("gui.click.exact"), x + 10, y + 28, 196, 10, true, TEXT);
                label(g, tr("gui.click.step"), x + 10, y + 58, 196, 8, false, MUTED);
                field(e, x + 10, y + 86, 196);
                break;
            default: return;
        }
        if (e.invalid()) label(g, tr("gui.click.invalid"), x + 10, y + 171, 196, 8, false, DANGER);
        boolean edit = e.popup() == Popup.COLOR || e.popup() == Popup.NUMBER;
        chip(24, HIT_CLOSE, null, x + 10, y + 181, edit ? 94 : 196, edit ? tr("gui.close") : tr("gui.done"), false, null);
        if (edit) chip(25, HIT_APPLY, null, x + 112, y + 181, 94, tr("gui.done"), true, null);
    }

    private void field(ClickGuiEditor e, float x, float y, float w) {
        box(g, x, y, w, 18, 2, CARD, e.invalid() ? DANGER : accent);
        String value = fit(g, e.buffer(), w - 14, 9, true, true);
        float end = label(g, value, x + 5, y + 9, w - 14, 9, true, TEXT);
        if ((now / 500 & 1) == 0) g.rect(end + 2, y + 4, 1, 10, accent);
    }

    private void picker(ClickGuiEditor e, float x, float y) {
        label(g, tr("gui.click.hex"), x + 10, y + 14, 196, 9, true, TEXT);
        float left = x + 10, top = y + 26;
        for (int i = 0; i < 64; i++) {
            float v = 1 - i / 63f;
            g.gradientRectH(left, top + i, 196, 1.1f, Color.HSBtoRGB(0, 0, v),
                    Color.HSBtoRGB(e.hue(), 1, v));
        }
        float cx = left + 196 * e.saturation(), cy = top + 64 * (1 - e.brightness());
        dot(g, cx, cy, 3.5f, WHITE);
        dot(g, cx, cy, 2, INPUT);
        g.addHit(HIT_CHANNEL, Channel.SV, left, top, 196, 64);
        for (int i = 0; i < 6; i++) {
            g.gradientRectH(left + i * 196 / 6f, y + 96, 196 / 6f + .1f, 10,
                    Color.HSBtoRGB(i / 6f, 1, 1), Color.HSBtoRGB((i + 1) / 6f, 1, 1));
        }
        dot(g, left + 196 * e.hue(), y + 101, 3, WHITE);
        g.addHit(HIT_CHANNEL, Channel.HUE, left, y + 95, 196, 12);
        g.rect(left, y + 112, 196, 10, MUTED);
        g.gradientRectH(left, y + 112, 196, 10, e.argb() & 0xFFFFFF, e.argb() | 0xFF000000);
        dot(g, left + 196 * (e.argb() >>> 24) / 255f, y + 117, 3, WHITE);
        g.addHit(HIT_CHANNEL, Channel.ALPHA, left, y + 111, 196, 12);
        field(e, left, y + 128, 98);
        g.rect(left + 102, y + 128, 94, 18, MUTED);
        g.rect(left + 102, y + 128, 94, 18, e.argb());
        label(g, tr("gui.click.recent"), left, y + 156, 48, 8, false, MUTED);
        ClickGuiPreferences prefs = gui.preferences();
        for (int i = 0; i < prefs.colorCount(); i++) {
            float sx = left + 52 + 24 * i;
            box(g, sx, y + 150, 20, 13, 2, prefs.color(i) | 0xFF000000, MUTED);
            g.addHit(HIT_RECENT_COLOR, i, sx, y + 150, 20, 13);
        }
    }

    private void theme(float x, float y) {
        ClickGuiPreferences p = gui.preferences();
        chip(26, HIT_ACCENT, null, x + 10, y + 10, 196, tr("gui.click.accent"), true, null);
        track(Channel.OPACITY, "gui.click.opacity", (p.opacity() - 70) / 30f, x, y + 41);
        track(Channel.BLUR, "gui.click.blur", p.blur() / 3f, x, y + 64);
        chip(27, HIT_SOUND, null, x + 10, y + 79, 196, tr(p.sound() ? "gui.click.sound_on" : "gui.click.sound_off"), p.sound(), null);
        track(Channel.VOLUME, "gui.click.volume", p.volume() / 100f, x, y + 110);
        chip(28, HIT_MOTION, null, x + 10, y + 125, 196,
                tr(p.motion() ? "gui.click.motion_on" : "gui.click.motion_off"), p.motion(), null);
        chip(29, HIT_DEFAULTS, null, x + 10, y + 151, 196, tr("gui.click.defaults"), false, null);
    }

    private void track(Channel c, String key, float fraction, float x, float y) {
        label(g, tr(key), x + 10, y, 84, 8, false, TEXT);
        g.rect(x + 100, y - 2, 100, 4, HOT_EDGE);
        g.rect(x + 100, y - 2, fraction * 100, 4, accent);
        dot(g, x + 100 + fraction * 100, y, 4, WHITE);
        g.addHit(HIT_CHANNEL, c, x + 100, y - 8, 100, 16);
    }

    private void logoMark(Host g, float x, float y, float size) {
        g.roundRect(x, y, size, size, 3f, 0xFF26344C);
        g.roundRect(x + 1f, y + 1f, size - 2f, size - 2f, 2f, 0xFF0B1020);
        float cx = x + size / 2f;
        stroke(g, x + 4f, y + size - 4f, cx, y + 4f, 1.8f, ACCENT_GREEN, accent);
        stroke(g, cx, y + 4f, x + size - 4f, y + size - 4f, 1.8f, accent, ACCENT_VIOLET);
        float dy = 1.1f;
        float diamondY = y + size * .43f;
        stroke(g, cx, diamondY - dy, cx + dy, diamondY, .9f, accent, ACCENT_VIOLET);
        stroke(g, cx + dy, diamondY, cx, diamondY + dy, .9f, ACCENT_VIOLET, accent);
        stroke(g, cx, diamondY + dy, cx - dy, diamondY, .9f, accent, ACCENT_VIOLET);
        stroke(g, cx - dy, diamondY, cx, diamondY - dy, .9f, ACCENT_VIOLET, accent);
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

    // Draw only the four edges behind the translucent surface.
    private void surface(float x, float y, float w, float h, int edge) {
        g.roundRect(x, y, w, h, 3, panel);
        g.rect(x + 2, y, w - 4, 1, edge);
        g.rect(x + 2, y + h - 1, w - 4, 1, edge);
        g.rect(x, y + 2, 1, h - 4, edge);
        g.rect(x + w - 1, y + 2, 1, h - 4, edge);
    }

    private static void box(Host g, float x, float y, float w, float h, float r, int fill, int edge) {
        g.roundRect(x + 1f, y + 1f, w, h, r, 0x44000000);
        g.roundRect(x, y, w, h, r, edge);
        g.roundRect(x + 1f, y + 1f, w - 2f, h - 2f, Math.max(0f, r - 1f), fill);
    }

    private void accentLine(Host g, float x, float y, float w, float h, float pulse) {
        if (w <= 0 || h <= 0) return;
        float first = w * .52f;
        g.gradientRectH(x, y, first, h, ACCENT_GREEN, accent);
        g.gradientRectH(x + first, y, w - first, h, accent, ACCENT_VIOLET);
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

    private void badge(Host g, String text, float x, float cy, float w, float h, float size, int bg, int color) {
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

    private float label(Host g, String s, float x, float cy, float max, float size, boolean bold, int c) {
        String text = fit(g, s, max, size, bold, false);
        if (text.isEmpty()) return x;
        g.textSmooth(text, x, cy - .5f * size, size, bold, c);
        return x + g.measureText(text, size, bold);
    }

    private void center(Host g, String s, float x, float cy, float w, float size, boolean bold, int c) {
        String text = fit(g, s, w, size, bold, false);
        if (!text.isEmpty()) {
            g.textSmooth(text, x + (w - g.measureText(text, size, bold)) / 2f, cy - .5f * size, size, bold, c);
        }
    }

    private String fit(Host host, String s, float w, float size, boolean bold, boolean tail) {
        return textFit.fit(s, w, size, bold, tail);
    }

    private static String tr(String key) { return I18n.get().tr(key, NO_ARGS); }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int gr = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (gr << 8) | bl;
    }
}
