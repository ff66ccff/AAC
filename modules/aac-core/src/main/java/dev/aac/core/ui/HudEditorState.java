package dev.aac.core.ui;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Game-independent state of the draggable HUD layout. Each widget has a top-left position in
 * scaled GUI coordinates; unknown widgets fall back to the defaults supplied by the renderer.
 * The state serializes to a flat {@code Map<String, Object>} with optional x/y and style fields so it can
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
    public static final String SCOREBOARD = "scoreboard";

    private final Map<String, HudStyle> styles = new LinkedHashMap<>();
    private final Map<String, int[]> positions = new LinkedHashMap<String, int[]>();
    private final HudDragModel pointer = new HudDragModel();

    public HudStyle style(String id) {
        return styles.getOrDefault(id, HudStyle.DEFAULT);
    }

    public void style(String id, HudStyle value) {
        if (value == null || value == HudStyle.DEFAULT) styles.remove(id);
        else styles.put(id, value);
    }

    /** Store the base before profile offsets, which may put the base outside the screen. */
    void store(String id, int x, int y) {
        positions.put(id, new int[] {x, y});
    }

    public void reset(String id) {
        positions.remove(id);
        styles.remove(id);
        if (id != null && id.equals(dragging())) endDrag();
    }

    /** Returns the stored position of a widget, or null when it still uses its default. */
    public int[] position(String widgetId) {
        int[] p = widgetId == null ? null : positions.get(widgetId);
        return p == null ? null : new int[] {p[0], p[1]};
    }

    /** Places a widget at the given coordinates, clamped so it stays partly on screen. */
    public void place(String widgetId, int x, int y, int widgetW, int widgetH, int screenW, int screenH) {
        if (widgetId == null || style(widgetId).locked()) return;
        int maxX = Math.max(0, screenW - Math.max(8, widgetW));
        int maxY = Math.max(0, screenH - Math.max(8, widgetH));
        int cx = x < 0 ? 0 : (x > maxX ? maxX : x);
        int cy = y < 0 ? 0 : (y > maxY ? maxY : y);
        store(widgetId, cx, cy);
    }

    /** Starts dragging a widget if the point is inside its rectangle (default position provided). */
    public boolean beginDrag(String widgetId, int px, int py, int defX, int defY, int widgetW, int widgetH) {
        if (widgetId == null || style(widgetId).locked()) return false;
        int[] p = positions.get(widgetId);
        int x = p == null ? defX : p[0];
        int y = p == null ? defY : p[1];
        if (px >= x && px <= x + widgetW && py >= y && py <= y + widgetH) {
            pointer.begin(widgetId, x, y, px, py);
            return true;
        }
        return false;
    }

    public boolean drag(int px, int py, int widgetW, int widgetH, int screenW, int screenH) {
        if (!pointer.dragging()) return false;
        HudDragModel.Result result = pointer.drag(px, py, widgetW, widgetH, screenW, screenH, 0);
        place(dragging(), result.x, result.y, widgetW, widgetH, screenW, screenH);
        return true;
    }

    public void endDrag() { pointer.end(); }
    public String dragging() { return pointer.activeId(); }
    public boolean isDragging() { return pointer.dragging(); }

    public void reset() {
        positions.clear();
        styles.clear();
        endDrag();
    }

    public boolean isEmpty() {
        return positions.isEmpty() && styles.isEmpty();
    }

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        for (String id : positions.keySet()) out.put(id, entry(id));
        for (String id : styles.keySet()) out.putIfAbsent(id, entry(id));
        return out;
    }

    private Map<String, Object> entry(String id) {
        Map<String, Object> data = new LinkedHashMap<>();
        int[] pos = positions.get(id);
        if (pos != null) {
            data.put("x", pos[0]);
            data.put("y", pos[1]);
        }
        if (styles.containsKey(id)) data.put("style", styles.get(id).values());
        return data;
    }

    /** Retain the forgiving in-memory loader for legacy callers. File imports use strict validation. */
    public void load(Map<String, Object> in) {
        reset();
        if (in == null) return;
        for (Map.Entry<String, Object> e : in.entrySet()) {
            try {
                readEntry(e.getKey(), e.getValue());
            } catch (IllegalArgumentException invalid) {
                // Ignore the whole invalid entry.
            }
        }
    }

    void readEntry(String id, Object value) {
        if (id == null || !(value instanceof Map)) throw new IllegalArgumentException("Invalid widget");
        Map<?, ?> item = (Map<?, ?>) value;
        boolean positioned = item.containsKey("x") || item.containsKey("y");
        boolean styled = item.containsKey("style");
        int fields = (positioned ? 2 : 0) + (styled ? 1 : 0);
        if (fields == 0 || item.size() != fields || (styled && !(item.get("style") instanceof Map))) {
            throw new IllegalArgumentException("Invalid widget fields");
        }
        HudStyle style = styled ? HudStyle.parse((Map<?, ?>) item.get("style")) : HudStyle.DEFAULT;
        if (positioned) store(id, HudStyle.integer(item.get("x")), HudStyle.integer(item.get("y")));
        style(id, style);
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
