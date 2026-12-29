package dev.aac.core.ui;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudEditorStateTest {

    @Test
    void defaultsAreNullUntilPlaced() {
        HudEditorState s = new HudEditorState();
        assertNull(s.position(HudEditorState.WATERMARK));
        assertTrue(s.isEmpty());
        s.place(HudEditorState.WATERMARK, 10, 20, 30, 14, 400, 240);
        assertNotNull(s.position(HudEditorState.WATERMARK));
        assertEquals(10, s.position(HudEditorState.WATERMARK)[0]);
        assertEquals(20, s.position(HudEditorState.WATERMARK)[1]);
    }

    @Test
    void placeClampsInsideScreen() {
        HudEditorState s = new HudEditorState();
        s.place("w", -50, -20, 40, 20, 400, 240);
        assertEquals(0, s.position("w")[0]);
        assertEquals(0, s.position("w")[1]);
        s.place("w", 390, 230, 40, 20, 400, 240);
        assertEquals(360, s.position("w")[0]);
        assertEquals(220, s.position("w")[1]);
        // Screen smaller than the widget: clamp to 0.
        s.place("tiny", 5, 5, 80, 80, 40, 30);
        assertEquals(0, s.position("tiny")[0]);
        assertEquals(0, s.position("tiny")[1]);
    }

    @Test
    void dragTracksCursorOffset() {
        HudEditorState s = new HudEditorState();
        // Default position (100, 50), widget 40x20; press at (130, 60) => offset (30, 10).
        assertFalse(s.beginDrag("w", 90, 55, 100, 50, 40, 20));
        assertTrue(s.beginDrag("w", 130, 60, 100, 50, 40, 20));
        assertTrue(s.isDragging());
        assertEquals("w", s.dragging());
        assertTrue(s.drag(200, 120, 40, 20, 400, 240));
        assertEquals(170, s.position("w")[0]);
        assertEquals(110, s.position("w")[1]);
        s.endDrag();
        assertFalse(s.isDragging());
        assertFalse(s.drag(0, 0, 40, 20, 400, 240));
    }

    @Test
    void resetClearsPositions() {
        HudEditorState s = new HudEditorState();
        s.place("a", 1, 2, 10, 10, 400, 240);
        s.beginDrag("a", 1, 2, 0, 0, 10, 10);
        s.reset();
        assertTrue(s.isEmpty());
        assertNull(s.position("a"));
        assertFalse(s.isDragging());
    }

    @Test
    void serializationRoundTripsAndSkipsInvalidEntries() {
        HudEditorState s = new HudEditorState();
        s.place("alpha", 12, 34, 30, 12, 400, 240);
        s.place("beta", 56, 78, 30, 12, 400, 240);
        Map<String, Object> data = s.toMap();

        HudEditorState loaded = new HudEditorState();
        loaded.load(data);
        assertEquals(12, loaded.position("alpha")[0]);
        assertEquals(34, loaded.position("alpha")[1]);
        assertEquals(56, loaded.position("beta")[0]);
        assertEquals(78, loaded.position("beta")[1]);

        Map<String, Object> dirty = new LinkedHashMap<String, Object>();
        Map<String, Object> bad = new LinkedHashMap<String, Object>();
        bad.put("x", "not-a-number");
        bad.put("y", 5);
        dirty.put("bad", bad);
        dirty.put("notMap", "oops");
        Map<String, Object> partial = new LinkedHashMap<String, Object>();
        partial.put("x", 7);
        partial.put("y", 9);
        dirty.put("ok", partial);
        loaded.load(dirty);
        assertNull(loaded.position("bad"));
        assertNull(loaded.position("notMap"));
        assertEquals(7, loaded.position("ok")[0]);
        assertEquals(9, loaded.position("ok")[1]);

        loaded.load(null);
        assertTrue(loaded.isEmpty());
    }

    @Test
    void newHudWidgetIdsKeepTheirLayoutThroughSerialization() {
        assertEquals("clock", HudEditorState.CLOCK);
        assertEquals("compass", HudEditorState.COMPASS);
        assertEquals("reach_display", HudEditorState.REACH_DISPLAY);
        assertEquals("duel_info", HudEditorState.DUEL_INFO);
        assertEquals("friends", HudEditorState.FRIENDS);

        HudEditorState state = new HudEditorState();
        state.place(HudEditorState.CLOCK, 10, 11, 48, 12, 400, 240);
        state.place(HudEditorState.COMPASS, 12, 31, 64, 12, 400, 240);
        state.place(HudEditorState.REACH_DISPLAY, 90, 42, 72, 12, 400, 240);
        state.place(HudEditorState.DUEL_INFO, 100, 60, 120, 38, 400, 240);
        state.place(HudEditorState.FRIENDS, 130, 100, 100, 104, 400, 240);
        HudEditorState restored = new HudEditorState();
        restored.load(state.toMap());
        assertEquals(state.toMap(), restored.toMap());
    }

    @Test
    void snapshotIsDefensiveCopy() {
        HudEditorState s = new HudEditorState();
        s.place("w", 5, 6, 10, 10, 400, 240);
        int[] p = s.snapshot().get("w");
        p[0] = 999;
        assertEquals(5, s.position("w")[0]);
    }
}
