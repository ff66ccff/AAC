package dev.aac.game;

import dev.aac.core.modules.hud.HudLayout.Anchor;
import dev.aac.core.modules.hud.HudLayout.Box;
import dev.aac.core.ui.HudEditor;
import dev.aac.core.ui.HudEditorState;
import dev.aac.core.ui.HudStyle;
import dev.aac.core.ui.HudStyle.Key;
import dev.aac.core.ui.HudWidgetRegistry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/** One measured HUD pass. Drawing, hit testing and resize all use the same outer box. */
final class HudCanvas {
    interface Host {
        void rect(float x, float y, float w, float h, int color);
        void roundRect(float x, float y, float w, float h, float radius, int color);
        void line(float x, float y, float x2, float y2, int color, float thickness);
        void disc(float cx, float cy, float radius, boolean filled, int color);
        float hudWidth(String text, float size);
        void hudText(String text, float x, float y, float size, int color, boolean shadow);
    }

    static final int ACCENT = 0xFF7C8CFF;
    static final int INK = 0xFFF2F4FA;
    static final int PANEL = 0xB0121620;
    final Host host;
    final HudEditorState state;
    final HudEditor editor;
    final int width, height;
    private final Map<String, Box> placed = new LinkedHashMap<>();

    HudCanvas(Host host, HudEditorState state, HudEditor editor, int width, int height) {
        this.host = host;
        this.state = state;
        this.editor = editor;
        this.width = width;
        this.height = height;
        if (editor != null) editor.beginFrame(width, height);
    }

    boolean drawn(String id) { return placed.containsKey(id); }

    /** Avoid stacking untouched defaults on top of each other, without moving manual placements. */
    private Box free(Box initial) {
        Box first = column(initial, initial.x, initial.y);
        if (first != null) return first;
        // Try an adjacent column when a long list occupies the original one.
        for (Box other : placed.values()) {
            Box right = column(initial, other.right() + 3, 4);
            if (right != null) return right;
            Box left = column(initial, other.x - initial.width - 3, 4);
            if (left != null) return left;
        }
        return initial;
    }

    private Box column(Box size, int x, int y) {
        if (x < 0 || x + size.width > width) return null;
        while (y + size.height <= height) {
            int next = y;
            for (Box b : placed.values()) {
                if (x < b.right() + 3 && x + size.width + 3 > b.x
                        && y < b.bottom() + 3 && y + size.height + 3 > b.y) next = Math.max(next, b.bottom() + 3);
            }
            if (next == y) return new Box(x, y, size.width, size.height);
            y = next;
        }
        return null;
    }

    Widget widget(String id, Anchor anchor, int dx, int dy) {
        return new Widget(id, anchor, dx, dy);
    }

    final class Widget {
        final String id;
        final HudStyle style;
        final Anchor anchor;
        final int dx, dy;
        final float zoom;
        private HudStyle defaults;
        int color = INK;
        boolean background = true, shadow = true;
        double opacity = 1;
        float font;
        int align;
        int w, h;
        Box box;

        Widget(String id, Anchor anchor, int dx, int dy) {
            this.id = id;
            this.style = state.style(id);
            this.anchor = anchor;
            this.dx = dx;
            this.dy = dy;
            zoom = style.percent() / 100f;
            if (HudEditorState.KEYSTROKES.equals(id) || HudEditorState.RADAR.equals(id)) {
                align = style.get(Key.ALIGN, 1);
                return;
            }
            align = style.get(Key.ALIGN, anchor == Anchor.TOP_RIGHT || anchor == Anchor.BOTTOM_RIGHT
                    || anchor == Anchor.MIDDLE_RIGHT ? 2 : anchor == Anchor.TOP_CENTER
                    || anchor == Anchor.BOTTOM_CENTER ? 1 : 0);
        }

        Widget paint(int size, double scale, int argb, boolean bg, boolean shade, double alpha) {
            int reference = HudEditorState.SCOREBOARD.equals(id) ? 9 : 10;
            if (editor != null) {
                defaults = HudStyle.defaults(size, bg, shade, (int) Math.round(100 * alpha), align);
            }
            font = OverlayRenderer.hudTextSize(style.get(Key.FONT, size), reference, scale);
            color = argb;
            background = style.flag(Key.BACKGROUND, bg);
            shadow = style.flag(Key.SHADOW, shade);
            opacity = style.get(Key.OPACITY, (int) Math.round(alpha * 100)) / 100.0;
            if (editor != null) opacity = Math.max(0.28, opacity) * (style.hidden() ? 0.55 : 1);
            return this;
        }

