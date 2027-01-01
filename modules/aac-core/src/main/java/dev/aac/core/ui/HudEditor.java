package dev.aac.core.ui;

import dev.aac.core.modules.hud.HudLayout.Box;
import dev.aac.core.ui.HudStyle.Key;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Pointer gestures operate on a snapshot of measured boxes, independent of frame rate. */
public final class HudEditor {
    private static final int HISTORY = 64;

    public static final class Item {
        public final Box box;
        final int width, height, offsetX, offsetY;
        public final HudStyle defaults;

        public Item(Box box, int width, int height, int offsetX, int offsetY) {
            this(box, width, height, offsetX, offsetY, HudStyle.DEFAULT);
        }

        public Item(Box box, int width, int height, int offsetX, int offsetY, HudStyle defaults) {
            this.defaults = defaults;
            this.box = box;
            this.width = width;
            this.height = height;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
        }
    }

    private final HudEditorState state;
    private final Deque<Map<String, Object>> undo = new ArrayDeque<>();
    private final Deque<Map<String, Object>> redo = new ArrayDeque<>();
    private final Set<String> selection = new LinkedHashSet<>();
    private final Set<String> priorSelection = new LinkedHashSet<>();
    private final Map<String, Item> frame = new LinkedHashMap<>();
    private final Map<String, Item> moving = new LinkedHashMap<>();
    private final Map<String, Box> peers = new LinkedHashMap<>();
    private final HudDragModel drag = new HudDragModel();
    private Map<String, Object> before;
    private Box bounds, marquee;
    private int startX, startY, cornerX, cornerY, startScale;
    private int screenW, screenH;
    private int guideX = -1, guideY = -1;
    private int grid = 1;

    public HudEditor(HudEditorState state) {
        this.state = state;
    }

    public void beginFrame(int width, int height) {
        screenW = width;
        screenH = height;
        frame.clear();
    }

    public void register(String id, Item item) { frame.put(id, item); }
    public Map<String, Item> items() { return Collections.unmodifiableMap(frame); }
    public Set<String> selected() { return Collections.unmodifiableSet(selection); }
    public Box marquee() { return marquee; }
    public int guideX() { return guideX; }
    public int guideY() { return guideY; }
    public boolean active() { return before != null || marquee != null; }
    public int grid() { return grid; }
    public void cycleGrid() { grid = grid == 1 ? 4 : grid == 4 ? 8 : 1; }

    public String primary() {
        return selection.isEmpty() ? null : selection.iterator().next();
    }

    public String hit(int x, int y) {
        String hit = null;
        for (Map.Entry<String, Item> e : frame.entrySet()) {
            if (e.getValue().box.contains(x, y)) hit = e.getKey();
        }
        return hit;
    }

    public void select(String id) {
        selection.clear();
        if (frame.containsKey(id)) selection.add(id);
    }

    public void next() {
        String id = primary();
        boolean next = false;
        for (String candidate : frame.keySet()) {
            if (next) {
                select(candidate);
                return;
            }
            next = candidate.equals(id);
        }
        if (!frame.isEmpty()) select(frame.keySet().iterator().next());
    }

    public void press(int x, int y, boolean additive) {
        if (active()) return;
        startX = x;
        startY = y;
        String id = primary();
        Item item = frame.get(id);
        if (!additive && selection.size() == 1 && item != null && !state.style(id).locked()) {
            Box b = item.box;
            cornerX = side(x, b.x, b.right());
            cornerY = side(y, b.y, b.bottom());
            if (cornerX != 0 && cornerY != 0) {
                moving.put(id, item);
                startScale = state.style(id).percent();
                before = state.toMap();
                return;
            }
        }
        cornerX = cornerY = 0;
        id = hit(x, y);
        if (id == null) {
            if (!additive) selection.clear();
            priorSelection.clear();
            priorSelection.addAll(selection);
            marquee = new Box(x, y, 0, 0);
        } else if (additive) {
            if (!selection.remove(id)) selection.add(id);
        } else {
            if (!selection.contains(id)) select(id);
            if (state.style(id).locked()) return;
            collect();
            drag.begin(id, bounds.x, bounds.y, x, y);
            before = state.toMap();
        }
    }

    private static int side(int p, int min, int max) {
        int distance = Math.min(4, (max - min) / 3);
        return Math.abs(p - min) <= distance ? -1 : Math.abs(p - max) <= distance ? 1 : 0;
    }

    private void collect() {
        moving.clear();
        peers.clear();
        int left = screenW, top = screenH, right = 0, bottom = 0;
        for (Map.Entry<String, Item> e : frame.entrySet()) {
            String id = e.getKey();
            Box b = e.getValue().box;
            if (selection.contains(id) && !state.style(id).locked()) {
                moving.put(id, e.getValue());
                left = Math.min(left, b.x);
                top = Math.min(top, b.y);
                right = Math.max(right, b.right());
                bottom = Math.max(bottom, b.bottom());
            } else {
                peers.put(id, b);
            }
        }
        bounds = new Box(left, top, right - left, bottom - top);
    }

