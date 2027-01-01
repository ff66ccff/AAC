package dev.aac.core.ui;

import dev.aac.core.modules.hud.HudLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Registry of HUD widgets and their default placement metadata. */
public final class HudWidgetRegistry {
    /** Immutable metadata for one HUD widget. */
    public static final class Widget {
        public final String id;
        public final String translationKey;
        /** Offset from the anchor; for TOP_RIGHT, x = screenW - width + defaultX. */
        public final int defaultX;
        /** Offset from the anchor; for bottom anchors, y = screenH + defaultY. */
        public final int defaultY;
        public final int defaultWidth;
        public final int defaultHeight;
        public final HudLayout.Anchor anchor;

        public Widget(String id, String translationKey, int defaultX, int defaultY,
                int defaultWidth, int defaultHeight, HudLayout.Anchor anchor) {
            this.id = id;
            this.translationKey = translationKey;
            this.defaultX = defaultX;
            this.defaultY = defaultY;
            this.defaultWidth = defaultWidth;
            this.defaultHeight = defaultHeight;
            this.anchor = anchor;
        }
    }

    private static final List<Widget> WIDGETS = createWidgets();

    private HudWidgetRegistry() {
    }

    /** Returns all widgets in their stable display order. */
    public static List<Widget> all() {
        return WIDGETS;
    }

    /** Returns the widget with the given id, or null when no widget matches. */
    public static Widget byId(String id) {
        if (id == null) {
            return null;
        }
        for (int i = 0; i < WIDGETS.size(); i++) {
            Widget widget = WIDGETS.get(i);
            if (widget.id.equals(id)) {
                return widget;
            }
        }
        return null;
    }

    /** Returns widget ids in the same stable order as {@link #all()}. */
    public static List<String> ids() {
        List<String> result = new ArrayList<String>(WIDGETS.size());
        for (int i = 0; i < WIDGETS.size(); i++) {
            result.add(WIDGETS.get(i).id);
        }
        return Collections.unmodifiableList(result);
    }

    private static List<Widget> createWidgets() {
        List<Widget> widgets = new ArrayList<Widget>(14);
        widgets.add(widget(HudEditorState.WATERMARK, 4, 4, 40, 14, HudLayout.Anchor.TOP_LEFT));
        widgets.add(widget(HudEditorState.COORDS, 4, 20, 120, 12, HudLayout.Anchor.TOP_LEFT));
        widgets.add(widget(HudEditorState.POTIONS, 4, 36, 80, 12, HudLayout.Anchor.TOP_LEFT));
        widgets.add(widget(HudEditorState.ARMOR, 0, 20, 80, 12, HudLayout.Anchor.TOP_RIGHT));
        widgets.add(widget(HudEditorState.ARRAYLIST, 0, 4, 80, 12, HudLayout.Anchor.TOP_RIGHT));
        widgets.add(widget(HudEditorState.TARGET_INFO, 0, 4, 120, 28, HudLayout.Anchor.TOP_CENTER));
        widgets.add(widget(HudEditorState.RADAR, -4, -68, 64, 64, HudLayout.Anchor.BOTTOM_RIGHT));
        widgets.add(widget(HudEditorState.KEYSTROKES, 4, -80, 56, 74, HudLayout.Anchor.BOTTOM_LEFT));
        widgets.add(widget(HudEditorState.CLOCK, 140, 20, 48, 12, HudLayout.Anchor.TOP_LEFT));
        widgets.add(widget(HudEditorState.COMPASS, 4, 52, 64, 12, HudLayout.Anchor.TOP_LEFT));
        widgets.add(widget(HudEditorState.REACH_DISPLAY, 140, 36, 72, 12, HudLayout.Anchor.TOP_LEFT));
        widgets.add(widget(HudEditorState.DUEL_INFO, 140, 52, 120, 38, HudLayout.Anchor.TOP_LEFT));
        widgets.add(widget(HudEditorState.FRIENDS, 140, 96, 100, 104, HudLayout.Anchor.TOP_LEFT));
        widgets.add(widget(HudEditorState.SCOREBOARD, -4, 84, 100, 12, HudLayout.Anchor.TOP_RIGHT));
        return Collections.unmodifiableList(widgets);
    }

    private static Widget widget(String id, int x, int y, int width, int height,
            HudLayout.Anchor anchor) {
        return new Widget(id, "hud.widget." + id, x, y, width, height, anchor);
    }
}
