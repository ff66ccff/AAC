package dev.aac.core.ui;

import dev.aac.core.modules.hud.HudLayout;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HudWidgetRegistryTest {
    private static final List<String> EXPECTED_IDS = Arrays.asList(
            HudEditorState.WATERMARK, HudEditorState.COORDS, HudEditorState.POTIONS,
            HudEditorState.ARMOR, HudEditorState.ARRAYLIST, HudEditorState.TARGET_INFO,
            HudEditorState.RADAR, HudEditorState.KEYSTROKES);

    @Test
    void allAndIdsUseStableOrderAndTranslationKeys() {
        List<HudWidgetRegistry.Widget> widgets = HudWidgetRegistry.all();
        assertEquals(8, widgets.size());
        assertEquals(EXPECTED_IDS, HudWidgetRegistry.ids());
        for (int i = 0; i < widgets.size(); i++) {
            assertEquals(EXPECTED_IDS.get(i), widgets.get(i).id);
            assertEquals("hud.widget." + EXPECTED_IDS.get(i), widgets.get(i).translationKey);
            assertSame(widgets.get(i), HudWidgetRegistry.byId(EXPECTED_IDS.get(i)));
        }
    }

    @Test
    void defaultsMatchRendererPositionsAndSizes() {
        assertWidget(HudEditorState.WATERMARK, 4, 4, 40, 14, HudLayout.Anchor.TOP_LEFT);
        assertWidget(HudEditorState.COORDS, 4, 20, 120, 12, HudLayout.Anchor.TOP_LEFT);
        assertWidget(HudEditorState.POTIONS, 4, 36, 80, 12, HudLayout.Anchor.TOP_LEFT);
        assertWidget(HudEditorState.ARMOR, 0, 20, 80, 12, HudLayout.Anchor.TOP_RIGHT);
        assertWidget(HudEditorState.ARRAYLIST, 0, 4, 80, 12, HudLayout.Anchor.TOP_RIGHT);
        assertWidget(HudEditorState.TARGET_INFO, 0, 4, 120, 28, HudLayout.Anchor.TOP_CENTER);
        assertWidget(HudEditorState.RADAR, -4, -68, 64, 64, HudLayout.Anchor.BOTTOM_RIGHT);
        assertWidget(HudEditorState.KEYSTROKES, 4, -80, 56, 74, HudLayout.Anchor.BOTTOM_LEFT);
    }

    @Test
    void byIdReturnsNullForUnknownIds() {
        assertNull(HudWidgetRegistry.byId("missing"));
        assertNull(HudWidgetRegistry.byId(null));
    }

    @Test
    void registryListsCannotBeModified() {
        assertThrows(UnsupportedOperationException.class,
                () -> HudWidgetRegistry.all().clear());
        assertThrows(UnsupportedOperationException.class,
                () -> HudWidgetRegistry.ids().clear());
    }

    private static void assertWidget(String id, int x, int y, int width, int height,
            HudLayout.Anchor anchor) {
        HudWidgetRegistry.Widget widget = HudWidgetRegistry.byId(id);
        assertEquals(x, widget.defaultX);
        assertEquals(y, widget.defaultY);
        assertEquals(width, widget.defaultWidth);
        assertEquals(height, widget.defaultHeight);
        assertEquals(anchor, widget.anchor);
    }
}
