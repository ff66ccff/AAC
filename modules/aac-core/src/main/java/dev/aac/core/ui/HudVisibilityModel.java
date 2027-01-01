package dev.aac.core.ui;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Resolves HUD widget visibility from the editor state and backing module state. */
public final class HudVisibilityModel {
    private static final Map<String, String> MODULES = createMappings();

    private HudVisibilityModel() {
    }

    /** Returns the backing module id for a widget, or null when the widget is unknown. */
    public static String moduleFor(String widgetId) {
        return widgetId == null ? null : MODULES.get(widgetId);
    }

    /** Returns whether a registered widget should be visible. */
    public static boolean visible(String widgetId, boolean editor, Predicate<String> moduleEnabled) {
        String moduleId = moduleFor(widgetId);
        if (moduleId == null) {
            return false;
        }
        return editor || moduleEnabled.test(moduleId);
    }

    /** Returns the immutable widget-to-module mapping. */
    public static Map<String, String> allMappings() {
        return MODULES;
    }

    private static Map<String, String> createMappings() {
        Map<String, String> mappings = new LinkedHashMap<String, String>();
        mappings.put(HudEditorState.WATERMARK, "watermark");
        mappings.put(HudEditorState.COORDS, "coords_fps");
        mappings.put(HudEditorState.POTIONS, "potion_status");
        mappings.put(HudEditorState.ARMOR, "armor_status");
        mappings.put(HudEditorState.ARRAYLIST, "text_gui");
        mappings.put(HudEditorState.KEYSTROKES, "keystrokes");
        mappings.put(HudEditorState.TARGET_INFO, "target_indicator");
        mappings.put(HudEditorState.RADAR, "radar");
        mappings.put(HudEditorState.CLOCK, "clock");
        mappings.put(HudEditorState.COMPASS, "compass");
        mappings.put(HudEditorState.REACH_DISPLAY, "reach_display");
        mappings.put(HudEditorState.DUEL_INFO, "duel_info");
        mappings.put(HudEditorState.FRIENDS, "friends");
        mappings.put(HudEditorState.SCOREBOARD, "scoreboard");
        return Collections.unmodifiableMap(mappings);
    }
}
