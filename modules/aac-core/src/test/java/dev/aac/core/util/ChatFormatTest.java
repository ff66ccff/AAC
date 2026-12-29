package dev.aac.core.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChatFormatTest {

    @Test
    void stripsFormattingCodesAndHandlesNull() {
        assertEquals("", ChatFormat.stripFormatting(null));
        assertEquals("Hello world!", ChatFormat.stripFormatting("Hello \u00A7a\u00A7lworld\u00A7r!"));
        assertEquals("a", ChatFormat.stripFormatting("a\u00A7b"));
        assertEquals("", ChatFormat.stripFormatting("\u00A7"));
    }

    @Test
    void stripsOnlyColorCodesAndPreservesOtherFormatting() {
        assertEquals("", ChatFormat.stripColor(null));
        assertEquals("\u00A7lBold Aqua \u00A7oitalic Red \u00A7rreset",
                ChatFormat.stripColor("\u00A7a\u00A7lBold \u00A7bAqua \u00A7oitalic \u00A7cRed \u00A7rreset"));
        assertEquals("\u00A7xUnknown\u00A7", ChatFormat.stripColor("\u00A7xUnknown\u00A7"));
    }

    @Test
    void mapsAllMinecraftColorsAndUnknownCodes() {
        char[] codes = {
                '0', '1', '2', '3', '4', '5', '6', '7',
                '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'
        };
        int[] colors = {
                0xFF000000, 0xFF0000AA, 0xFF00AA00, 0xFF00AAAA,
                0xFFAA0000, 0xFFAA00AA, 0xFFFFAA00, 0xFFAAAAAA,
                0xFF555555, 0xFF5555FF, 0xFF55FF55, 0xFF55FFFF,
                0xFFFF5555, 0xFFFF55FF, 0xFFFFFF55, 0xFFFFFFFF
        };

        for (int i = 0; i < codes.length; i++) {
            assertEquals(colors[i], ChatFormat.codeColor(codes[i]));
        }
        assertEquals(0xFF55FF55, ChatFormat.codeColor('A'));
        assertEquals(0xFFFFFFFF, ChatFormat.codeColor('x'));
    }

    @Test
    void returnsLastColorAsUppercaseRgbHex() {
        assertEquals("#FFFFFF", ChatFormat.lastColorHex(null));
        assertEquals("#FFFFFF", ChatFormat.lastColorHex("plain \u00A7ltext"));
        assertEquals("#FF5555", ChatFormat.lastColorHex("\u00A7cRed"));
        assertEquals("#55FFFF", ChatFormat.lastColorHex("\u00A7aGreen \u00A7B Aqua \u00A7kobfuscated"));
        assertEquals("#FFFFFF", ChatFormat.lastColorHex("\u00A7xunknown"));
    }
}
