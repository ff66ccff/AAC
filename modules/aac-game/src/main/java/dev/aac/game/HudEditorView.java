package dev.aac.game;

import dev.aac.core.AacPaths;
import dev.aac.core.i18n.I18n;
import dev.aac.core.i18n.Language;
import dev.aac.core.modules.hud.HudLayout.Box;
import dev.aac.core.state.KeyNames;
import dev.aac.core.ui.HudEditor;
import dev.aac.core.ui.HudEditorState;
import dev.aac.core.ui.HudLayoutStore;
import dev.aac.core.ui.HudStyle;
import dev.aac.core.ui.HudStyle.Key;
import dev.aac.core.ui.HudVisibilityModel;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** HUD-only input, inspector and selection feedback. No ClickGUI hit regions are reused. */
final class HudEditorView {
    private enum Action {
        UNDO, REDO, RESET, ALL, LOCKED, HIDDEN, FONT, SCALE, SHADOW, BACKGROUND,
        RADIUS, ALIGN, RGB, OPACITY, IMPORT, EXPORT, GRID, CLOSE
    }

    private static final int[] COLORS = {0xFFFFFF, 0x7C8CFF, 0x6FCF97, 0x56CCF2, 0xF2C94C, 0xFF7979, 0xBB86FC, 0x121620};
    private static final int FOCUS = 0xFF72DEED;
    final HudEditorState state = new HudEditorState();
    final HudEditor editor = new HudEditor(state);
    private final Map<Action, Box> buttons = new LinkedHashMap<>();
    private HudLayoutStore storage;
    private Box panel;
    private String message;
    private long expires;
    private int width, height;

    void load() {
        if (storage == null) load(new HudLayoutStore(AacPaths.home().toPath()));
    }

    void load(HudLayoutStore store) {
        storage = store;
        HudLayoutStore.Load result = store.load(state);
        if (result == HudLayoutStore.Load.RECOVERED) notifyUser(local("Backup loaded", "\u5df2\u6062\u590d\u5907\u4efd"));
        if (result == HudLayoutStore.Load.DAMAGED) notifyUser(local("Invalid layout - defaults loaded", "\u5e03\u5c40\u635f\u574f\uff0c\u5df2\u4f7f\u7528\u9ed8\u8ba4\u503c"));
    }

    private void notifyUser(String text) {
        message = text;
        expires = System.currentTimeMillis() + 3200;
    }

    private void persist(boolean changed) {
        if (!changed) return;
        try {
            storage.save(state);
        } catch (IOException failure) {
            notifyUser(local("Save failed", "\u4fdd\u5b58\u5931\u8d25"));
        }
    }

    void close() {
        persist(editor.release());
        editor.select(null);
        panel = null;
        buttons.clear();
    }

    void mouse(int x, int y, boolean left, boolean right, boolean wasLeft, boolean wasRight,
               int wheel, boolean shift, boolean free) {
        if (editor.active()) {
            editor.move(x, y, free);
            if (!left) persist(editor.release());
            return;
        }
        boolean press = left && !wasLeft;
        boolean secondary = right && !wasRight;
        if (panel != null) {
            for (Map.Entry<Action, Box> e : buttons.entrySet()) {
                if (e.getValue().contains(x, y)) {
                    Action action = e.getKey();
                    // Scrolling past the inspector must never import, export or reset a layout.
                    boolean adjustable = action.ordinal() >= Action.FONT.ordinal() && action.ordinal() <= Action.OPACITY.ordinal();
                    if (press || (adjustable && (secondary || wheel != 0))) {
                        act(action, secondary || wheel < 0 ? -1 : 1, shift);
                    }
                    return;
                }
            }
            if ((press || secondary) && !panel.contains(x, y)) panel = null;
            return;
        }
        if (secondary) {
            String id = editor.hit(x, y);
            if (id != null && !editor.selected().contains(id)) editor.select(id);
            int w = Math.min(width, 222), h = Math.min(height, 166);
            panel = new Box(x > width / 2 ? Math.min(width - w, 3) : Math.max(0, width - w - 3),
                    Math.max(0, Math.min(y - h / 2, height - h)), w, h);
            buttons.clear();
        } else if (press) {
            editor.press(x, y, shift);
        } else if (wheel != 0) {
            String id = editor.hit(x, y);
            if (id == null) return;
            if (!editor.selected().contains(id)) editor.select(id);
            act(Action.SCALE, wheel > 0 ? 1 : -1, false);
        }
    }

