package dev.aac.core.ui;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Game-independent state of the draggable HUD layout. Each widget has a top-left position in
 * scaled GUI coordinates; unknown widgets fall back to the defaults supplied by the renderer.
 * The state serializes to a flat {@code Map<String, Object>} ({"widgetId": {x, y}}) so it can
 * be stored with the existing JSON helpers.
 */
public final class HudEditorState {
    public static final String WATERMARK = "watermark";
    public static final String COORDS = "coords";
    public static final String POTIONS = "potions";
    public static final String ARMOR = "armor";
    public static final String ARRAYLIST = "arraylist";
    public static final String KEYSTROKES = "keystrokes";
    public static final String TARGET_INFO = "target_info";
    public static final String RADAR = "radar";
    public static final String CLOCK = "clock";
    public static final String COMPASS = "compass";
    public static final String REACH_DISPLAY = "reach_display";
    public static final String DUEL_INFO = "duel_info";
    public static final String FRIENDS = "friends";

    private final Map<String, int[]> positions = new LinkedHashMap<String, int[]>();
    private String dragging;

    /** Returns the stored position of a widget, or null when it still uses its default. */
    public int[] position(String widgetId) {
        int[] p = widgetId == null ? null : positions.get(widgetId);
        return p == null ? null : new int[] {p[0], p[1]};
    }

    /** Places a widget at the given coordinates, clamped so it stays partly on screen. */
    public void place(String widgetId, int x, int y, int widgetW, int widgetH, int screenW, int screenH) {
        if (widgetId == null) return;
        int maxX = Math.max(0, screenW - Math.max(8, widgetW));
        int maxY = Math.max(0, screenH - Math.max(8, widgetH));
        int cx = x < 0 ? 0 : (x > maxX ? maxX : x);
        int cy = y < 0 ? 0 : (y > maxY ? maxY : y);
        positions.put(widgetId, new int[] {cx, cy});
    }

    /** Starts dragging a widget if the point is inside its rectangle (default position provided). */
    public boolean beginDrag(String widgetId, int px, int py, int defX, int defY, int widgetW, int widgetH) {
        int[] p = positions.get(widgetId);
        int x = p == null ? defX : p[0];
        int y = p == null ? defY : p[1];
        if (px >= x && px <= x + widgetW && py >= y && py <= y + widgetH) {
            dragging = widgetId;
            dragOffsetX = px - x;
            dragOffsetY = py - y;
            return true;
        }
        return false;
    }

    private int dragOffsetX;
    private int dragOffsetY;

    /** Updates the dragged widget for a cursor position; returns true when a drag is active. */
    public boolean drag(int px, int py, int widgetW, int widgetH, int screenW, int screenH) {
        if (dragging == null) return false;
        place(dragging, px - dragOffsetX, py - dragOffsetY, widgetW, widgetH, screenW, screenH);
        return true;
    }

    /** Ends the current drag (idempotent). */
    public void endDrag() {
        dragging = null;
    }

    public String dragging() {
        return dragging;
    }

    public boolean isDragging() {
        return dragging != null;
    }

    /** Clears all custom positions, restoring the renderer defaults. */
    public void reset() {
        positions.clear();
        dragging = null;
    }

    public boolean isEmpty() {
        return positions.isEmpty();
    }

    /** Serializes positions to {"id": {"x": int, "y": int}} for storage. */
    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        for (Map.Entry<String, int[]> e : positions.entrySet()) {
            Map<String, Object> pos = new LinkedHashMap<String, Object>();
            pos.put("x", Integer.valueOf(e.getValue()[0]));
            pos.put("y", Integer.valueOf(e.getValue()[1]));
            out.put(e.getKey(), pos);
        }
        return out;
    }

    /** Loads positions from a map produced by {@link #toMap()}; invalid entries are skipped. */
    @SuppressWarnings("unchecked")
    public void load(Map<String, Object> in) {
        positions.clear();
        dragging = null;
        if (in == null) return;
        for (Map.Entry<String, Object> e : in.entrySet()) {
            if (e.getKey() == null || !(e.getValue() instanceof Map)) continue;
            Map<String, Object> pos = (Map<String, Object>) e.getValue();
            Object x = pos.get("x");
            Object y = pos.get("y");
            if (x instanceof Number && y instanceof Number) {
                positions.put(e.getKey(), new int[] {((Number) x).intValue(), ((Number) y).intValue()});
            }
        }
    }

    /** Unmodifiable snapshot of the stored positions (widget id -> {x, y}). */
    public Map<String, int[]> snapshot() {
        Map<String, int[]> out = new LinkedHashMap<String, int[]>();
        for (Map.Entry<String, int[]> e : positions.entrySet()) {
            out.put(e.getKey(), new int[] {e.getValue()[0], e.getValue()[1]});
        }
        return Collections.unmodifiableMap(out);
    }
}
