package dev.aac.core.ui;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HudWidgetLayoutTest {
    @Test
    void resolvesOrdinaryWidgetsFromTopLeftDefaults() {
        assertArrayEquals(new int[] {4, 6}, HudWidgetLayout.resolve(
                HudEditorState.WATERMARK, 4, 6, 40, 14, 400, 240, null));
        assertArrayEquals(new int[] {12, 18}, HudWidgetLayout.resolve(
                "unknown", 12, 18, 20, 20, 400, 240, null));
    }

    @Test
    void resolvesRightAnchoredWidgetsFromRightEdgeDefaults() {
        assertArrayEquals(new int[] {320, 4}, HudWidgetLayout.resolve(
                HudEditorState.ARRAYLIST, 0, 4, 80, 12, 400, 240, null));
        assertArrayEquals(new int[] {320, 8}, HudWidgetLayout.resolve(
                HudEditorState.ARMOR, 4, 8, 80, 12, 400, 240, null));
        assertArrayEquals(new int[] {332, 176}, HudWidgetLayout.resolve(
                HudEditorState.RADAR, -4, 176, 64, 64, 400, 240, null));
    }

    @Test
    void resolvesKeystrokesFromBottomEdgeDefault() {
        assertArrayEquals(new int[] {4, 86}, HudWidgetLayout.resolve(
                HudEditorState.KEYSTROKES, 4, -80, 56, 74, 400, 240, null));
    }

    @Test
    void resolvesStoredPositionsAndClampsToScreen() {
        HudEditorState stored = new HudEditorState();
        Map<String, Object> saved = new LinkedHashMap<String, Object>();
        saved.put("inside", position(100, 50));
        saved.put("negative", position(-20, -30));
        saved.put("large", position(999, 999));
        stored.load(saved);

        assertArrayEquals(new int[] {100, 50}, HudWidgetLayout.resolveStored(
                stored, "inside", 40, 20, 400, 240));
        assertArrayEquals(new int[] {0, 0}, HudWidgetLayout.resolveStored(
                stored, "negative", 40, 20, 400, 240));
        assertArrayEquals(new int[] {360, 220}, HudWidgetLayout.resolveStored(
                stored, "large", 40, 20, 400, 240));
        assertNull(HudWidgetLayout.resolveStored(stored, "missing", 40, 20, 400, 240));
        assertNull(HudWidgetLayout.resolveStored(null, "inside", 40, 20, 400, 240));
        assertArrayEquals(new int[] {0, 0}, HudWidgetLayout.resolve(
                "inside", 1, 2, 80, 80, 40, 30, stored));
    }

    private static Map<String, Object> position(int x, int y) {
        Map<String, Object> position = new LinkedHashMap<String, Object>();
        position.put("x", Integer.valueOf(x));
        position.put("y", Integer.valueOf(y));
        return position;
    }
}
