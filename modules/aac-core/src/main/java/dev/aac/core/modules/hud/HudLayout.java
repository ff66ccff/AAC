package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Provides pure geometry helpers for placing HUD elements. */
public final class HudLayout {
    private HudLayout() {
    }

    /** A screen edge or corner used to position an element. */
    public enum Anchor {
        TOP_LEFT, TOP_CENTER, TOP_RIGHT,
        MIDDLE_LEFT, MIDDLE_RIGHT,
        BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT
    }

    /** An immutable integer rectangle. */
    public static final class Box {
        public final int x;
        public final int y;
        public final int width;
        public final int height;

        public Box(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        public int right() {
            return x + width;
        }

        public int bottom() {
            return y + height;
        }

        /** Returns whether the point lies on or inside every rectangle edge. */
        public boolean contains(int px, int py) {
            return px >= x && px <= right() && py >= y && py <= bottom();
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Box)) {
                return false;
            }
            Box box = (Box) other;
            return x == box.x && y == box.y && width == box.width && height == box.height;
        }

        @Override
        public int hashCode() {
            return Objects.hash(Integer.valueOf(x), Integer.valueOf(y),
                    Integer.valueOf(width), Integer.valueOf(height));
        }

        @Override
        public String toString() {
            return "Box{x=" + x + ", y=" + y + ", width=" + width + ", height=" + height + "}";
        }
    }

    /** Places a box relative to an anchor, with offsets directed inward. */
    public static Box place(Anchor anchor, int screenW, int screenH, int width, int height,
            int offsetX, int offsetY) {
        if (anchor == null) {
            throw new IllegalArgumentException("Anchor must not be null");
        }
        int x;
        if (isLeft(anchor)) {
            x = offsetX;
        } else if (isRight(anchor)) {
            x = screenW - width - offsetX;
        } else {
            x = (screenW - width) / 2;
        }
        int y;
        if (isTop(anchor)) {
            y = offsetY;
        } else if (isBottom(anchor)) {
            y = screenH - height - offsetY;
        } else {
            y = (screenH - height) / 2 + offsetY;
        }
        return new Box(x, y, width, height);
    }

    /** Places a box at the center of the screen. */
    public static Box center(int screenW, int screenH, int width, int height) {
        return place(Anchor.TOP_CENTER, screenW, screenH, width, height, 0, (screenH - height) / 2);
    }

    /** Places boxes in an immutable vertical stack, in the same order as their sizes. */
    public static List<Box> stack(Anchor anchor, int screenW, int screenH, List<int[]> sizes,
            int gap, int offsetX, int offsetY) {
        if (sizes == null || sizes.isEmpty()) {
            return Collections.emptyList();
        }
        List<Box> result = new ArrayList<Box>(sizes.size());
        int cursor = 0;
        for (int i = 0; i < sizes.size(); i++) {
            int[] size = sizes.get(i);
            if (size == null || size.length < 2) {
                throw new IllegalArgumentException("Each size must contain width and height");
            }
            int width = size[0];
            int height = size[1];
            Box positioned = place(anchor, screenW, screenH, width, height, offsetX, offsetY);
            int y;
            if (isBottom(anchor)) {
                y = screenH - offsetY - height - cursor;
                cursor += height + gap;
            } else {
                y = positioned.y + cursor;
                cursor += height + gap;
            }
            result.add(new Box(positioned.x, y, width, height));
        }
        return Collections.unmodifiableList(result);
    }

    /** Rounds a scaled coordinate to the nearest GUI pixel. */
    public static double snapToPixel(double scaled, int guiScale) {
        int scale = guiScale <= 0 ? 1 : guiScale;
        return Math.round(scaled * scale) / (double) scale;
    }

    private static boolean isLeft(Anchor anchor) {
        return anchor == Anchor.TOP_LEFT || anchor == Anchor.MIDDLE_LEFT || anchor == Anchor.BOTTOM_LEFT;
    }

    private static boolean isRight(Anchor anchor) {
        return anchor == Anchor.TOP_RIGHT || anchor == Anchor.MIDDLE_RIGHT || anchor == Anchor.BOTTOM_RIGHT;
    }

    private static boolean isTop(Anchor anchor) {
        return anchor == Anchor.TOP_LEFT || anchor == Anchor.TOP_CENTER || anchor == Anchor.TOP_RIGHT;
    }

    private static boolean isBottom(Anchor anchor) {
        return anchor == Anchor.BOTTOM_LEFT || anchor == Anchor.BOTTOM_CENTER
                || anchor == Anchor.BOTTOM_RIGHT;
    }
}
