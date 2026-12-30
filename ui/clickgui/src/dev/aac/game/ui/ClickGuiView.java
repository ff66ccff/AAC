package dev.aac.game.ui;

import dev.aac.core.RootState;
import dev.aac.core.i18n.I18n;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.KeyNames;
import dev.aac.core.state.Setting;
import dev.aac.core.ui.ClickGuiState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * Premium dark in-world ClickGUI: a fixed dark sidebar with category toggles, profile menu,
 * search and client controls, plus per-category module columns and a floating settings panel.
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
    /** Panel background blocks hits below it and routes the wheel to its own viewport. */
    public static final int HIT_PANEL = 17;

    public interface Host {
        void setTransform(float tx, float ty, float scale);
        void rect(float x, float y, float w, float h, int argb);
        void roundRect(float x, float y, float w, float h, float radius, int argb);
        void gradientRectH(float x, float y, float w, float h, int left, int right);
        void textSmooth(String s, float x, float y, float size, boolean bold, int color);
        float measureText(String s, float size, boolean bold);
        void addHit(int kind, Object payload, float x, float y, float w, float h);
    }

    public void render(Host host, ClickGuiState gui, boolean listeningBind, boolean searching, int w, int h, long now) {
        if (w <= 0 || h <= 0) return;

        float scale = Math.min(2f, Math.min((w - 8f) / CANVAS_W, (h - 8f) / CANVAS_H));
        if (scale <= 0.01f) return;
        host.setTransform(0, 0, 1);
        host.rect(0, 0, w, h, 0x66050709);
        host.setTransform((w - CANVAS_W * scale) / 2f, (h - CANVAS_H * scale) / 2f, scale);
        try {
            RootState state = RootState.get();
            List<AacModule> all = state.modules().all();
            String query = gui.search() == null ? "" : gui.search().trim().toLowerCase(Locale.ROOT);
            float pulse = motionPulse(now);
            boolean caretVisible = ((now / 500L) & 1L) == 0L;
            gFrame(host, pulse);
            sidebar(host, state, gui, searching, pulse, caretVisible);
            columns(host, gui, all, query, pulse);
            AacModule selected = selectedModule(gui, all);
            if (selected != null) settingsPanel(host, gui, selected, listeningBind, pulse);
            if (gui.isProfileMenuOpen()) profileMenu(host, state, gui, pulse);
        } finally {
            host.setTransform(0, 0, 1);
        }
    }

    private static final float CANVAS_W = 820f;
    private static final float CANVAS_H = 470f;
    private static final float SIDEBAR_X = 8f;
    private static final float SIDEBAR_Y = 8f;
    private static final float SIDEBAR_W = 108f;
    private static final float SIDEBAR_H = 454f;
    private static final float COL_X = 122f;
    private static final float COL_Y = 8f;
    private static final float COL_W = 108f;
    private static final float COL_GAP = 6f;
    private static final float SET_W = 244f;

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

    private static void sidebar(Host g, RootState state, ClickGuiState gui, boolean searching, float pulse,
                                boolean caretVisible) {
        float x = SIDEBAR_X, y = SIDEBAR_Y, w = SIDEBAR_W, h = SIDEBAR_H;
        box(g, x, y, w, h, 3, PANEL, PANEL_B);
        // Brand block.
        logoMark(g, x + 10, y + 9, 18);
        label(g, "AAC", x + 34, y + 15, 50, 15, true, WHITE);
        label(g, "Aether Assist", x + 34, y + 27, 68, 6.5f, false, MUTED);
        accentLine(g, x + 8, y + 35, w - 16, 1, pulse);

        // Search box.
        float searchY = y + 40, searchH = 20;
        box(g, x + 8, searchY, w - 16, searchH, 2, INPUT, searching ? ACCENT : LINE);
        magnifier(g, x + 14, searchY + 6, 8, searching ? ACCENT : MUTED);
        String q = gui.search() == null ? "" : gui.search();
        String shown = q.isEmpty() ? tr("gui.search", "Search...") : q;
        String fit = fit(g, shown, w - 40, 8, false, !q.isEmpty());
        label(g, fit, x + 27, searchY + searchH / 2, w - 36, 8, false,
                q.isEmpty() ? DIM : (searching ? WHITE : TEXT));
        if (searching && caretVisible) {
            g.rect(x + 27 + Math.min(g.measureText(fit, 8, false), w - 40) + 1, searchY + 6, 1, 8, ACCENT);
        }
        g.addHit(HIT_SEARCH, null, x + 8, searchY, w - 16, searchH);

        // Categories.
        float cy = y + 70;
        label(g, tr("gui.categories", "Categories").toUpperCase(Locale.ROOT), x + 12, cy, w - 20, 6.5f, true, DIM);
        cy += 8;
        List<Category> cats = Category.ordered();
        for (int i = 0; i < cats.size(); i++) {
            Category cat = cats.get(i);
            boolean open = gui.isCategoryOpen(cat);
            float ry = cy + i * 20;
            float rh = 19;
            if (open) {
                g.roundRect(x + 5, ry, w - 10, rh, 2, alpha(ACCENT, 22 + Math.round(12 * pulse)));
                accentLine(g, x + 5, ry + 3, 2, rh - 6, pulse);
            }
            categoryIcon(g, cat, x + 13, ry + 3.5f, 12, open ? ACCENT : DIM);
            label(g, I18n.get().tr(cat.labelKey()), x + 31, ry + rh / 2, w - 44, 8.5f, open, open ? WHITE : MUTED);
            int count = 0;
            for (AacModule m : RootState.get().modules().all()) {
                if (m.category() == cat && m.isEnabled()) count++;
            }
            if (count > 0) {
                String cs = String.valueOf(count);
                float cw = Math.max(11, g.measureText(cs, 6.5f, true) + 5);
                badge(g, cs, x + w - cw - 8, ry + rh / 2, cw, 11, 6.5f,
                        open ? ACCENT_DIM : CARD, open ? ACCENT : MUTED);
            }
            g.addHit(HIT_CATEGORY, cat, x + 5, ry, w - 10, rh);
        }

        // Bottom controls.
        float by = y + h - 10;
        float menuY = by - 18;
        menuKeyBox(g, gui, x + 8, menuY, w - 16, 17);

        float actionY = menuY - 24;
        float half = (w - 16 - 4) / 2f;
        box(g, x + 8, actionY, half, 18, 2, CARD, LINE);
        center(g, tr("gui.hud_editor", "HUD"), x + 8, actionY + 9, half, 7.5f, true, TEXT);
        g.addHit(HIT_HUDEDIT, null, x + 8, actionY, half, 18);
        box(g, x + 8 + half + 4, actionY, half, 18, 2, CARD, LINE);
        center(g, languageCode(), x + 8 + half + 4, actionY + 9, half, 7.5f, true, TEXT);
        g.addHit(HIT_LANG, null, x + 8 + half + 4, actionY, half, 18);

        float profileY = actionY - 24;
        String profile = state.activeProfile() == null ? "default" : state.activeProfile();
        label(g, tr("gui.profile", "Profile").toUpperCase(Locale.ROOT), x + 12, profileY - 10, w - 20, 6.5f, true, DIM);
        box(g, x + 8, profileY, w - 16, 20, 2, INPUT, gui.isProfileMenuOpen() ? mix(ACCENT, WHITE, .08f * pulse) : LINE);
        dot(g, x + 17, profileY + 10, 2.4f, ACCENT_GREEN);
        label(g, fit(g, profile, w - 48, 8.5f, false, false), x + 24, profileY + 10, w - 48, 8.5f, true, WHITE);
        chevron(g, x + w - 17, profileY + 10, 3, MUTED);
        g.addHit(HIT_PROFILE, null, x + 8, profileY, w - 16, 20);
    }

    private static void columns(Host g, ClickGuiState gui, List<AacModule> all, String query, float pulse) {
        float x = COL_X;
        float bottom = COL_Y + 454;
        for (Category cat : Category.ordered()) {
            List<AacModule> mods = new ArrayList<AacModule>();
            for (AacModule m : all) {
                if (m.category() != cat) continue;
                if (!query.isEmpty()) {
                    String name = I18n.get().tr(m.nameKey()).toLowerCase(Locale.ROOT);
                    if (!name.contains(query) && !m.id().toLowerCase(Locale.ROOT).contains(query)) continue;
                }
                mods.add(m);
            }
            if (!gui.isCategoryOpen(cat)) continue;
            if (!query.isEmpty() && mods.isEmpty()) continue;
            if (x + COL_W > CANVAS_W - 8) break;

            int capacity = (int) ((bottom - COL_Y - 30) / 16);
            int max = Math.max(0, mods.size() - capacity);
            int first = Math.min(gui.scrollColumn(cat), max);
            float panelH = Math.min(bottom - COL_Y, 34 + Math.max(2, mods.size()) * 16);
            box(g, x, COL_Y, COL_W, panelH, 3, PANEL, PANEL_B);
            g.addHit(HIT_PANEL, (IntConsumer) delta -> gui.scrollColumnBy(cat, delta, max),
                    x, COL_Y, COL_W, panelH);
            scrollThumb(g, x + COL_W - 2, COL_Y + 29, panelH - 34, first, max);
            g.rect(x + 1, COL_Y + 1, COL_W - 2, 25, HEADER);
            accentLine(g, x + 8, COL_Y + 1, COL_W - 16, 1, pulse);
            g.rect(x + 1, COL_Y + 26, COL_W - 2, 1, LINE);
            categoryIcon(g, cat, x + 8, COL_Y + 7, 11, ACCENT);
            label(g, I18n.get().tr(cat.labelKey()), x + 23, COL_Y + 13, COL_W - 52, 8.5f, true, WHITE);
            int enabled = 0;
            for (AacModule m : mods) if (m.isEnabled()) enabled++;
            label(g, enabled + "/" + mods.size(), x + COL_W - 29, COL_Y + 13, 22, 6.5f, false, MUTED);

            if (mods.isEmpty()) {
                center(g, tr("hud.no_modules", "No matches"), x, COL_Y + 45, COL_W, 7.5f, false, DIM);
            }
            for (int i = first; i < Math.min(first + capacity, mods.size()); i++) {
                AacModule m = mods.get(i);
                float ry = COL_Y + 29 + (i - first) * 16;
                boolean on = m.isEnabled();
                boolean selected = m.id().equals(gui.selectedModuleId());
                if (selected) {
                    g.roundRect(x + 3, ry, COL_W - 6, 15, 2, SELECT);
                    accentLine(g, x + 3, ry + 3, 2, 9, pulse);
                } else if (on) {
                    g.roundRect(x + 4, ry + 1, COL_W - 8, 13, 2, alpha(ACCENT_GREEN, 14 + Math.round(8 * pulse)));
                }
                if (on) dot(g, x + 10, ry + 7.5f, 1.7f, ACCENT_GREEN);
                else dot(g, x + 10, ry + 7.5f, 1.4f, 0xFF4D6078);
                String name = I18n.get().tr(m.nameKey());
                float right = x + COL_W - 13;
                if (m.keybind() != -1) {
                    String key = KeyNames.name(m.keybind());
                    float kw = Math.min(28, g.measureText(key, 6, true) + 5);
                    badge(g, key, right - kw, ry + 7.5f, kw, 10, 6, CARD, MUTED);
                    right -= kw + 3;
                }
                label(g, name, x + 17, ry + 7.5f, right - x - 17, 8.2f, on || selected, on ? WHITE : MUTED);
                chevron(g, x + COL_W - 8, ry + 7.5f, 2.2f, selected ? ACCENT : DIM);
                g.addHit(HIT_MODULE, m, x + 3, ry, COL_W - 19, 15);
                g.addHit(HIT_EXPAND, m, x + COL_W - 16, ry, 13, 15);
            }
            x += COL_W + COL_GAP;
        }
    }

    private static void settingsPanel(Host g, ClickGuiState gui, AacModule m, boolean listeningBind, float pulse) {
        List<Setting> settings = new ArrayList<Setting>();
        for (Setting s : m.settings()) if (s.isVisible()) settings.add(s);
        float width = SET_W, x = CANVAS_W - 8 - width, y = COL_Y;
        float rows = 0;
        for (Setting s : settings) rows += rowHeight(s);
        float headerH = 52;
        float maxRows = 454 - headerH - 10;
        float panelH = Math.min(454, headerH + Math.max(40, rows) + 10);
        int lastPage = settings.size();
        float remaining = maxRows;
        while (lastPage > 0 && rowHeight(settings.get(lastPage - 1)) <= remaining) {
            remaining -= rowHeight(settings.get(--lastPage));
        }
        final int max = lastPage;
        // A visibility condition may have shortened the list since the last frame.
        gui.scrollSettingsBy(0, max);
        int first = gui.scrollSettings();

        // Shadow and panel.
        g.roundRect(x - 2, y - 2, width + 4, panelH + 4, 4, 0x70000000);
        box(g, x, y, width, panelH, 3, PANEL, PANEL_B);
        g.addHit(HIT_PANEL, (IntConsumer) delta -> gui.scrollSettingsBy(delta, max), x, y, width, panelH);
        scrollThumb(g, x + width - 3, y + headerH, maxRows, first, max);
        g.rect(x + 1, y + 1, width - 2, 31, HEADER);
        accentLine(g, x + 10, y + 1, width - 20, 1, pulse);
        g.rect(x + 1, y + 32, width - 2, 1, LINE);

        label(g, I18n.get().tr(m.category().labelKey()).toUpperCase(Locale.ROOT),
                x + 12, y + 10, width - 70, 6.5f, true, ACCENT);
        label(g, I18n.get().tr(m.nameKey()), x + 12, y + 22, width - 72, 11.5f, true, WHITE);
        boolean on = m.isEnabled();
        float tw = 26, th = 12;
        float tx = x + width - tw - 12, ty = y + 16;
        g.roundRect(tx, ty, tw, th, th / 2, on ? ACCENT_DIM : 0xFF30425A);
        dot(g, on ? tx + tw - th / 2 : tx + th / 2, ty + th / 2, th * .36f, on ? ACCENT : MUTED);
        g.addHit(HIT_MODULE, m, tx - 2, ty - 2, tw + 4, th + 4);
        // Close button.
        label(g, "x", x + width - 11, y + 8, 8, 8, true, DIM);
        g.addHit(HIT_EXPAND, null, x + width - 17, y + 2, 15, 14);

        // Key binding row.
        float ky = y + 40;
        label(g, tr("gui.binding", "Key Binding"), x + 12, ky, width - 90, 8, false, MUTED);
        String keyText = listeningBind ? tr("gui.binding.press_key", "Press key...")
                : (m.keybind() == -1 ? tr("gui.binding.none", "None") : KeyNames.name(m.keybind()));
        float kw = Math.min(90, g.measureText(keyText, 8, true) + 14);
        box(g, x + width - kw - 10, ky - 8, kw, 16, 2, listeningBind ? 0xFF183A43 : CARD,
                listeningBind ? ACCENT : LINE);
        center(g, keyText, x + width - kw - 10, ky, kw, 8, true, listeningBind ? ACCENT : TEXT);
        g.addHit(HIT_KEYBIND, m, x + width - kw - 10, ky - 8, kw, 16);
        g.rect(x + 10, y + 50, width - 20, 1, LINE);

        if (settings.isEmpty()) {
            center(g, tr("gui.no_settings", "No settings"), x, y + 82, width, 8, false, DIM);
            return;
        }
        float sy = y + headerH;
        for (int i = first; i < settings.size(); i++) {
            Setting s = settings.get(i);
            float rh = rowHeight(s);
            if (sy + rh > y + headerH + maxRows) break;
        settingRow(g, gui, s, x + 6, sy, width - 12, rh);
            if (i + 1 < settings.size()) g.rect(x + 8, sy + rh - 1, width - 16, 1, LINE);
            sy += rh;
        }
    }

    private static void scrollThumb(Host g, float x, float y, float height, int first, int max) {
        if (max > 0) g.rect(x, y + (height - 16) * first / max, 1, 16, ACCENT);
    }

    private static float rowHeight(Setting s) {
        switch (s.kind()) {
            case NUMBER: return 23f;
            case TEXT: return 25f;
            default: return 19f;
        }
    }

    private static void settingRow(Host g, ClickGuiState gui, Setting s, float x, float y, float w, float h) {
        float cy = y + h / 2f;
        String name = tr(s.labelKey(), s.id());
        float labelW = w - 88;
        switch (s.kind()) {
            case BOOL: {
                label(g, name, x + 6, cy, labelW + 20, 8.3f, false, TEXT);
                float tw = 22, th = 10;
                float tx = x + w - tw - 6, ty = cy - th / 2;
                boolean on = s.asBool();
        g.roundRect(tx, ty, tw, th, th / 2, on ? ACCENT_DIM : 0xFF30425A);
                dot(g, on ? tx + tw - th / 2 : tx + th / 2, cy, th * .36f, on ? ACCENT : MUTED);
                g.addHit(HIT_BOOL, s, x, y, w, h);
                break;
            }
            case MODE: {
                label(g, name, x + 6, cy, labelW, 8.3f, false, TEXT);
                String value = s.asModeName();
                if (value == null || value.isEmpty()) value = "-";
                float mw = Math.min(86, Math.max(48, w * .45f));
                box(g, x + w - mw - 6, cy - 7, mw, 14, 2, INPUT, LINE);
                center(g, fit(g, value, mw - 16, 7.5f, true, false), x + w - mw - 6, cy, mw - 12, 7.5f, true, ACCENT);
                chevron(g, x + w - 12, cy, 2.2f, MUTED);
                g.addHit(HIT_MODE, s, x, y, w, h);
                break;
            }
            case NUMBER: {
                String value = formatNumber(s.asNumber());
                label(g, name, x + 6, y + 7, labelW, 8, false, TEXT);
                float vw = Math.min(48, g.measureText(value, 7.5f, true) + 4);
                label(g, value, x + w - vw - 6, y + 7, vw, 7.5f, true, ACCENT);
                float tx = x + 6, tw = w - 12, ty = y + h - 6;
                double frac = s.max() > s.min() ? (s.asNumber() - s.min()) / (s.max() - s.min()) : 0;
                frac = Math.max(0, Math.min(1, frac));
                g.roundRect(tx, ty - 1.5f, tw, 3, 1.5f, 0xFF3B3E48);
                if (frac > 0.01) g.roundRect(tx, ty - 1.5f, (float) (tw * frac), 3, 1.5f, ACCENT);
                dot(g, tx + (float) (tw * frac), ty, 3.2f, WHITE);
                g.addHit(HIT_SLIDER, s, tx - 4, ty - 6, tw + 8, 12);
                break;
            }
            case KEY: {
                label(g, name, x + 6, cy, labelW, 8.3f, false, TEXT);
                boolean listening = gui.isListeningSetting(s);
                String key = listening ? tr("gui.binding.press_key", "Press key...") : KeyNames.name(s.asKey());
                float kw = Math.min(86, g.measureText(key, 7.5f, true) + 12);
                box(g, x + w - kw - 6, cy - 7, kw, 14, 2, listening ? 0xFF183A43 : INPUT,
                        listening ? ACCENT : LINE);
                center(g, fit(g, key, kw - 8, 7.5f, true, false), x + w - kw - 6, cy, kw, 7.5f, true,
                        listening ? ACCENT : TEXT);
                g.addHit(HIT_SETTING_KEY, s, x, y, w, h);
                break;
            }
            case COLOR: {
                label(g, name, x + 6, cy, labelW - 34, 8.3f, false, TEXT);
                int rgb = s.asColor() & 0xFFFFFF;
                float sw = 20, sh = 12, sx = x + w - sw - 6;
                box(g, sx, cy - sh / 2, sw, sh, 2, rgb | 0xFF000000, 0xFF7C818C);
                String hex = "#" + Integer.toHexString(0x1000000 | rgb).substring(1).toUpperCase(Locale.ROOT);
                label(g, hex, sx - 40, cy, 38, 6.5f, true, MUTED);
                g.addHit(HIT_COLOR, s, x, y, w, h);
                break;
            }
            case TEXT: {
                boolean editing = gui.isEditingText(s);
                label(g, name, x + 6, y + 7, w - 12, 7.5f, false, MUTED);
                String text = editing ? gui.textEditingBuffer() : s.asText();
                if (text == null) text = "";
                String shown = editing ? text + "|" : text;
                if (shown.isEmpty()) shown = "-";
                box(g, x + 5, y + 13, w - 10, 10, 1, INPUT, editing ? ACCENT : LINE);
                boolean tail = editing;
                label(g, fit(g, shown, w - 18, 7, false, tail), x + 9, y + 18, w - 18, 7, false,
                        editing ? WHITE : (s.asText() == null || s.asText().isEmpty() ? DIM : TEXT));
                g.addHit(HIT_TEXT, s, x, y, w, h);
                break;
            }
            default:
                break;
        }
    }

    private static void profileMenu(Host g, RootState state, ClickGuiState gui, float pulse) {
        List<String> names = state.profiles() == null ? new ArrayList<String>() : new ArrayList<String>(state.profiles().list());
        int count = Math.min(15, names.size());
        int max = names.size() - count;
        int first = Math.min(gui.scrollProfiles(), max);
        float x = SIDEBAR_X;
        float w = 150;
        float h = 54 + count * 20;
        float y = SIDEBAR_Y + SIDEBAR_H - 80 - h;
        g.roundRect(x - 1, y - 1, w + 2, h + 2, 3, 0x90000000);
        box(g, x, y, w, h, 3, INPUT, PANEL_B);
        g.addHit(HIT_PANEL, (IntConsumer) delta -> gui.scrollProfilesBy(delta, max), x, y, w, h);
        scrollThumb(g, x + w - 3, y + 24, count * 20, first, max);
        label(g, tr("gui.profile", "Profile").toUpperCase(Locale.ROOT), x + 10, y + 12, w - 20, 6.5f, true, DIM);
        float iy = y + 24;
        for (String name : names.subList(first, first + count)) {
            boolean active = name.equals(state.activeProfile());
            if (active) {
                g.roundRect(x + 5, iy, w - 10, 18, 2, SELECT);
                accentLine(g, x + 5, iy + 4, 2, 10, pulse);
            }
            dot(g, x + 14, iy + 9, 2.2f, active ? ACCENT_GREEN : DIM);
            label(g, fit(g, name, w - 36, 8.5f, active, false), x + 22, iy + 9, w - 32, 8.5f, active,
                    active ? WHITE : TEXT);
            g.addHit(HIT_PROFILE, name, x + 5, iy, w - 10, 18);
            iy += 20;
        }
        g.rect(x + 8, iy, w - 16, 1, LINE);
        iy += 5;
        label(g, "+ " + tr("gui.profile.new", "New Profile"), x + 10, iy + 8, w - 20, 8, true, ACCENT);
        g.addHit(HIT_PROFILE_NEW, null, x + 5, iy, w - 10, 18);
    }

    private static void menuKeyBox(Host g, ClickGuiState gui, float x, float y, float w, float h) {
        boolean listening = gui.isMenuKeyListening();
        box(g, x, y, w, h, 2, listening ? 0xFF183A43 : PANEL, listening ? ACCENT : LINE);
        String text = listening ? tr("gui.binding.press_key", "Press key...")
                : "MENU: " + KeyNames.menuName(RootState.get().menuKey());
        center(g, fit(g, text, w - 8, 7.5f, true, false), x, y + h / 2, w, 7.5f, true,
                listening ? ACCENT : MUTED);
        g.addHit(HIT_MENUKEY, null, x, y, w, h);
    }

    private static void logoMark(Host g, float x, float y, float size) {
        g.roundRect(x, y, size, size, 4, 0xFF26344C);
        g.roundRect(x + 1, y + 1, size - 2, size - 2, 3, 0xFF0B1020);
        float cx = x + size / 2;
        stroke(g, x + 5, y + size - 5, cx, y + 5, 2.2f, ACCENT_GREEN, ACCENT);
        stroke(g, cx, y + 5, x + size - 5, y + size - 5, 2.2f, ACCENT, ACCENT_VIOLET);
        stroke(g, x + 7, y + size - 8, x + size - 7, y + size - 8, 1.8f, ACCENT_GREEN, ACCENT_VIOLET);
        float dy = 1.4f;
        float diamondY = y + size * .43f;
        stroke(g, cx, diamondY - dy, cx + dy, diamondY, 1.1f, ACCENT, ACCENT_VIOLET);
        stroke(g, cx + dy, diamondY, cx, diamondY + dy, 1.1f, ACCENT_VIOLET, ACCENT);
        stroke(g, cx, diamondY + dy, cx - dy, diamondY, 1.1f, ACCENT, ACCENT_VIOLET);
        stroke(g, cx - dy, diamondY, cx, diamondY - dy, 1.1f, ACCENT_VIOLET, ACCENT);
    }

    private static void categoryIcon(Host g, Category cat, float x, float y, float s, int c) {
        float cx = x + s / 2, cy = y + s / 2;
        switch (cat) {
            case COMBAT:
                dot(g, cx, cy, s * .34f, c);
                dot(g, cx, cy, s * .18f, INPUT);
                break;
            case MOVEMENT:
                chevron(g, x + 1, cy, s * .28f, c);
                chevron(g, x + s * .45f, cy, s * .28f, c);
                break;
            case RENDER:
                dot(g, cx, cy, s * .38f, c);
                dot(g, cx, cy, s * .2f, INPUT);
                break;
            case WORLD:
                dot(g, cx, cy, s * .4f, c);
                g.rect(x + cx - x - s * .06f, y, s * .12f, s, INPUT);
                g.rect(x, cy - s * .06f, s, s * .12f, INPUT);
                break;
            case INVENTORY:
                box(g, x + 1, y + 1, s - 2, s - 2, 1, INPUT, c);
                g.rect(x + 2, y + s * .45f, s - 4, 1.1f, c);
                break;
            case HUD:
            default:
                box(g, x, y + s * .15f, s, s * .7f, 1, INPUT, c);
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

    private static void box(Host g, float x, float y, float w, float h, float r, int fill, int edge) {
        g.roundRect(x + 1, y + 1, w, h, r, 0x44000000);
        g.roundRect(x, y, w, h, r, edge);
        g.roundRect(x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), fill);
    }

    private static void gFrame(Host g, float pulse) {
        g.roundRect(2, 2, CANVAS_W - 4, CANVAS_H - 4, 8, 0xB90B1020);
        g.roundRect(2, 2, CANVAS_W - 4, CANVAS_H - 4, 8, 0xFF26344C);
        g.roundRect(3, 3, CANVAS_W - 6, CANVAS_H - 6, 7, 0xB90F1727);
        accentLine(g, 18, 3, CANVAS_W - 36, 1, pulse);
    }

    private static void accentLine(Host g, float x, float y, float w, float h, float pulse) {
        if (w <= 0 || h <= 0) return;
        float first = w * .48f;
        g.gradientRectH(x, y, first, h, ACCENT_GREEN, ACCENT);
        g.gradientRectH(x + first, y, w - first, h, ACCENT, ACCENT_VIOLET);
        if (w > 4 && pulse > .05f) {
            float highlight = x + w * (.08f + .84f * pulse);
            g.rect(highlight, y, Math.max(1, w * .05f), h, alpha(WHITE, 16));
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
        g.roundRect(x, cy - h / 2, w, h, 2, bg);
        center(g, text, x + 1, cy, w - 2, size, true, color);
    }

    private static void dot(Host g, float x, float y, float r, int c) {
        g.roundRect(x - r, y - r, 2 * r, 2 * r, r, c);
    }

    private static void chevron(Host g, float x, float y, float r, int c) {
        float t = Math.max(1.1f, r * .35f);
        stroke(g, x - r, y - r, x, y, t, c, c);
        stroke(g, x, y, x - r, y + r, t, c, c);
    }

    private static void stroke(Host g, float x, float y, float x2, float y2, float t, int a, int b) {
        int steps = Math.max(1, (int) Math.ceil(Math.max(Math.abs(x2 - x), Math.abs(y2 - y)) * 1.5f));
        for (int i = 0; i <= steps; i++) {
            float f = i / (float) steps;
            g.rect(x + f * (x2 - x) - t / 2, y + f * (y2 - y) - t / 2, t, t, mix(a, b, f));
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
            g.textSmooth(text, x + (w - g.measureText(text, size, bold)) / 2, cy - .5f * size, size, bold, c);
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