    void key(int code, boolean ctrl, boolean shift) {
        if (editor.active()) return;
        if (ctrl) {
            if (code == 44) act(shift ? Action.REDO : Action.UNDO, 1, false);
            if (code == 21) act(Action.REDO, 1, false);
            if (code == 18) act(Action.EXPORT, 1, false);
            if (code == 23) act(Action.IMPORT, 1, false);
            if (code == 211 && shift) act(Action.ALL, 1, false);
        } else {
            switch (code) {
                case 15: editor.next(); break;
                case 34: act(Action.GRID, 1, false); break;
                case 35: act(Action.HIDDEN, 1, false); break;
                case 38: act(Action.LOCKED, 1, false); break;
                case 211: act(Action.RESET, 1, false); break;
                case 203: persist(editor.nudge(-1, 0)); break;
                case 205: persist(editor.nudge(1, 0)); break;
                case 200: persist(editor.nudge(0, -1)); break;
                case 208: persist(editor.nudge(0, 1)); break;
                default: break;
            }
        }
    }

    private void act(Action action, int step, boolean clear) {
        switch (action) {
            case CLOSE: panel = null; return;
            case GRID: editor.cycleGrid(); return;
            case RESET: case ALL: persist(editor.reset(action == Action.ALL)); return;
            case UNDO: case REDO: persist(editor.history(action == Action.REDO)); return;
            case EXPORT: case IMPORT:
                try {
                    if (action == Action.EXPORT) {
                        storage.exportLayout(state);
                        notifyUser(local("Exported", "\u5df2\u5bfc\u51fa") + " hud-layout.json");
                    } else {
                        boolean changed = editor.replace(storage.importLayout());
                        notifyUser(local("Imported", "\u5df2\u5bfc\u5165") + " hud-layout.json");
                        persist(changed);
                    }
                } catch (IOException failure) {
                    notifyUser(local("Check hud-layout.json", "\u8bf7\u68c0\u67e5 hud-layout.json"));
                }
                return;
            default: break;
        }
        String id = editor.primary();
        if (id == null) return;
        Key key = Key.valueOf(action.name());
        HudStyle style = state.style(id);
        HudEditor.Item current = editor.items().get(id);
        HudStyle defaults = current == null ? HudStyle.DEFAULT : current.defaults;
        Integer value;
        switch (key) {
            case SCALE: value = style.percent() + step * 5; break;
            case FONT: value = style.get(key, defaults.get(key, 10)) + step; break;
            case RADIUS: value = style.get(key, 3) + step; break;
            case OPACITY: value = style.get(key, defaults.get(key, 100)) + step * 5; break;
            case ALIGN: value = Math.floorMod(style.get(key, defaults.get(key, 0)) + step, 3); break;
            case RGB:
                int index = 0;
                for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == style.get(key, -1)) index = i;
                value = COLORS[Math.floorMod(index + step, COLORS.length)];
                break;
            default: value = style.flag(key, defaults.flag(key, false)) ? 0 : 1;
        }
        persist(editor.change(key, clear ? null : value));
    }

    void draw(HudCanvas c, int mx, int my, int menuKey) {
        width = c.width;
        height = c.height;
        HudCanvas.Host host = c.host;
        for (Map.Entry<String, HudEditor.Item> entry : editor.items().entrySet()) {
            String id = entry.getKey();
            HudStyle style = state.style(id);
            boolean selected = editor.selected().contains(id);
            Box b = entry.getValue().box;
            int color = style.locked() ? 0xFFF2C94C : style.hidden() ? 0xFFA1A6B5 : selected ? FOCUS : 0xAA7C8CFF;
            border(host, b, color);
            if (selected && !style.locked() && editor.selected().size() == 1) {
                for (int x : new int[]{b.x, b.right()}) {
                    for (int y : new int[]{b.y, b.bottom()}) host.roundRect(x - 2, y - 2, 5, 5, 1, FOCUS);
                }
            }
        }
        if (editor.guideX() >= 0) host.rect(Math.min(width - 1, editor.guideX()), 0, 1, height, FOCUS);
        if (editor.guideY() >= 0) host.rect(0, Math.min(height - 1, editor.guideY()), width, 1, FOCUS);
        Box marquee = editor.marquee();
        if (marquee != null) {
            host.rect(marquee.x, marquee.y, marquee.width, marquee.height, 0x3372DEED);
            border(host, marquee, FOCUS);
        }
        String id = editor.primary();
        HudStyle style = state.style(id);
        HudEditor.Item current = editor.items().get(id);
        String hint = tr("gui.hud_editor.hint");
        if (current != null) {
            Box b = current.box;
            hint = tr("module." + HudVisibilityModel.moduleFor(id) + ".name")
                    + (editor.selected().size() > 1 ? " +" + (editor.selected().size() - 1) : "")
                    + "   " + b.x + ", " + b.y + "   " + b.width + " x " + b.height + "   " + style.percent() + "%"
                    + (style.locked() ? local("  Locked", "  \u9501\u5b9a") : "") + (style.hidden() ? local("  Hidden", "  \u9690\u85cf") : "")
                    + local("   RMB settings", "   \u53f3\u952e\u8bbe\u7f6e");
        }
        if (message != null && System.currentTimeMillis() < expires) hint = message;
        hint = "G " + editor.grid() + "px   " + hint + "   " + KeyNames.menuName(menuKey) + " " + tr("gui.close");
        int top = my >= height - 24 ? 3 : Math.max(0, height - 19);
        chip(host, hint, new Box(0, top, width, 16), 0xEE121620, FOCUS);
        if (panel != null) inspector(host, mx, my, style);
    }

    private static void border(HudCanvas.Host host, Box b, int color) {
        host.rect(b.x, b.y, b.width, 1, color);
        host.rect(b.x, b.bottom() - 1, b.width, 1, color);
        host.rect(b.x, b.y, 1, b.height, color);
        host.rect(b.right() - 1, b.y, 1, b.height, color);
    }

    private void inspector(HudCanvas.Host host, int mx, int my, HudStyle style) {
        host.roundRect(panel.x, panel.y, panel.width, panel.height, 5, 0xFA121620);
        buttons.clear();
        int w = (panel.width - 8) / 2;
        int h = (panel.height - 6) / 10;
        chip(host, local("L / R  +/-     Shift  inherit", "\u5de6 / \u53f3\u952e \u589e\u51cf   Shift \u6062\u590d\u7ee7\u627f"),
                new Box(panel.x, panel.y + 2, panel.width, h), 0x00121620, FOCUS);
        for (Action a : Action.values()) {
            int i = a.ordinal();
            Box b = new Box(panel.x + 4 + i % 2 * w, panel.y + 3 + (1 + i / 2) * h, w - 2, h - 1);
            buttons.put(a, b);
            int color = a == Action.RGB ? 0xFF000000 | style.get(Key.RGB, HudCanvas.INK) : HudCanvas.INK;
            chip(host, title(a, style), b, b.contains(mx, my) ? 0xFF434F80 : 0xFF21283A, color);
        }
    }

    private String title(Action a, HudStyle style) {
        switch (a) {
            case UNDO: return local("Undo", "\u64a4\u9500");
            case REDO: return local("Redo", "\u91cd\u505a");
            case RESET: return tr("setting.reset");
            case ALL: return local("Reset all", "\u5168\u90e8\u590d\u4f4d");
            case LOCKED: return style.locked() ? local("Unlock", "\u89e3\u9501") : local("Lock", "\u9501\u5b9a");
            case HIDDEN: return style.hidden() ? local("Show", "\u663e\u793a") : local("Hide", "\u9690\u85cf");
            case GRID: return local("Grid ", "\u7f51\u683c ") + editor.grid() + "px";
            case CLOSE: return tr("gui.done");
            case IMPORT: return local("Import", "\u5bfc\u5165");
            case EXPORT: return local("Export", "\u5bfc\u51fa");
            case SCALE: return tr("setting.scale") + "  " + style.percent() + "%";
            case RADIUS: return tr("setting.radius") + "  " + style.get(Key.RADIUS, 3);
            case RGB: return tr("setting.color") + "  " + (style.get(Key.RGB, -1) < 0 ? local("Auto", "\u81ea\u52a8")
                    : String.format(java.util.Locale.ROOT, "#%06X", style.get(Key.RGB, 0)));
            default: break;
        }
        Key key = Key.valueOf(a.name());
        int v = style.get(key, -1);
        String value = v < 0 ? local("Auto", "\u81ea\u52a8") : Integer.toString(v);
        if (key == Key.ALIGN) return local("Align ", "\u5bf9\u9f50 ") + (v < 0 ? value
                : v == 0 ? local("Left", "\u5de6") : v == 1 ? local("Center", "\u4e2d") : local("Right", "\u53f3"));
        if (key == Key.FONT) return tr("setting.font_size") + "  " + value;
        if (key == Key.OPACITY) return tr("setting.opacity") + "  " + value + (v < 0 ? "" : "%");
        return tr(key == Key.SHADOW ? "setting.shadow" : "setting.background")
                + "  " + (v < 0 ? value : v == 1 ? local("On", "\u5f00") : local("Off", "\u5173"));
    }

    private static void chip(HudCanvas.Host host, String s, Box b, int background, int color) {
        float size = Math.min(9, b.height - 2);
        if (size <= 0) return;
        s = HudCanvas.fit(host, s, size, b.width - 6);
        float length = host.hudWidth(s, size);
        int w = Math.min(b.width, Math.max(100, (int) length + 10));
        host.roundRect(b.x + (b.width - w) / 2f, b.y, w, b.height, 3, background);
        host.hudText(s, b.x + (b.width - length) / 2, b.y + (b.height - size) / 2, size, color, false);
    }

    private static String tr(String key) { return I18n.get().tr(key); }

    private static String local(String en, String zh) {
        return I18n.get().language() == Language.ZH_CN ? zh : en;
    }
}
