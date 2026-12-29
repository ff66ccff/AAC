package dev.aac.core.ui;

/** Tracks pointer-driven movement of one HUD widget. */
public final class HudDragModel {
    /** Result of a drag update. */
    public static final class Result {
        public final int x;
        public final int y;
        public final boolean moved;

        public Result(int x, int y, boolean moved) {
            this.x = x;
            this.y = y;
            this.moved = moved;
        }
    }

    private String activeId;
    private int startX;
    private int startY;
    private int offsetX;
    private int offsetY;

    /** Starts dragging the named widget while preserving the pointer's offset. */
    public void begin(String widgetId, int widgetX, int widgetY, int mouseX, int mouseY) {
        if (widgetId == null) {
            return;
        }
        activeId = widgetId;
        startX = widgetX;
        startY = widgetY;
        offsetX = mouseX - widgetX;
        offsetY = mouseY - widgetY;
    }

    /** Updates the widget position, clamping it to the screen and snapping nearby edges. */
    public Result drag(int mouseX, int mouseY, int widgetW, int widgetH, int screenW,
                       int screenH, int snapThreshold) {
        if (activeId == null) {
            return new Result(0, 0, false);
        }
        int maxX = Math.max(0, screenW - widgetW);
        int maxY = Math.max(0, screenH - widgetH);
        int x = clamp(mouseX - offsetX, maxX);
        int y = clamp(mouseY - offsetY, maxY);
        int threshold = Math.max(0, snapThreshold);
        x = HudSnapModel.snapX(x, widgetW, screenW, threshold)[0];
        y = HudSnapModel.snapY(y, widgetH, screenH, threshold)[0];
        return new Result(x, y, x != startX || y != startY);
    }

    /** Ends the current drag, if any. */
    public void end() {
        activeId = null;
    }

    /** Returns the id of the widget being dragged, or null when idle. */
    public String activeId() {
        return activeId;
    }

    /** Returns whether a widget is currently being dragged. */
    public boolean dragging() {
        return activeId != null;
    }

    private static int clamp(int value, int max) {
        return value < 0 ? 0 : (value > max ? max : value);
    }
}
