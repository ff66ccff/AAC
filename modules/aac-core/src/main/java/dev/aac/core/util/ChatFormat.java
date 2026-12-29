package dev.aac.core.util;

import java.util.Locale;

/** Utility methods for Minecraft chat formatting codes. */
public final class ChatFormat {
    private static final char FORMAT_MARKER = '\u00A7';

    private ChatFormat() {
    }

    /** Removes every formatting marker and its following code character. */
    public static String stripFormatting(String s) {
        if (s == null) {
            return "";
        }

        StringBuilder result = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char current = s.charAt(i);
            if (current == FORMAT_MARKER) {
                if (i + 1 < s.length()) {
                    i++;
                }
            } else {
                result.append(current);
            }
        }
        return result.toString();
    }

    /** Removes color codes while preserving non-color formatting codes. */
    public static String stripColor(String s) {
        if (s == null) {
            return "";
        }

        StringBuilder result = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char current = s.charAt(i);
            if (current == FORMAT_MARKER && i + 1 < s.length()
                    && isColorCode(s.charAt(i + 1))) {
                i++;
            } else {
                result.append(current);
            }
        }
        return result.toString();
    }

    /** Returns the packed ARGB value for a Minecraft color code. */
    public static int codeColor(char code) {
        switch (Character.toLowerCase(code)) {
            case '0':
                return 0xFF000000;
            case '1':
                return 0xFF0000AA;
            case '2':
                return 0xFF00AA00;
            case '3':
                return 0xFF00AAAA;
            case '4':
                return 0xFFAA0000;
            case '5':
                return 0xFFAA00AA;
            case '6':
                return 0xFFFFAA00;
            case '7':
                return 0xFFAAAAAA;
            case '8':
                return 0xFF555555;
            case '9':
                return 0xFF5555FF;
            case 'a':
                return 0xFF55FF55;
            case 'b':
                return 0xFF55FFFF;
            case 'c':
                return 0xFFFF5555;
            case 'd':
                return 0xFFFF55FF;
            case 'e':
                return 0xFFFFFF55;
            case 'f':
                return 0xFFFFFFFF;
            default:
                return 0xFFFFFFFF;
        }
    }

    /** Returns the RGB hex value of the last color code in the string. */
    public static String lastColorHex(String s) {
        int color = 0xFFFFFFFF;
        if (s != null) {
            for (int i = 0; i + 1 < s.length(); i++) {
                if (s.charAt(i) == FORMAT_MARKER && isColorCode(s.charAt(i + 1))) {
                    color = codeColor(s.charAt(i + 1));
                    i++;
                }
            }
        }
        return String.format(Locale.ROOT, "#%06X", color & 0x00FFFFFF);
    }

    private static boolean isColorCode(char code) {
        return (code >= '0' && code <= '9')
                || (code >= 'a' && code <= 'f')
                || (code >= 'A' && code <= 'F');
    }
}
