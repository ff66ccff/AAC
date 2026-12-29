package dev.aac.core.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Provides pure geometry helpers for HUD rendering slots. */
public final class HudRenderLayout {
    private HudRenderLayout() {
    }

    /** An immutable integer rectangle used by a renderer. */
    public static final class Slot {
        public final int x;
        public final int y;
        public final int width;
        public final int height;

        public Slot(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Slot)) {
                return false;
            }
            Slot slot = (Slot) other;
            return x == slot.x && y == slot.y && width == slot.width && height == slot.height;
        }

        @Override
        public int hashCode() {
            return Objects.hash(Integer.valueOf(x), Integer.valueOf(y),
                    Integer.valueOf(width), Integer.valueOf(height));
        }
    }

    /** Returns a slot for one text line with eight pixels of horizontal padding. */
    public static Slot textLine(int x, int y, int textWidth, int lineHeight) {
        return new Slot(x, y, textWidth + 8, lineHeight);
    }

    /** Returns a slot centered horizontally at the top-relative y coordinate. */
    public static Slot centeredTop(int screenW, int width, int height, int y) {
        return new Slot((screenW - width) / 2, y, width, height);
    }

    /** Returns a slot positioned from the bottom-right corner by the given margin. */
    public static Slot bottomRight(int screenW, int screenH, int width, int height, int margin) {
        return new Slot(screenW - width - margin, screenH - height - margin, width, height);
    }

    /** Returns slots stacked upward from the given bottom edge. */
    public static List<Slot> listAboveBottomLeft(int x, int bottomY, int width, int height,
            int gap, int count) {
        if (count <= 0) {
            return Collections.emptyList();
        }
        List<Slot> result = new ArrayList<Slot>(count);
        for (int i = 0; i < count; i++) {
            int y = bottomY - (i + 1) * height - i * gap;
            result.add(new Slot(x, y, width, height));
        }
        return Collections.unmodifiableList(result);
    }
}
