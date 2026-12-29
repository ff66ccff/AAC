package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Tracks armor durability and builds plain HUD lines. */
public final class ArmorStatusModel {
    private static final int EMPTY_COLOR = 0xFF8A93A8;
    private static final int GREEN = 0xFF6FCF97;
    private static final int YELLOW = 0xFFF2C94C;
    private static final int RED = 0xFFEB5757;

    private final Map<Slot, Piece> pieces = new EnumMap<Slot, Piece>(Slot.class);

    /** Armor slots in display order. */
    public enum Slot { HELMET, CHESTPLATE, LEGGINGS, BOOTS }

    /** An armor item and its current durability. */
    public static final class Piece {
        public final Slot slot;
        public final String name;
        public final int durability;
        public final int maxDurability;

        public Piece(Slot slot, String name, int durability, int maxDurability) {
            this.slot = slot;
            this.name = name;
            this.durability = durability;
            this.maxDurability = maxDurability;
        }
    }

    /** Stores or replaces the item in its slot. */
    public void set(Piece piece) {
        if (piece != null && piece.slot != null) {
            pieces.put(piece.slot, piece);
        }
    }

    /** Removes the item in a slot. */
    public void clear(Slot slot) {
        if (slot != null) {
            pieces.remove(slot);
        }
    }

    /** Removes all tracked items. */
    public void clearAll() {
        pieces.clear();
    }

    /** Returns remaining durability, or zero when the slot is empty. */
    public int durability(Slot slot) {
        Piece piece = slot == null ? null : pieces.get(slot);
        return piece == null ? 0 : piece.durability;
    }

    /** Returns the clamped durability percentage rounded to the nearest integer. */
    public int percent(Slot slot) {
        Piece piece = slot == null ? null : pieces.get(slot);
        if (piece == null) {
            return 0;
        }
        if (piece.maxDurability <= 0) {
            return 100;
        }
        long rounded = Math.round((double) piece.durability * 100.0D / piece.maxDurability);
        return (int) Math.max(0L, Math.min(100L, rounded));
    }

    /** Returns the durability color for a slot. */
    public int colorArgb(Slot slot) {
        if (slot == null || !pieces.containsKey(slot)) {
            return EMPTY_COLOR;
        }
        int value = percent(slot);
        return value >= 50 ? GREEN : value >= 20 ? YELLOW : RED;
    }

    /** Builds one line per equipped item in slot order. */
    public List<String> lines(boolean showPercent, boolean showBars) {
        List<String> result = new ArrayList<String>();
        for (Slot slot : Slot.values()) {
            Piece piece = pieces.get(slot);
            if (piece == null) {
                continue;
            }
            StringBuilder line = new StringBuilder(displayName(piece));
            int value = percent(slot);
            if (showPercent) {
                line.append(' ').append(value).append('%');
            }
            if (showBars) {
                int filled = (value + 5) / 10;
                line.append(" [");
                for (int i = 0; i < 10; i++) {
                    line.append(i < filled ? '=' : '-');
                }
                line.append(']');
            }
            result.add(line.toString());
        }
        return result;
    }

    private static String displayName(Piece piece) {
        if (piece.name != null && !piece.name.trim().isEmpty()) {
            return piece.name;
        }
        String name = piece.slot.name().toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
