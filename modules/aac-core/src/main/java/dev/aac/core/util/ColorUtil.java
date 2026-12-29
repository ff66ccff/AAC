package dev.aac.core.util;

import java.util.Locale;

/** Utility methods for packed ARGB colors. */
public final class ColorUtil {
    private ColorUtil() {
    }

    /** Packs clamped alpha, red, green, and blue channels into an ARGB value. */
    public static int argb(int a, int r, int g, int b) {
        return (clampChannel(a) << 24) | (clampChannel(r) << 16)
                | (clampChannel(g) << 8) | clampChannel(b);
    }

    /** Returns the red channel. */
    public static int red(int argb) {
        return (argb >>> 16) & 0xFF;
    }

    /** Returns the green channel. */
    public static int green(int argb) {
        return (argb >>> 8) & 0xFF;
    }

    /** Returns the blue channel. */
    public static int blue(int argb) {
        return argb & 0xFF;
    }

    /** Returns the alpha channel. */
    public static int alpha(int argb) {
        return (argb >>> 24) & 0xFF;
    }

    /** Returns the color with a clamped replacement alpha channel. */
    public static int withAlpha(int argb, int alpha) {
        return (argb & 0x00FFFFFF) | (clampChannel(alpha) << 24);
    }

    /** Linearly interpolates all ARGB channels with a clamped factor. */
    public static int lerp(int fromArgb, int toArgb, float t) {
        float clamped = clampFactor(t);
        return argb(interpolate(alpha(fromArgb), alpha(toArgb), clamped),
                interpolate(red(fromArgb), red(toArgb), clamped),
                interpolate(green(fromArgb), green(toArgb), clamped),
                interpolate(blue(fromArgb), blue(toArgb), clamped));
    }

    /** Parses RRGGBB or AARRGGBB, with an optional leading hash. */
    public static int parseHex(String hex) {
        if (hex == null) {
            throw new IllegalArgumentException("Color must not be null");
        }
        String value = hex.length() > 0 && hex.charAt(0) == '#' ? hex.substring(1) : hex;
        if (value.length() != 6 && value.length() != 8) {
            throw new IllegalArgumentException("Color must have 6 or 8 hex digits");
        }
        try {
            long parsed = Long.parseLong(value, 16);
            return value.length() == 6 ? (int) (0xFF000000L | parsed) : (int) parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Color contains non-hex characters", exception);
        }
    }

    /** Formats an ARGB value as eight uppercase hexadecimal digits. */
    public static String toHex(int argb) {
        return String.format(Locale.ROOT, "%08X", argb);
    }

    /** Multiplies alpha by a clamped factor and preserves RGB channels. */
    public static int multiplyAlpha(int argb, float factor) {
        float clamped = clampFactor(factor);
        return withAlpha(argb, Math.round(alpha(argb) * clamped));
    }

    private static int interpolate(int from, int to, float t) {
        return Math.round(from + (to - from) * t);
    }

    private static int clampChannel(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private static float clampFactor(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
