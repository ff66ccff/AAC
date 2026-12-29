package dev.aac.game.ui;

import dev.aac.core.i18n.I18n;
import dev.aac.core.RootState;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.KeyNames;
import dev.aac.core.state.Setting;
import dev.aac.core.ui.ClickGuiState;

import java.util.List;
import java.util.Locale;

/**
 * In-game overlay menu view: dark zinc/shadcn-style panel rendered onto a virtual 620x400
 * canvas scaled uniformly to the active GUI resolution. All drawing goes through {@link Host}
 * so this file has no LWJGL or reflection dependency and can be restyled independently.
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

    // Palette tokens (ARGB) shared with the HUD/overlay theme.
    private static final int GUI_BG = 0xF50B0D12;
    private static final int GUI_SIDEBAR = 0xFF0F1115;
    private static final int GUI_CARD = 0xFF18181B;
    private static final int GUI_CARD_HOVER = 0xFF1F2430;
    private static final int GUI_BORDER = 0xFF27272A;
    private static final int GUI_INPUT = 0xFF111318;
    private static final int GUI_TEXT = 0xFFFAFAFA;
    private static final int GUI_MUTED = 0xFFA1A1AA;
    private static final int GUI_ACCENT = 0xFF8B5CF6;
    private static final int GUI_ACCENT2 = 0xFF6366F1;
    private static final int GUI_ON = 0xFF22C55E;
    private static final int GUI_OFF = 0xFF52525B;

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
        RootState state = RootState.get();
        host.setTransform(0f, 0f, 1f);
        host.rect(0, 0, w, h, 0x80000000);
        float k = Math.min((w - 12f) / 620f, (h - 12f) / 400f);
        if (k < 0.42f) k = 0.42f;
        if (k > 1.38f) k = 1.38f;
        float ox = (w - 620f * k) / 2f;
        float oy = (h - 400f * k) / 2f;
        host.setTransform(ox, oy, k);
        try {
            // Virtual design canvas: 620x400, uniformly scaled to fit the current GUI resolution.
            host.roundRect(-4, -4, 628, 408, 18f, 0x33000000);
            card(host, 0, 0, 620, 400, 14f, GUI_BG, GUI_BORDER);
            host.gradientRectH(16, 1, 588, 2f, GUI_ACCENT, GUI_ACCENT2);

            // Header: brand, search, utility chips.
            int chipY = 12;
            int chipH = 22;
            host.roundRect(14, chipY, 24, 24, 7f, GUI_ACCENT);
            host.gradientRectH(14, chipY, 24, 24, GUI_ACCENT, GUI_ACCENT2);
            host.textSmooth("A", 14 + (24 - host.measureText("A", 13f, true)) / 2f, chipY + 4.5f, 13f, true, 0xFFFFFFFF);
            host.textSmooth("AAC", 46, chipY + 0.5f, 11.5f, true, GUI_TEXT);
            host.textSmooth("ClickGUI", 46, chipY + 12f, 7.5f, false, GUI_MUTED);

            int right = 606;
            String lang = I18n.get().language().id().toUpperCase(java.util.Locale.ROOT);
            int langW = Math.max(28, Math.round(host.measureText(lang, 8.5f, true)) + 14);
            int langX = right - langW;
            chip(host, langX, chipY, langW, chipH, lang, GUI_TEXT);
            host.addHit(HIT_LANG, null, langX, chipY, langW, chipH);

            String prof = "P: " + state.activeProfile();
            int profW = Math.max(38, Math.round(host.measureText(prof, 8.5f, false)) + 14);
            int profX = langX - 6 - profW;
            chip(host, profX, chipY, profW, chipH, fitText(host, prof, profW - 10, 8.5f, false), GUI_TEXT);
            host.addHit(HIT_PROFILE, null, profX, chipY, profW, chipH);

            String hudLabel = "HUD";
            int hudW = Math.max(34, Math.round(host.measureText(hudLabel, 8.5f, true)) + 14);
            int hudX = profX - 6 - hudW;
            chip(host, hudX, chipY, hudW, chipH, hudLabel, GUI_TEXT);
            host.addHit(HIT_HUDEDIT, null, hudX, chipY, hudW, chipH);

            int brandEnd = 46 + Math.round(Math.max(host.measureText("AAC", 11.5f, true), host.measureText("ClickGUI", 7.5f, false))) + 12;
            int searchRight = hudX - 8;
            int searchW = Math.min(190, searchRight - brandEnd);
            int searchX = searchRight - Math.max(64, searchW);
            if (searchW < 64) {
                searchW = 64;
                searchX = searchRight - searchW;
            }
            card(host, searchX, chipY, searchW, chipH, 6f, searching ? 0xFF171A23 : GUI_INPUT,
                    searching ? GUI_ACCENT : GUI_BORDER);
            String searchText = gui.search().isEmpty() ? (searching ? "" : "Search...") : gui.search();
            host.textSmooth(fitText(host, searchText + (searching && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : ""),
                    searchW - 16, 8.5f, false), searchX + 8, chipY + 7.2f, 8.5f, false,
                    gui.search().isEmpty() ? GUI_MUTED : GUI_TEXT);
            host.addHit(HIT_SEARCH, null, searchX, chipY, searchW, chipH);

            int contentTop = 50;
            int contentBottom = 372;
            int contentH = contentBottom - contentTop;

            // Category sidebar.
            int sideX = 10;
            int sideW = 104;
            card(host, sideX, contentTop, sideW, contentH, 9f, GUI_SIDEBAR, GUI_BORDER);
            List<Category> cats = Category.ordered();
            int cy = contentTop + 8;
            for (int i = 0; i < cats.size() && cy + 24 <= contentBottom - 4; i++) {
                Category c = cats.get(i);
                boolean sel = c == gui.selectedCategory();
                if (sel) {
                    card(host, sideX + 5, cy, sideW - 10, 24, 7f, 0xFF1E1B2E, 0xFF3B2F63);
                    host.roundRect(sideX + 8, cy + 6, 3, 12, 1.5f, GUI_ACCENT);
                }
                host.textSmooth(fitText(host, I18n.get().tr(c.labelKey()), sideW - (sel ? 32 : 26), 9f, sel),
                        sideX + (sel ? 16 : 13), cy + 7f, 9f, sel, sel ? GUI_TEXT : GUI_MUTED);
                host.addHit(HIT_CATEGORY, c, sideX + 5, cy, sideW - 10, 24);
                cy += 28;
            }

            // Module column.
            int modX = sideX + sideW + 10;
            int modW = 178;
            List<AacModule> mods = gui.visibleModules(state.modules().all());
            if (mods.isEmpty()) {
                host.textSmooth(I18n.get().tr("hud.no_modules"), modX + 6, contentTop + 10f, 9f, false, GUI_MUTED);
            }
            int rowY = contentTop;
            for (int i = 0; i < mods.size() && rowY + 24 <= contentBottom; i++) {
                AacModule m = mods.get(i);
                boolean on = m.isEnabled();
                boolean selected = m.id().equals(gui.selectedModuleId());
                card(host, modX, rowY, modW, 24, 7f, selected ? GUI_CARD_HOVER : GUI_CARD,
                        selected ? GUI_ACCENT : GUI_BORDER);
                if (on) host.roundRect(modX + 1, rowY + 7, 3, 10, 1.5f, GUI_ACCENT);
                host.textSmooth(fitText(host, I18n.get().tr(m.nameKey()), modW - 52, 9f, selected),
                        modX + 11, rowY + 7f, 9f, selected, on ? GUI_TEXT : GUI_MUTED);
                int swW = 24;
                int swH = 12;
                int sx = modX + modW - swW - 8;
                int sy = rowY + 6;
                host.roundRect(sx, sy, swW, swH, swH / 2f, on ? GUI_ON : GUI_OFF);
                float knobX = on ? sx + swW - swH + 2 : sx + 2;
                host.roundRect(knobX, sy + 2, swH - 4, swH - 4, (swH - 4) / 2f, 0xFFFAFAFA);
                host.addHit(HIT_MODULE, m, modX, rowY, modW, 24);
                rowY += 27;
            }

            // Settings panel.
            int panelX = modX + modW + 10;
            int panelY = contentTop;
            int panelW = 620 - panelX - 12;
            int panelH = contentH;
            card(host, panelX, panelY, panelW, panelH, 9f, GUI_CARD, GUI_BORDER);
            int sx = panelX + 14;
            int sxRight = panelX + panelW - 14;
            int sw = sxRight - sx;
            AacModule selectedModule = selectedModule(gui, mods);
            if (selectedModule != null) {
                String title = I18n.get().tr(selectedModule.nameKey());
                host.textSmooth(fitText(host, title, sw - 52, 11f, true), sx, panelY + 11f, 11f, true, GUI_TEXT);
                String stateLbl = selectedModule.isEnabled() ? "ON" : "OFF";
                int pillW = Math.round(host.measureText(stateLbl, 7.5f, true)) + 14;
                boolean onState = selectedModule.isEnabled();
                card(host, sxRight - pillW, panelY + 11, pillW, 16, 8f, onState ? 0xFF14251B : 0xFF1F2025,
                        onState ? 0xFF22C55E : GUI_BORDER);
                host.textSmooth(stateLbl, sxRight - pillW + (pillW - host.measureText(stateLbl, 7.5f, true)) / 2f,
                        panelY + 15.5f, 7.5f, true, onState ? 0xFF4ADE80 : GUI_MUTED);
                host.textSmooth(fitText(host, I18n.get().tr(selectedModule.descKey()), sw, 8f, false),
                        sx, panelY + 28f, 8f, false, GUI_MUTED);

                String bind = listeningBind ? "[press key...]" : "[" + dev.aac.core.state.KeyNames.name(selectedModule.keybind()) + "]";
                int bw = Math.round(host.measureText(bind, 8f, true)) + 12;
                int bx = sxRight - bw;
                card(host, bx, panelY + 43, bw, 18, 5f, 0xFF14171F, listeningBind ? GUI_ACCENT : GUI_BORDER);
                host.textSmooth(bind, bx + 6, panelY + 48f, 8f, true, GUI_ACCENT);
                host.addHit(HIT_KEYBIND, selectedModule, bx, panelY + 43, bw, 18);
                host.rect(sx, panelY + 68, sw, 1, GUI_BORDER);

                int sy = panelY + 79;
                int limitY = panelY + panelH - 8;
                List<Setting> settings = gui.visibleSettings(selectedModule, 10);
                for (int i = 0; i < settings.size(); i++) {
                    Setting setting = settings.get(i);
                    String label = I18n.get().has(setting.labelKey()) ? I18n.get().tr(setting.labelKey()) : setting.id();
                    switch (setting.kind()) {
                        case BOOL: {
                            if (sy + 24 > limitY) break;
                            host.textSmooth(fitText(host, label, sw - 42, 9f, false), sx, sy + 6f, 9f, false, GUI_TEXT);
                            int tsw = 30;
                            int tsh = 16;
                            int switchX = sxRight - tsw;
                            int switchY = sy + 4;
                            host.roundRect(switchX, switchY, tsw, tsh, 8f, setting.asBool() ? GUI_ACCENT : GUI_OFF);
                            float knobX = setting.asBool() ? switchX + tsw - tsh + 2 : switchX + 2;
                            host.roundRect(knobX, switchY + 2, tsh - 4, tsh - 4, (tsh - 4) / 2f, 0xFFFAFAFA);
                            host.addHit(HIT_BOOL, setting, sx, sy, sw, 24);
                            sy += 28;
                            break;
                        }
                        case MODE: {
                            if (sy + 24 > limitY) break;
                            host.textSmooth(fitText(host, label, sw - 86, 9f, false), sx, sy + 6f, 9f, false, GUI_TEXT);
                            String mode = setting.asModeName();
                            int modeW = Math.max(42, Math.min(sw - 20,
                                    Math.round(host.measureText(mode, 8f, true)) + 14));
                            int mx = sxRight - modeW;
                            card(host, mx, sy + 2, modeW, 20, 6f, 0xFF171A22, GUI_BORDER);
                            host.textSmooth(fitText(host, mode, modeW - 12, 8f, true), mx + 6, sy + 8f, 8f, true, GUI_ACCENT);
                            host.addHit(HIT_MODE, setting, sx, sy, sw, 24);
                            sy += 28;
                            break;
                        }
                        case NUMBER: {
                            if (sy + 36 > limitY) break;
                            String val = formatNumber(setting.asNumber());
                            host.textSmooth(fitText(host, label, sw - 52, 9f, false), sx, sy + 3f, 9f, false, GUI_TEXT);
                            host.textSmooth(val, sxRight - host.measureText(val, 9f, true), sy + 3f, 9f, true, GUI_ACCENT);
                            float frac = setting.max() > setting.min()
                                    ? (float) ((setting.asNumber() - setting.min()) / (setting.max() - setting.min())) : 0f;
                            if (frac < 0f) frac = 0f;
                            if (frac > 1f) frac = 1f;
                            int trackY = sy + 22;
                            host.roundRect(sx, trackY, sw, 4, 2f, 0xFF27272A);
                            if (frac > 0.01f) {
                                host.roundRect(sx, trackY, Math.max(4, sw * frac), 4, 2f, GUI_ACCENT);
                            }
                            int knobX = (int) (sx + sw * frac);
                            host.roundRect(knobX - 4, trackY - 3, 8, 8, 4f, 0xFFE4E4E7);
                            host.addHit(HIT_SLIDER, setting, sx, sy + 16, sw, 14);
                            sy += 42;
                            break;
                        }
                        default: {
                            if (sy + 20 > limitY) break;
                            host.textSmooth(fitText(host, label, sw, 9f, false), sx, sy + 4f, 9f, false, GUI_TEXT);
                            sy += 24;
                            break;
                        }
                    }
                }
            } else {
                host.textSmooth(I18n.get().tr("hud.select_module"), sx, panelY + 24f, 9f, false, GUI_MUTED);
            }

            // Footer.
            host.rect(10, 374, 600, 1, GUI_BORDER);
            String rightTag = "AAC 1.8.9";
            int tagW = Math.round(host.measureText(rightTag, 7.5f, false));
            host.textSmooth(fitText(host, I18n.get().tr("hud.gui_hint"), Math.max(40, 592 - tagW - 16), 7.5f, false),
                    16, 382f, 7.5f, false, GUI_MUTED);
            host.textSmooth(rightTag, 604 - tagW, 382f, 7.5f, false, 0xFF52525B);
        } finally {
            host.setTransform(0f, 0f, 1f);
        }
    }


    private void chip(Host host, float x, float y, float w, float h, String label, int color) {
        card(host, x, y, w, h, 6f, GUI_CARD, GUI_BORDER);
        host.textSmooth(label, x + (w - host.measureText(label, 8.5f, false)) / 2f, y + 7.2f, 8.5f, false, color);
    }

    private void card(Host host, float x, float y, float w, float h, float r, int fill, int border) {
        host.roundRect(x, y, w, h, r, border);
        if (w > 2 && h > 2) host.roundRect(x + 1, y + 1, w - 2, h - 2, Math.max(0f, r - 1f), fill);
    }

    private String fitText(Host host, String s, float maxWidth, float size, boolean bold) {
        if (s == null) return "";
        if (maxWidth <= 0) return "";
        if (host.measureText(s, size, bold) <= maxWidth) return s;
        String ellipsis = "..";
        float limit = maxWidth - host.measureText(ellipsis, size, bold);
        String out = s;
        while (!out.isEmpty() && host.measureText(out, size, bold) > limit) {
            out = out.substring(0, out.length() - 1);
        }
        return out + ellipsis;
    }

    private AacModule selectedModule(ClickGuiState gui, List<AacModule> mods) {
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
        return String.format(Locale.ROOT, "%.2f", v);
    }
}
