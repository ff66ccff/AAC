package dev.aac.core.ui;

/** Resolves HUD widget positions from defaults or saved editor state. */
public final class HudWidgetLayout {
    private HudWidgetLayout() {
    }

    /** Returns the clamped position for a widget, using its anchor-aware default. */
    public static int[] resolve(String widgetId, int defaultX, int defaultY, int width, int height,
            int screenW, int screenH, HudEditorState stored) {
        int[] saved = resolveStored(stored, widgetId, width, height, screenW, screenH);
        if (saved != null) {
            return saved;
        }

        int x = isRightAnchored(widgetId) ? screenW - width + defaultX : defaultX;
        int y = isBottomAnchored(widgetId) ? screenH - height + defaultY : defaultY;
        return clamp(x, y, width, height, screenW, screenH);
    }

    /** Returns a clamped saved position, or null when the widget has no saved position. */
    public static int[] resolveStored(HudEditorState stored, String widgetId, int width, int height,
            int screenW, int screenH) {
        if (stored == null) {
            return null;
        }
        int[] position = stored.position(widgetId);
        if (position == null) {
            return null;
        }
        return clamp(position[0], position[1], width, height, screenW, screenH);
    }

    private static boolean isRightAnchored(String widgetId) {
        return HudEditorState.ARRAYLIST.equals(widgetId)
                || HudEditorState.ARMOR.equals(widgetId)
                || HudEditorState.SCOREBOARD.equals(widgetId)
                || HudEditorState.RADAR.equals(widgetId);
    }

    private static boolean isBottomAnchored(String widgetId) {
        return HudEditorState.KEYSTROKES.equals(widgetId);
    }

    private static int[] clamp(int x, int y, int width, int height, int screenW, int screenH) {
        int maxX = screenW < width ? 0 : screenW - width;
        int maxY = screenH < height ? 0 : screenH - height;
        return new int[] {clampValue(x, maxX), clampValue(y, maxY)};
    }

    private static int clampValue(int value, int max) {
        return value < 0 ? 0 : (value > max ? max : value);
    }
}
