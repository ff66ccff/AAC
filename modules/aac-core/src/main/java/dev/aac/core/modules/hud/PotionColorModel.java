package dev.aac.core.modules.hud;

/** Provides stable display colors for potion effect identifiers. */
public final class PotionColorModel {
    private static final int DEFAULT_COLOR = 0xFF9A9AA0;

    private PotionColorModel() {
    }

    /** Returns the opaque ARGB color associated with a potion effect id. */
    public static int colorFor(int potionId) {
        switch (potionId) {
            case 1: return 0xFF7CAFC6;
            case 2: return 0xFF8BA6B0;
            case 3: return 0xFFD8C34A;
            case 4: return 0xFF5E6B5E;
            case 5: return 0xFFC94A4A;
            case 6:
            case 7: return 0xFFFF6B6B;
            case 8: return 0xFF8BD65A;
            case 9: return 0xFF7A5AA0;
            case 10: return 0xFFE86FB0;
            case 11: return 0xFF6C8EA0;
            case 12: return 0xFFE08A3C;
            case 13: return 0xFF4AA3E0;
            case 14: return 0xFF9A9AA0;
            case 15: return 0xFF3A3A3A;
            case 16: return 0xFF4A6FD8;
            case 17: return 0xFF6B8E3A;
            case 18: return 0xFF8B8B8B;
            case 19: return 0xFF6BA04A;
            case 20: return 0xFF3A3A3A;
            case 21: return 0xFFE07A90;
            case 22: return 0xFFE0C84A;
            case 23: return 0xFFD86B3C;
            case 24: return 0xFFB0B0B0;
            case 25: return 0xFF9AD0E0;
            case 26: return 0xFF5AB05A;
            case 27: return 0xFFA05A5A;
            default: return DEFAULT_COLOR;
        }
    }

    /** Returns the RGB portion of the effect color as an uppercase hex string. */
    public static String colorHex(int potionId) {
        return String.format(java.util.Locale.ROOT, "#%06X", Integer.valueOf(colorFor(potionId) & 0xFFFFFF));
    }

    /** Replaces the alpha channel after clamping it to the byte range. */
    public static int withAlpha(int color, int alpha) {
        int clamped = alpha < 0 ? 0 : (alpha > 255 ? 255 : alpha);
        return (color & 0x00FFFFFF) | (clamped << 24);
    }
}