    public void move(int x, int y, boolean free) {
        if (marquee != null) {
            marquee = new Box(Math.min(startX, x), Math.min(startY, y), Math.abs(x - startX), Math.abs(y - startY));
            selection.clear();
            selection.addAll(priorSelection);
            for (Map.Entry<String, Item> e : frame.entrySet()) {
                Box b = e.getValue().box;
                if (b.right() >= marquee.x && b.x <= marquee.right()
                        && b.bottom() >= marquee.y && b.y <= marquee.bottom()) selection.add(e.getKey());
            }
            return;
        }
        if (before == null) return;
        guideX = guideY = -1;
        if (x == startX && y == startY) {
            state.load(before);
        } else if (drag.dragging()) {
            HudDragModel.Result raw = drag.drag(x, y, bounds.width, bounds.height, screenW, screenH, 0);
            int px = raw.x, py = raw.y;
            if (!free) {
                int[] sx = HudSnapModel.align(px, bounds.width, screenW, grid, peers.values(), true);
                int[] sy = HudSnapModel.align(py, bounds.height, screenH, grid, peers.values(), false);
                px = sx[0];
                py = sy[0];
                guideX = sx[1];
                guideY = sy[1];
            }
            translate(px - bounds.x, py - bounds.y);
        } else {
            resize(x, y);
        }
    }

    private void translate(int dx, int dy) {
        for (Map.Entry<String, Item> e : moving.entrySet()) {
            Item item = e.getValue();
            state.store(e.getKey(), item.box.x + dx - item.offsetX, item.box.y + dy - item.offsetY);
        }
    }

    private void resize(int x, int y) {
        String id = primary();
        Item item = moving.get(id);
        Box b = item.box;
        int fixedX = cornerX < 0 ? b.right() : b.x;
        int fixedY = cornerY < 0 ? b.bottom() : b.y;
        int availableW = cornerX < 0 ? fixedX : screenW - fixedX;
        int availableH = cornerY < 0 ? fixedY : screenH - fixedY;
        // Project the pointer delta onto the diagonal to preserve aspect ratio.
        double delta = (x - startX) * cornerX * (double) item.width + (y - startY) * cornerY * (double) item.height;
        double squared = (double) item.width * item.width + (double) item.height * item.height;
        int requested = startScale + (int) Math.round(100 * delta / squared);
        int limit = (int) Math.floor(100 * Math.min(availableW / (double) item.width, availableH / (double) item.height));
        int scale = Key.SCALE.clamp(Math.min(requested, Math.max(startScale, limit)));
        if (scale == startScale) {
            state.load(before);
            return;
        }
        int width = Math.round(item.width * scale / 100f);
        int height = Math.round(item.height * scale / 100f);
        int left = cornerX < 0 ? fixedX - width : fixedX;
        int top = cornerY < 0 ? fixedY - height : fixedY;
        state.store(id, Math.max(0, left) - item.offsetX, Math.max(0, top) - item.offsetY);
        state.style(id, state.style(id).with(Key.SCALE, scale));
    }

    public boolean release() {
        boolean changed = before != null && record(before);
        before = null;
        marquee = null;
        moving.clear();
        drag.end();
        guideX = guideY = -1;
        return changed;
    }

    public boolean nudge(int dx, int dy) {
        if (active()) return false;
        collect();
        if (moving.isEmpty()) return false;
        dx = Math.max(-bounds.x, Math.min(dx * grid, screenW - bounds.right()));
        dy = Math.max(-bounds.y, Math.min(dy * grid, screenH - bounds.bottom()));
        if (dx == 0 && dy == 0) return false;
        Map<String, Object> old = state.toMap();
        translate(dx, dy);
        // Multiple key events may be drained before the next rendered frame.
        for (Map.Entry<String, Item> e : moving.entrySet()) {
            Item item = e.getValue();
            Box b = item.box;
            Box shifted = new Box(b.x + dx, b.y + dy, b.width, b.height);
            register(e.getKey(), new Item(shifted, item.width, item.height, item.offsetX, item.offsetY, item.defaults));
        }
        return record(old);
    }

    public boolean change(Key key, Integer value) {
        if (active()) return false;
        Map<String, Object> old = state.toMap();
        for (String id : selection) {
            HudStyle style = state.style(id);
            if (!style.locked() || key == Key.LOCKED) state.style(id, style.with(key, value));
        }
        return record(old);
    }

    public boolean reset(boolean all) {
        if (active()) return false;
        Map<String, Object> old = state.toMap();
        if (all) state.reset();
        else for (String id : selection) state.reset(id);
        return record(old);
    }

    public boolean replace(Map<String, Object> validated) {
        if (active()) return false;
        Map<String, Object> old = state.toMap();
        state.load(validated);
        return record(old);
    }

    private boolean record(Map<String, Object> old) {
        if (old.equals(state.toMap())) return false;
        if (undo.size() == HISTORY) undo.removeLast();
        undo.push(old);
        redo.clear();
        return true;
    }

    public boolean history(boolean forward) {
        Deque<Map<String, Object>> from = forward ? redo : undo;
        if (active() || from.isEmpty()) return false;
        (forward ? undo : redo).push(state.toMap());
        state.load(from.pop());
        return true;
    }
}
