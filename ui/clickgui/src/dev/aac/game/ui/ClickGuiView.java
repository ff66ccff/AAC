package dev.aac.game.ui;

import dev.aac.core.RootState;
import dev.aac.core.i18n.I18n;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.KeyNames;
import dev.aac.core.state.Setting;
import dev.aac.core.ui.ClickGuiState;

import java.util.List;
import java.util.Locale;

/** AAC's in-world module browser. Coordinates and hits share one local transform. */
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

        Layout layout = w < 660 || h < 390 ? COMPACT : FULL;
        float scale = Math.min(2f, Math.min(w / (layout.width + 2 * layout.margin),
                h / (layout.height + 2 * layout.margin)));
        host.setTransform(0, 0, 1);
        host.rect(0, 0, w, h, 0x92030813);
        host.setTransform((w - layout.width * scale) / 2, (h - layout.height * scale) / 2, scale);
        try {
            layout.draw(host, gui, listeningBind, searching, now);
        } finally {
            host.setTransform(0, 0, 1);
        }
    }

    private static final int INK = 0xFF080C16, RAIL = 0xFF0B1020, PANEL = 0xFF0E1422;
    private static final int CARD = 0xFF141D2E, EDGE = 0xFF253147, LINE = 0xFF1C273A;
    private static final int WHITE = 0xFFF3F7FF, TEXT = 0xFFD5DEEE, MUTED = 0xFF9DAFC8;
    private static final int MINT = 0xFF34D399, CYAN = 0xFF67E8F9, VIOLET = 0xFFA78BFA;
    private static final int LILAC = 0xFFC4B5FD, TEAL = 0xFF103137, PURPLE = 0xFF26213E;

    private static final Layout COMPACT = new Layout(true, 504, 276, 5, 38, 253, 105, 265);
    private static final Layout FULL = new Layout(false, 832, 492, 20, 68, 456, 166, 432);

    // Both densities share the same hierarchy. Compact puts sliders beside their
    // labels and trades decoration and row spacing for larger effective type.
    private static final class Layout {
        final boolean small;
        final float width, height, margin, header, footer, rail, split, pad, body, note;
        final float heading, first, bottom;

        Layout(boolean small, float width, float height, float margin,
               float header, float footer, float rail, float split) {
            this.small = small;
            this.width = width;
            this.height = height;
            this.margin = margin;
            this.header = header;
            this.footer = footer;
            this.rail = rail;
            this.split = split;
            pad = small ? 6 : 14;
            body = small ? 10.5f : 13;
            note = small ? 9 : 11;
            heading = header + (small ? 13 : 23);
            first = header + (small ? 25 : 44);
            bottom = footer - (small ? 6 : 12);
        }

        void draw(Host g, ClickGuiState gui, boolean listening, boolean searching, long now) {
            RootState state = RootState.get();
            List<AacModule> all = state.modules().all();
            List<AacModule> modules = gui.visibleModules(all);
            String query = gui.search() == null ? "" : gui.search();
            boolean filtered = !query.trim().isEmpty();
            float pulse = wave(now, 2600);
            float r = small ? 9 : 15;
            float d = small ? 3 : 8;
            g.roundRect(-d, -d / 2, width + 2 * d, height + 1.5f * d, r + d, 0x35000000);
            g.roundRect(-d / 2, 0, width + d, height + d, r + d / 2, 0x58000000);
            box(g, 0, 0, width, height, r, RAIL, 0xFF37435A);
            g.rect(1, header, width - 2, footer - header, INK);
            g.rect(1, header, rail - 1, footer - header, PANEL);
            g.rect(split, header, width - split - 1, footer - header, 0xFF0B111D);
            g.rect(rail, header, 1, footer - header, LINE);
            g.rect(split, header, 1, footer - header, LINE);
            g.rect(1, header - 1, width - 2, 1, EDGE);
            g.rect(1, footer, width - 2, 1, EDGE);

            toolbar(g, state, query, modules.size(), searching, wave(now, 920));
            int enabled = navigation(g, gui, all, filtered, pulse);
            browser(g, gui, modules, filtered, pulse);
            inspector(g, gui, selectedModule(gui, modules), listening, pulse);
            status(g, enabled, gui, pulse);
        }

        void toolbar(Host g, RootState state, String query, int matches, boolean focused, float blink) {
            float cy = header / 2;
            float tile = small ? 26 : 40;
            float tx = pad + tile + (small ? 6 : 10);
            logo(g, pad, cy - tile / 2, tile);
            float nameY = cy - (small ? 5 : 7);
            float end = label(g, "AAC", tx, nameY, small ? 36 : 55, small ? 14 : 20, true, WHITE);
            float verX = end + (small ? 3 : 6);
            float verW = Math.min(rail - verX - 3, small ? 26 : 36);
            badge(g, "1.8.9", verX, nameY + 1, verW, small ? 12 : 16, small ? 8 : 10, TEAL, CYAN);
            label(g, "Aether Assist", tx, cy + (small ? 8 : 12), rail - tx - 3, note, false, MUTED);

            float gap = small ? 5 : 9;
            float h = small ? 24 : 34;
            float langW = small ? 47 : 82;
            float profileW = small ? 80 : 133;
            float hudW = small ? 45 : 74;
            float langX = width - pad - langW;
            float profX = langX - gap - profileW;
            float hudX = profX - gap - hudW;
            String lang = I18n.get().language().id().toUpperCase(Locale.ROOT);
            String profile = state.activeProfile() == null ? "default" : state.activeProfile();
            action(g, HIT_LANG, lang, langX, cy, langW, h);
            action(g, HIT_PROFILE, profile, profX, cy, profileW, h);
            action(g, HIT_HUDEDIT, "HUD", hudX, cy, hudW, h);

            float x = rail + pad, y = cy - h / 2, w = hudX - gap * 1.5f - x;
            boolean typed = !query.isEmpty();
            if (focused) glow(g, x, y, w, h, blink);
            box(g, x, y, w, h, h / 4, INK, focused ? CYAN : typed ? 0xFF397082 : EDGE);
            float icon = small ? 10 : 14;
            magnifier(g, x + h / 3, cy - icon / 2, icon, focused ? CYAN : MUTED, INK);
            float start = x + h / 3 + icon + gap;
            float right = x + w - gap;
            if (typed || focused) {
                float bw = small ? 23 : 35;
                right -= bw;
                badge(g, String.valueOf(matches), right, cy, bw, h - 10, note,
                        matches > 0 ? TEAL : PURPLE, matches > 0 ? CYAN : LILAC);
                right -= gap;
            }
            float limit = right - start - 4;
            String value = typed ? query : focused ? "" : tr("gui.search", "Search...");
            if (focused) value = fit(g, value, limit, body, false, true);
            float caret = label(g, value, start, cy, limit, body, false, typed ? WHITE : MUTED);
            if (focused) g.rect(caret + 1.5f, cy - body * .6f, 1.4f, body * 1.2f, alpha(CYAN, 60 + 195 * blink));
            g.addHit(HIT_SEARCH, null, x, y, w, h);
        }

        void action(Host g, int kind, String text, float x, float cy, float w, float h) {
            float size = small ? 10 : 12;
            float y = cy - h / 2;
            box(g, x, y, w, h, h / 4, CARD, EDGE);
            if (kind == HIT_LANG && small) {
                center(g, text, x + 2, cy, w - 4, note, true, TEXT);
            } else {
                float u = small ? 10 : 14;
                float ix = x + (small ? 6 : 11);
                float iy = cy - u / 2;
                float start = ix + u + (small ? 4 : 8);
                float right = x + w - 4;
                if (kind == HIT_PROFILE) {
                    dot(g, ix + u / 2, iy + u * .23f, u * .23f, LILAC);
                    g.roundRect(ix, iy + u * .55f, u, u * .45f, u * .21f, LILAC);
                    right -= small ? 10 : 16;
                    chevron(g, right + 2, cy, small ? 2 : 3, MUTED);
                } else {
                    categoryIcon(g, kind == HIT_LANG ? Category.WORLD : Category.HUD,
                            ix, iy, u, kind == HIT_LANG ? MUTED : CYAN, CARD);
                }
                label(g, text, start, cy, right - start, size, kind != HIT_PROFILE, TEXT);
            }
            g.addHit(kind, null, x, y, w, h);
        }

        int navigation(Host g, ClickGuiState gui, List<AacModule> all, boolean filtered, float pulse) {
            List<Category> cats = Category.ordered();
            float x = small ? 4 : 9;
            float w = rail - 2 * x;
            float pitch = Math.min(small ? 24 : 41, (bottom - first) / Math.max(1, cats.size()));
            float h = pitch - (small ? 2 : 4);
            float icon = small ? 11 : 16;
            float left = small ? 7 : 12;
            label(g, tr("gui.categories", "Categories"), x + left, heading,
                    w - left, note, true, MUTED);
            int total = 0;
            for (int i = 0; i < cats.size(); i++) {
                Category cat = cats.get(i);
                int active = 0;
                for (int j = 0; j < all.size(); j++) {
                    AacModule m = all.get(j);
                    if (m.category() == cat && m.isEnabled()) active++;
                }
                total += active;
                boolean current = !filtered && gui.selectedCategory() == cat;
                float y = first + i * pitch, cy = y + h / 2;
                int fill = current ? 0xFF173344 : PANEL;
                if (current) {
                    g.roundRect(x, y, w, h, h / 5, fill);
                    g.gradientRectH(x + w * .3f, y, w * .6f, h, fill, 0xFF212941);
                    g.roundRect(x + w * .8f, y, w * .2f, h, h / 5, 0xFF212941);
                    g.gradientRectH(x + w * .3f, y, w * .58f, h, fill, 0xFF212941);
                    stripe(g, x, y + 4, h - 8, pulse);
                }
                categoryIcon(g, cat, x + left, cy - icon / 2, icon, current ? CYAN : MUTED, fill);
                float bw = small ? 15 : 23;
                float bx = x + w - bw - (small ? 4 : 8);
                badge(g, String.valueOf(active), bx, cy, bw, small ? 14 : 18, note,
                        current ? 0xFF114453 : 0xFF1B2639, current ? CYAN : active > 0 ? TEXT : MUTED);
                float start = x + left + icon + (small ? 5 : 10);
                label(g, I18n.get().tr(cat.labelKey()), start, cy, bx - start - 2, body, current,
                        current ? WHITE : TEXT);
                g.addHit(HIT_CATEGORY, cat, x, y, w, h);
            }
            float space = footer - first - cats.size() * pitch;
            if (space > 35) landscape(g, 1, footer, rail - 1, space, pulse);
            return total;
        }

        void browser(Host g, ClickGuiState gui, List<AacModule> modules, boolean filtered, float pulse) {
            float x = rail + (small ? 5 : 10);
            float w = split - rail - (small ? 10 : 20);
            int capacity = small ? 10 : 12;
            float pitch = (bottom - first) / capacity;
            int count = modules.size();
            int last = Math.max(0, count - capacity);
            // Scroll is a row offset. This list has one module per row.
            int start = Math.min(last, Math.max(0, gui.scrollModules()));
            int end = Math.min(count, start + capacity);
            String title = filtered ? tr("gui.results", "Results") : I18n.get().tr(gui.selectedCategory().labelKey());
            float inset = small ? 5 : 10;
            float titleEnd = label(g, title, x + inset, heading, w - (small ? 66 : 102),
                    small ? 12 : 17, true, WHITE);
            badge(g, String.valueOf(count), titleEnd + inset, heading, small ? 19 : 26,
                    small ? 14 : 19, note, CARD, MUTED);
            if (last > 0) {
                center(g, "+" + last, x + w - (small ? 28 : 40), heading, small ? 28 : 40, note, true, LILAC);
                float track = bottom - first;
                float thumb = Math.max(15, track * capacity / count);
                float barX = split - (small ? 3 : 5);
                g.roundRect(barX, first, 2, track, 1, LINE);
                g.roundRect(barX, first + (track - thumb) * start / last, 2, thumb, 1, 0xFF58758F);
            }
            if (count == 0) {
                float cy = (first + bottom) / 2;
                magnifier(g, x + w / 2 - 11, cy - 25, 22, MUTED, INK);
                center(g, tr("hud.no_modules", "No matches"), x, cy + 14, w, body, true, TEXT);
            }
            for (int i = start; i < end; i++) {
                AacModule m = modules.get(i);
                float y = first + (i - start) * pitch;
                float cy = y + pitch / 2;
                boolean selected = m.id().equals(gui.selectedModuleId());
                boolean on = m.isEnabled();
                if (selected) {
                    box(g, x, y, w, pitch, pitch / 5, 0xFF142C40, mix(0xFF28526C, 0xFF408699, pulse));
                    stripe(g, x, y + 4, pitch - 8, pulse);
                } else if (i > start && !modules.get(i - 1).id().equals(gui.selectedModuleId())) {
                    g.rect(x + inset, y, w - 2 * inset, .8f, LINE);
                }
                float dotX = x + (small ? 9 : 14);
                if (selected) {
                    chevron(g, dotX - 1, cy, small ? 2 : 3, CYAN);
                } else {
                    dot(g, dotX, cy, small ? 1.8f : 2.5f, on ? MINT : 0xFF485975);
                }
                float toggleW = small ? 21 : 29;
                float right = x + w - inset - toggleW;
                toggle(g, right, cy, toggleW, on);
                right -= inset;
                if (m.keybind() != -1) {
                    String key = KeyNames.name(m.keybind());
                    float keyW = clamp(g.measureText(key, note, true) + 10, small ? 15 : 19, small ? 35 : 52);
                    badge(g, key, right - keyW, cy, keyW, small ? 13 : 17, note, PURPLE, LILAC);
                    right -= keyW + inset;
                }
                float nameX = dotX + inset + 2;
                label(g, I18n.get().tr(m.nameKey()), nameX, cy, right - nameX, body, selected || on,
                        selected ? WHITE : on ? TEXT : MUTED);
                g.addHit(HIT_MODULE, m, x, y, w, pitch);
            }
        }

        void inspector(Host g, ClickGuiState gui, AacModule m, boolean listening, float pulse) {
            float x = split + pad, w = width - split - 2 * pad;
            float y = header + (small ? 6 : 12);
            if (m == null) {
                float cy = (header + footer) / 2;
                constellation(g, x + w / 2, cy - 20, small ? .65f : 1, pulse);
                center(g, tr("hud.select_module", "Select a module"), x, cy + 38, w, body, true, TEXT);
                return;
            }
            float h = small ? 55 : 100;
            hero(g, m, x, y, w, h, pulse);
            y += h;
            // The state supplies the current window of settings in registration order.
            int count = gui.visibleSettingCount(m);
            float metaH = small ? 26 : 42;
            float cy = y + metaH / 2;
            float bindX = bind(g, m, listening, x + w, cy, pulse);
            float icon = small ? 10 : 14;
            tuning(g, x + 2, cy, icon);
            float titleX = x + icon + (small ? 7 : 11);
            float titleEnd = label(g, I18n.get().tr("gui.settings"), titleX, cy,
                    bindX - titleX - (small ? 29 : 44), body, true, WHITE);
            badge(g, String.valueOf(count), titleEnd + pad / 2, cy,
                    small ? 18 : 24, small ? 14 : 17, note, CARD, MUTED);
            y += metaH;
            if (count == 0) {
                center(g, tr("gui.no_settings", "No settings"), x, (y + bottom) / 2, w, body, false, MUTED);
                return;
            }

            float available = bottom - y;
            int numbers = 0;
            for (Setting setting : m.settings()) {
                if (setting.isVisible() && setting.kind() == Setting.Kind.NUMBER) numbers++;
            }
            float gap = small ? 3 : count > 7 ? 3 : 5;
            boolean stacked = !small && count * (29 + gap) - gap + numbers * 12 <= available;
            float extra = stacked ? 12 : 0;
            float min = small ? 19 : 22;
            float room = available - numbers * extra;
            int shown = count;
            if (count * (min + gap) - gap > room) {
                room -= small ? 15 : 20;
                shown = (int) ((room + gap) / (min + gap));
            }
            if (shown <= 0) {
                center(g, tr("gui.no_settings", "No settings"), x, (y + bottom) / 2, w, body, false, MUTED);
                return;
            }
            int start = Math.min(Math.max(0, count - shown), Math.max(0, gui.scrollSettings()));
            gui.scrollSettingsBy(0, Math.max(0, count - shown));
            List<Setting> settings = gui.visibleSettingsWindow(m, start, shown);
            float base = Math.min(small ? 23 : 38, (room + gap) / shown - gap);
            for (int i = 0; i < shown; i++) {
                Setting setting = settings.get(i);
                float row = base + (setting.kind() == Setting.Kind.NUMBER ? extra : 0);
                option(g, setting, x, y, w, row, stacked);
                y += row + gap;
            }
            if (shown < count) {
                String page = (start + 1) + "-" + (start + shown) + " / " + count;
                center(g, page, x, bottom - note / 2, w, note, true, LILAC);
            }
        }

        void hero(Host g, AacModule m, float x, float y, float w, float h, float pulse) {
            float r = small ? 7 : 11;
            box(g, x, y, w, h, r, 0xFF14283D, 0xFF304560);
            float band = w * .33f;
            g.roundRect(x + w - band, y + 1, band - 1, h - 2, r - 1, 0xFF211D40);
            g.gradientRectH(x + r, y + 1, w - 2 * r, h - 2, 0xFF14283D, 0xFF211D40);
            constellation(g, x + w - h * .68f, y + h * .5f, h / 100, pulse);
            float left = x + pad, limit = w - h * 1.26f - pad;
            float icon = small ? 10 : 13;
            float cy = y + h * .19f;
            categoryIcon(g, m.category(), left, cy - icon / 2, icon, CYAN, 0xFF14283D);
            label(g, I18n.get().tr(m.category().labelKey()), left + icon + 6, cy,
                    limit - icon - 6, note, true, CYAN);
            boolean on = m.isEnabled();
            float titleY = y + h * .45f;
            float bw = small ? 28 : 41;
            float end = label(g, I18n.get().tr(m.nameKey()), left, titleY,
                    limit - bw - pad, small ? 14 : 23, true, WHITE);
            float bx = end + pad * .75f;
            float bh = small ? 13 : 18;
            g.roundRect(bx, titleY - bh / 2, bw, bh, bh / 2, on ? 0xFF11423F : 0xFF303C53);
            dot(g, bx + bh * .45f, titleY, bh * .13f, on ? MINT : MUTED);
            center(g, on ? tr("gui.on", "ON") : tr("gui.off", "OFF"), bx + bh * .55f,
                    titleY, bw - bh * .7f, small ? 8 : 10, true, on ? 0xFF7DF4CA : TEXT);
            String desc = I18n.get().tr(m.descKey());
            float size = small ? 9 : 12;
            float descY = y + h * .71f;
            if (g.measureText(desc, size, false) > limit) {
                int n = fittingLength(g, desc, limit, size, false, false);
                int space = desc.lastIndexOf(' ', n);
                if (space > n / 2) n = space;
                label(g, desc.substring(0, n).trim(), left, descY - 2, limit, size, false, TEXT);
                desc = desc.substring(n).trim();
                descY += size * 1.18f - 2;
            }
            label(g, desc, left, descY, limit, size, false, TEXT);
        }

        float bind(Host g, AacModule m, boolean listening, float right, float cy, float pulse) {
            String key = m.keybind() == -1 ? tr("gui.binding.none", "None") : KeyNames.name(m.keybind());
            String text = listening ? tr("gui.binding.press_key", "Press key...") : tr("gui.binding.key", "KEY") + ": " + key;
            float h = small ? 19 : 26;
            float w = clamp(g.measureText(text, note, true) + h * 1.65f, small ? 66 : 91, small ? 105 : 164);
            float x = right - w, y = cy - h / 2;
            int color = listening ? CYAN : LILAC;
            if (listening) glow(g, x, y, w, h, pulse);
            box(g, x, y, w, h, h / 4, listening ? TEAL : 0xFF1D1B33,
                    listening ? mix(CYAN, VIOLET, pulse) : 0xFF413862);
            float u = h / 20;
            float ix = x + 7 * u;
            box(g, ix, cy - 4.5f * u, 13 * u, 9 * u, 2 * u, listening ? TEAL : PURPLE, color);
            for (int i = 0; i < 3; i++) g.rect(ix + (2.7f + i * 3.2f) * u, cy - 2 * u, 1.5f * u, 1.4f * u, color);
            g.rect(ix + 4 * u, cy + u, 5 * u, u, color);
            center(g, text, x + 23 * u, cy, w - 28 * u, note, true, color);
            g.addHit(HIT_KEYBIND, m, x, y, w, h);
            return x;
        }

        void option(Host g, Setting s, float x, float y, float w, float h, boolean stacked) {
            box(g, x, y, w, h, Math.min(h / 4, 8), CARD, EDGE);
            float inset = small ? 7 : 12;
            float left = x + inset, right = x + w - inset, cy = y + h / 2;
            float valueH = Math.min(h - 4, small ? 17 : 23);
            float size = small ? 9 : 11.5f;
            String name = tr(s.labelKey(), s.id());
            switch (s.kind()) {
                case BOOL:
                    float sw = small ? 23 : 31;
                    right -= sw;
                    toggle(g, right, cy, sw, s.asBool());
                    g.addHit(HIT_BOOL, s, x, y, w, h);
                    break;
                case MODE:
                    String mode = s.asModeName();
                    boolean valid = mode != null && !mode.isEmpty() && s.modes().length > 0;
                    if (!valid) mode = "-";
                    float mw = clamp(g.measureText(mode, size, true) + 30, small ? 54 : 83, w * .47f);
                    right -= mw;
                    box(g, right, cy - valueH / 2, mw, valueH, valueH / 4, INK, 0xFF33435D);
                    center(g, mode, right + 3, cy, mw - (valid ? 17 : 6), size, true, valid ? CYAN : MUTED);
                    if (valid) {
                        chevron(g, right + mw - 10, cy, small ? 2 : 3, CYAN);
                        int n = s.modes().length;
                        if (n >= 2 && n <= 6) {
                            for (int j = n - 1; j >= 0; j--) {
                                right -= small ? 5 : 7;
                                dot(g, right, cy, small ? 1.4f : 2, j == s.asMode() ? CYAN : 0xFF495B77);
                            }
                        }
                        g.addHit(HIT_MODE, s, x, y, w, h);
                    }
                    break;
                case NUMBER:
                    String value = formatNumber(s.asNumber());
                    float vw = clamp(g.measureText(value, size, true) + 12, small ? 33 : 43, w * .23f);
                    right -= vw;
                    if (stacked) cy = y + (h - 16) / 2 + 1;
                    badge(g, value, right, cy, vw, Math.min(valueH, small ? 15 : 19), size, INK, CYAN);
                    float trackX = stacked ? left : x + w * .42f;
                    float trackW = (stacked ? x + w - inset : right - inset) - trackX;
                    float trackY = stacked ? y + h - 11 : cy;
                    slider(g, s, trackX, trackY, trackW, small);
                    if (!stacked) right = trackX;
                    break;
                case COLOR:
                    int rgb = s.asColor() & 0xFFFFFF;
                    float side = valueH - 2;
                    right -= side;
                    box(g, right, cy - side / 2, side, side, side / 3, rgb | 0xFF000000, 0xFF7788A1);
                    String hex = "#" + Integer.toHexString(0x1000000 | rgb).substring(1).toUpperCase(Locale.ROOT);
                    float hw = Math.min(w * .38f, g.measureText(hex, size, true) + 2);
                    right -= hw + 6;
                    label(g, hex, right, cy, hw, size, true, TEXT);
                    break;
                case KEY:
                case TEXT:
                    boolean isKey = s.kind() == Setting.Kind.KEY;
                    String text = isKey ? KeyNames.name(s.asKey()) : s.asText();
                    if (text == null || text.isEmpty()) text = "-";
                    float tw = clamp(g.measureText(text, size, true) + 16, 36, w * .47f);
                    right -= tw;
                    badge(g, text, right, cy, tw, valueH, size, INK, isKey ? LILAC : TEXT);
                    break;
                default:
                    break;
            }
            label(g, name, left, cy, right - left - inset, body, false, TEXT);
        }

        void status(Host g, int enabled, ClickGuiState gui, float pulse) {
            float cy = (height + footer) / 2;
            float x = pad + 6;
            dot(g, x, cy, 6, alpha(MINT, 20 + pulse * 26));
            dot(g, x, cy, 2.6f, MINT);
            label(g, enabled + " " + tr("gui.on", "ON"), x + 11, cy, rail - x - 16, note, true, 0xFF7BEBC7);
            g.rect(rail, cy - 6, 1, 12, EDGE);
            String brand = "AAC  |  Aether Assist 1.8.9";
            float bw = Math.min(width * .33f, g.measureText(brand, note, false) + 1);
            float bx = width - pad - bw;
            label(g, brand, bx, cy, bw, note, false, MUTED);
            boolean listening = gui.isMenuKeyListening();
            float mh = small ? 15 : 20;
            float mw = small ? 58 : 92;
            float mx = bx - (small ? 5 : 9) - mw;
            if (listening) glow(g, mx, cy - mh / 2, mw, mh, pulse);
            box(g, mx, cy - mh / 2, mw, mh, mh / 4, listening ? TEAL : CARD,
                    listening ? mix(CYAN, VIOLET, pulse) : EDGE);
            String pill = listening
                    ? tr("gui.binding.press_key", "Press key...")
                    : "MENU: " + KeyNames.menuName(RootState.get().menuKey());
            center(g, pill, mx + 2, cy, mw - 4, note, true, listening ? CYAN : LILAC);
            g.addHit(HIT_MENUKEY, null, mx, cy - mh / 2, mw, mh);
            label(g, tr("hud.gui_hint", "LMB toggle   /   RMB reset"),
                    rail + pad, cy, mx - rail - 2 * pad, note, false, MUTED);
        }
    }

    private static void slider(Host g, Setting s, float x, float cy, float w, boolean small) {
        float fraction = s.max() > s.min() ? (float) ((s.asNumber() - s.min()) / (s.max() - s.min())) : 0;
        float fill = w * clamp(fraction, 0, 1);
        float r = small ? 1.6f : 2;
        g.roundRect(x, cy - r, w, 2 * r, r, 0xFF40516D);
        if (fill > r) {
            float mid = fill * .55f;
            g.gradientRectH(x, cy - r, mid, 2 * r, MINT, CYAN);
            g.gradientRectH(x + mid, cy - r, fill - mid, 2 * r, CYAN, VIOLET);
        }
        dot(g, x + fill, cy, r * 3.6f, 0x3867E8F9);
        dot(g, x + fill, cy, r * 2.9f, INK);
        dot(g, x + fill, cy, r * 2.2f, WHITE);
        // Input normalizes against this width. Only the vertical target is padded.
        float half = small ? 8 : 10;
        g.addHit(HIT_SLIDER, s, x, cy - half, w, half * 2);
    }

    private static void toggle(Host g, float x, float cy, float w, boolean on) {
        float r = w * .27f;
        if (on) {
            dot(g, x + r, cy, r, MINT);
            dot(g, x + w - r, cy, r, CYAN);
            g.gradientRectH(x + r, cy - r, w - 2 * r, r * 2, MINT, CYAN);
        } else {
            g.roundRect(x, cy - r, w, r * 2, r, 0xFF394861);
        }
        dot(g, on ? x + w - r : x + r, cy, r * .7f, on ? 0xFF0B2633 : 0xFFB7C4D8);
    }

    // The scan lines follow the original mark's 64-unit path and its diagonal color stops.
    private static void logo(Host g, float x, float y, float size) {
        float u = size / 64;
        g.roundRect(x, y, size, size, size * .25f, 0xFF437388);
        g.roundRect(x + 2, y + 2, size - 2, size - 2, size * .25f, 0xFF675C9E);
        g.roundRect(x + 1, y + 1, size - 2, size - 2, size * .23f, RAIL);
        float cx = x + size / 2;
        float t = 3.3f * u;
        stroke(g, x + 14 * u, y + 48 * u, cx, y + 14 * u, t, MINT, 0xFF99A7FC);
        stroke(g, cx, y + 14 * u, x + 50 * u, y + 48 * u, t, VIOLET, CYAN);
        float l = cx - 10.59f * u, r = cx + 10.59f * u, mid = y + 34 * u;
        stroke(g, l, mid, cx, y + 26 * u, t, MINT, CYAN);
        stroke(g, cx, y + 26 * u, r, mid, t, CYAN, VIOLET);
        stroke(g, l, mid, cx, y + 44 * u, t, MINT, CYAN);
        stroke(g, cx, y + 44 * u, r, mid, t, CYAN, 0xFF8FB5FA);
    }

    // A small version of the floating planes in the AAC banner. Each layer is
    // rasterized with horizontal spans, keeping draw cost independent of scale.
    private static void constellation(Host g, float x, float cy, float u, float pulse) {
        for (int i = -3; i <= 3; i++) {
            for (int j = -2; j <= 2; j++) {
                g.rect(x + (i * 16 - 1) * u, cy + (j * 17 - 1) * u, 1.6f * u, 1.6f * u, 0x594D89B4);
            }
        }
        float y = cy - (11 + pulse * 2) * u;
        for (int layer = 2; layer >= 0; layer--) {
            float level = y + layer * 13 * u;
            int left = layer == 0 ? MINT : layer == 1 ? 0xFF37A8B0 : 0xFF326183;
            int right = layer == 0 ? VIOLET : layer == 1 ? 0xFF806ABF : 0xFF564884;
            for (int i = layer == 0 ? -18 : 0; i <= 18; i++) {
                float half = (18 - Math.abs(i)) * 2 * u;
                float py = level + i * u;
                if (half > 0) {
                    g.gradientRectH(x - half, py, half * 2, 1.3f * u,
                            layer == 0 ? 0xFF145260 : 0xFF173048, layer == 0 ? 0xFF453674 : 0xFF2D2755);
                }
                g.rect(x - half - u, py, 3 * u, 1.4f * u, mix(left, CYAN, Math.abs(i) / 22f));
                g.rect(x + half - 2 * u, py, 3 * u, 1.4f * u, mix(right, CYAN, Math.abs(i) / 22f));
            }
        }
        for (int i = -7; i <= 7; i++) {
            float half = (7 - Math.abs(i)) * 2 * u;
            g.gradientRectH(x - half - u, y + i * u, 2 * half + 2 * u, 1.3f * u, CYAN, 0xFF928CFA);
        }
        dot(g, x - 36 * u, y, 2 * u, WHITE);
        dot(g, x + 36 * u, y, 2 * u, WHITE);
        dot(g, x, y - 18 * u, 2 * u, WHITE);
        dot(g, x, y + 18 * u, 2 * u, WHITE);
    }

    private static final int[] FAR = {28, 34, 30, 42, 49, 44, 56, 41, 33, 38, 47, 59, 51, 48, 37, 40, 31};
    private static final int[] NEAR = {33, 28, 23, 32, 27, 18, 22, 29, 39, 36, 28, 26, 30, 38, 42, 31, 35};

    private static void landscape(Host g, float x, float base, float w, float h, float pulse) {
        float mx = x + w * .47f, my = base - h * .57f;
        dot(g, mx, my, h * .25f, 0x091CB8EB);
        dot(g, mx, my, h * .18f, 0x1637BCDF);
        dot(g, mx, my, h * .118f, 0xFF8ADEEE);
        dot(g, mx + h * .042f, my - h * .024f, h * .10f, 0xFF15253A);
        for (int i = 0; i < 18; i++) {
            float px = x + w * ((i * 29) % 83 + 5) / 94;
            float py = base - h * (.42f + ((i * 33) % 49) / 100f);
            dot(g, px, py, i % 4 == 0 ? 1 : .62f, alpha(CYAN, 80 + 70 * pulse));
        }
        ridge(g, x, base, w, h, FAR, 0xFF184559, 0xFF3A3264);
        ridge(g, x, base, w, h, NEAR, 0xFF102835, 0xFF201D3B);
    }

    private static void ridge(Host g, float x, float base, float w, float h, int[] points, int a, int b) {
        float step = w / 80;
        for (int i = 0; i < 80; i++) {
            int n = i / 5;
            float height = h * (points[n] + (points[n + 1] - points[n]) * (i % 5) / 5f) / 100;
            g.rect(x + i * step, base - height, step + .2f, height, mix(a, b, i / 80f));
        }
    }

    private static void categoryIcon(Host g, Category cat, float x, float y, float size, int c, int bg) {
        float u = size / 16, cx = x + size / 2, cy = y + size / 2;
        switch (cat) {
            case COMBAT:
                dot(g, cx, cy, 6.5f * u, c);
                dot(g, cx, cy, 5 * u, bg);
                for (int i = 0; i <= 12; i += 12) {
                    g.rect(x + i * u, cy - .8f * u, 4 * u, 1.6f * u, c);
                    g.rect(cx - .8f * u, y + i * u, 1.6f * u, 4 * u, c);
                }
                dot(g, cx, cy, 1.7f * u, c);
                break;
            case MOVEMENT:
                chevron(g, x + 2 * u, cy, 5 * u, c);
                chevron(g, x + 9 * u, cy, 5 * u, c);
                break;
            case RENDER:
                box(g, x, y + 2.5f * u, size, 11 * u, 5.5f * u, bg, c);
                dot(g, cx, cy, 3 * u, c);
                break;
            case WORLD:
                dot(g, cx, cy, 7.5f * u, c);
                dot(g, cx, cy, 6 * u, bg);
                box(g, cx - 3 * u, y + u, 6 * u, 14 * u, 3 * u, bg, c);
                g.rect(x + u, cy - .7f * u, 14 * u, 1.4f * u, c);
                break;
            case INVENTORY:
                for (int i = 0; i < 4; i++) {
                    box(g, x + (i % 2) * 9 * u, y + (i / 2) * 9 * u, 7 * u, 7 * u, 2 * u, bg, c);
                }
                break;
            case HUD:
            default:
                box(g, x, y + u, size, 14 * u, 3 * u, bg, c);
                g.rect(x + u, y + 6 * u, 14 * u, 1.4f * u, c);
                g.rect(x + 6 * u, y + 7 * u, 1.4f * u, 7 * u, c);
        }
    }

    private static void tuning(Host g, float x, float cy, float w) {
        for (int i = -1; i <= 1; i++) {
            float y = cy + i * w * .35f;
            g.rect(x, y - .65f, w, 1.3f, MUTED);
            dot(g, x + w * (i == 0 ? .7f : .3f), y, w * .145f, CYAN);
        }
    }

    private static void magnifier(Host g, float x, float y, float w, int color, int bg) {
        float r = w * .4f;
        dot(g, x + r, y + r, r, color);
        dot(g, x + r, y + r, r * .72f, bg);
        stroke(g, x + r * 1.7f, y + r * 1.7f, x + w, y + w, w / 8, color, color);
    }

    private static void chevron(Host g, float x, float y, float r, int c) {
        float t = Math.max(1.2f, r * .39f);
        stroke(g, x, y - r, x + r, y, t, c, c);
        stroke(g, x + r, y, x, y + r, t, c, c);
    }

    private static void stripe(Host g, float x, float y, float h, float pulse) {
        for (int i = 0; i < 10; i++) {
            float t = i / 9f;
            int c = t < .5f ? mix(MINT, CYAN, t * 2) : mix(CYAN, VIOLET, t * 2 - 1);
            g.rect(x, y + i * h / 10, 2.4f + .5f * pulse, h / 10 + .2f, c);
        }
    }

    private static void stroke(Host g, float x, float y, float x2, float y2, float t, int a, int b) {
        int steps = (int) Math.ceil(Math.max(Math.abs(x2 - x), Math.abs(y2 - y)) * 1.5f);
        for (int i = 0; i <= steps; i++) {
            float f = i / (float) steps;
            g.rect(x + f * (x2 - x) - t / 2, y + f * (y2 - y) - t / 2, t, t, mix(a, b, f));
        }
    }

    private static void dot(Host g, float x, float y, float r, int c) {
        g.roundRect(x - r, y - r, 2 * r, 2 * r, r, c);
    }

    private static void box(Host g, float x, float y, float w, float h, float r, int fill, int edge) {
        g.roundRect(x, y, w, h, r, edge);
        g.roundRect(x + 1, y + 1, w - 2, h - 2, r - 1, fill);
    }

    private static void glow(Host g, float x, float y, float w, float h, float pulse) {
        g.roundRect(x - 2, y - 2, w + 4, h + 4, h / 4 + 2, alpha(CYAN, 25 + 25 * pulse));
    }

    private static void badge(Host g, String text, float x, float cy, float w, float h,
                              float size, int bg, int color) {
        g.roundRect(x, cy - h / 2, w, h, h / 4, bg);
        center(g, text, x + 2, cy, w - 4, size, true, color);
    }

    private static float label(Host g, String s, float x, float cy, float max, float size, boolean bold, int c) {
        String text = fit(g, s, max, size, bold, false);
        if (text.isEmpty()) return x;
        g.textSmooth(text, x, cy - .53f * size, size, bold, c);
        return x + g.measureText(text, size, bold);
    }

    private static void center(Host g, String s, float x, float cy, float w, float size, boolean bold, int c) {
        String text = fit(g, s, w, size, bold, false);
        if (!text.isEmpty()) {
            g.textSmooth(text, x + (w - g.measureText(text, size, bold)) / 2, cy - .53f * size, size, bold, c);
        }
    }

    private static String tr(String key, String fallback) {
        return I18n.get().has(key) ? I18n.get().tr(key) : fallback;
    }

    private static String fit(Host g, String s, float w, float size, boolean bold, boolean tail) {
        if (s == null || w <= 0) return "";
        if (g.measureText(s, size, bold) <= w) return s;
        float room = w - g.measureText("...", size, bold);
        if (room < 0) return "";
        int n = fittingLength(g, s, room, size, bold, tail);
        return tail ? "..." + s.substring(s.length() - n) : s.substring(0, n) + "...";
    }

    // Binary search on code points keeps long profile names and the live search tail cheap.
    private static int fittingLength(Host g, String s, float room, float size, boolean bold, boolean tail) {
        int low = 0, high = s.codePointCount(0, s.length());
        while (low < high) {
            int mid = (low + high + 1) / 2;
            String part = tail ? s.substring(s.offsetByCodePoints(s.length(), -mid))
                    : s.substring(0, s.offsetByCodePoints(0, mid));
            if (g.measureText(part, size, bold) > room) high = mid - 1;
            else low = mid;
        }
        return tail ? s.length() - s.offsetByCodePoints(s.length(), -low) : s.offsetByCodePoints(0, low);
    }

    private static float wave(long now, int period) {
        return .5f + .5f * (float) Math.cos((now % period) * 2 * Math.PI / period);
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(v, max));
    }

    private static int alpha(int color, float opacity) {
        return ((int) opacity << 24) | (color & 0xFFFFFF);
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int blue = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | blue;
    }

    private static AacModule selectedModule(ClickGuiState gui, List<AacModule> mods) {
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
