package dev.aac.core.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import dev.aac.core.modules.hud.KeystrokesModel;

/** Provides pure geometry helpers for the keystrokes HUD. */
public final class KeystrokesLayout {
    private KeystrokesLayout() {
    }

    /** An immutable labeled key rectangle. */
    public static final class KeyBox {
        public final String label;
        public final int x;
        public final int y;
        public final int width;
        public final int height;

        public KeyBox(String label, int x, int y, int width, int height) {
            this.label = label;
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
            if (!(other instanceof KeyBox)) {
                return false;
            }
            KeyBox box = (KeyBox) other;
            return x == box.x && y == box.y && width == box.width && height == box.height
                    && Objects.equals(label, box.label);
        }

        @Override
        public int hashCode() {
            return Objects.hash(label, Integer.valueOf(x), Integer.valueOf(y),
                    Integer.valueOf(width), Integer.valueOf(height));
        }
    }

    /**
     * Returns key boxes in W, A, S, D, SPACE, LMB, RMB order. Let
     * {@code row = keySize + gap} and {@code total = 3 * keySize + 2 * gap}.
     * W is at (originX + row, originY); A/S/D are at x offsets 0/row/2*row
     * on y = originY + row; SPACE spans total on y = originY + 2*row.
     * LMB and RMB share the last row at y = originY + 3*row, each with width
     * (total - gap) / 2, separated by gap.
     */
    public static List<KeyBox> boxes(int originX, int originY, int keySize, int gap) {
        int row = keySize + gap;
        int total = 3 * keySize + 2 * gap;
        int mouseWidth = (total - gap) / 2;
        List<KeyBox> result = new ArrayList<KeyBox>(7);
        result.add(new KeyBox("W", originX + row, originY, keySize, keySize));
        result.add(new KeyBox("A", originX, originY + row, keySize, keySize));
        result.add(new KeyBox("S", originX + row, originY + row, keySize, keySize));
        result.add(new KeyBox("D", originX + 2 * row, originY + row, keySize, keySize));
        result.add(new KeyBox("SPACE", originX, originY + 2 * row, total, keySize));
        result.add(new KeyBox("LMB", originX, originY + 3 * row, mouseWidth, keySize));
        result.add(new KeyBox("RMB", originX + mouseWidth + gap, originY + 3 * row,
                mouseWidth, keySize));
        return Collections.unmodifiableList(result);
    }

    /** Returns whether the model currently reports the key as pressed. */
    public static boolean isPressed(KeystrokesModel.Key key, KeystrokesModel model) {
        return model.isDown(key);
    }
}