        void place(int naturalWidth, int naturalHeight) {
            w = Math.max(1, naturalWidth);
            h = Math.max(1, naturalHeight);
            int bw = Math.round(w * zoom);
            int bh = Math.round(h * zoom);
            HudWidgetRegistry.Widget meta = HudWidgetRegistry.byId(id);
            boolean autoPlace = anchor == meta.anchor && state.position(id) == null;
            Box p;
            if (autoPlace) {
                int left = meta.defaultX;
                int top = meta.defaultY;
                if (anchor == Anchor.TOP_RIGHT || anchor == Anchor.BOTTOM_RIGHT) left += width - bw;
                if (anchor == Anchor.TOP_CENTER) left = (width - bw) / 2;
                if (anchor == Anchor.BOTTOM_RIGHT || anchor == Anchor.BOTTOM_LEFT) {
                    top += height + meta.defaultHeight - bh;
                }
                int signX = anchor == Anchor.TOP_RIGHT || anchor == Anchor.BOTTOM_RIGHT ? -1 : 1;
                int signY = anchor == Anchor.BOTTOM_LEFT || anchor == Anchor.BOTTOM_RIGHT ? -1 : 1;
                p = new Box(left + signX * dx, top + signY * dy, bw, bh);
            } else {
                p = OverlayRenderer.placeWidget(state, id, width, height, bw, bh, 0, 0, anchor, dx, dy);
            }
            box = new Box(Math.max(0, Math.min(width - bw, p.x)), Math.max(0, Math.min(height - bh, p.y)), bw, bh);
            if (autoPlace && dx == 0 && dy == 0) box = free(box);
            placed.put(id, box);
            if (editor != null) editor.register(id, new HudEditor.Item(box, w, h, dx, dy, defaults));
        }

        int ink(int argb) {
            return (argb & 0xFF000000) | style.get(Key.RGB, argb & 0xFFFFFF);
        }

        int faded(int argb) { return OverlayRenderer.applyOpacity(argb, opacity); }

        float x(float local) { return box.x + local * zoom; }
        float y(float local) { return box.y + local * zoom; }

        void fill(float x, float y, float width, float height, float radius, int argb) {
            if (radius > 0) host.roundRect(x(x), y(y), width * zoom, height * zoom, radius * zoom, faded(argb));
            else host.rect(x(x), y(y), width * zoom, height * zoom, faded(argb));
        }

        void plate() {
            if (background) fill(0, 0, w, h, style.get(Key.RADIUS, 3), PANEL);
        }

        void stroke(float x, float y, float x2, float y2, int argb) {
            host.line(x(x), y(y), x(x2), y(y2), faded(argb), Math.max(1, zoom));
        }

        void label(String s, float left, float top, float size, int argb) {
            host.hudText(s, x(left), y(top), size * zoom, faded(argb), shadow);
        }

        float aligned(float start, float available, float used) {
            return start + Math.max(0, available - used) * align / 2f;
        }

        void rows(List<String> lines, int minimum) {
            rows(lines, minimum, i -> color, false);
        }

        /** A single padded panel and consistent baseline for every text/list widget. */
        void rows(List<String> lines, int minimum, IntUnaryOperator colors, boolean icons) {
            if (lines.isEmpty()) return;
            int lineHeight = Math.max(OverlayRenderer.hudLineHeight(font), (int) Math.ceil(font * 1.2f + 1));
            int count = Math.min(lines.size(), Math.max(1, (int) ((height / zoom - 4) / lineHeight)));
            int icon = icons ? Math.max(6, Math.round(font)) + 3 : 0;
            int max = Math.max(1, (int) (width / zoom) - 12 - icon);
            String[] text = new String[count];
            float[] lengths = new float[count];
            int widest = Math.min(minimum, max + 12 + icon);
            for (int i = 0; i < count; i++) {
                String value = lines.get(i);
                if (i == count - 1 && count < lines.size()) value = "+" + (lines.size() - count + 1);
                text[i] = fit(host, value, font, max);
                lengths[i] = host.hudWidth(text[i], font) + icon;
                widest = Math.max(widest, (int) Math.ceil(lengths[i]) + 12);
            }
            place(widest, lineHeight * count + 4);
            plate();
            for (int i = 0; i < count; i++) {
                int tint = ink(colors.applyAsInt(i));
                int top = 2 + i * lineHeight;
                float left = aligned(6, w - 12, lengths[i]);
                fill(align == 2 ? w - 3 : 1, top, 2, lineHeight, 1, tint);
                if (icons) fill(left, top + (lineHeight - icon + 3) / 2f, icon - 3, icon - 3, 2, tint);
                label(text[i], left + icon, top + (lineHeight - font) / 2f, font, tint);
            }
        }
    }

    static String fit(Host host, String value, float size, float width) {
        if (value == null || width <= 0) return "";
        if (host.hudWidth(value, size) <= width) return value;
        if (host.hudWidth("...", size) > width) return "";
        int lo = 0, hi = value.codePointCount(0, value.length());
        while (lo + 1 < hi) {
            int mid = (lo + hi) / 2;
            if (host.hudWidth(value.substring(0, value.offsetByCodePoints(0, mid)) + "...", size) <= width) lo = mid;
            else hi = mid;
        }
        return value.substring(0, value.offsetByCodePoints(0, lo)) + "...";
    }
}
