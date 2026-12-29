package dev.aac.core.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ColorUtilTest {

    @Test
    void packsAndReadsChannelsWithClamping() {
        int color = ColorUtil.argb(-1, 128, 300, -20);

        assertEquals(0, ColorUtil.alpha(color));
        assertEquals(128, ColorUtil.red(color));
        assertEquals(255, ColorUtil.green(color));
        assertEquals(0, ColorUtil.blue(color));
        assertEquals(0x0080FF00, color);
        assertEquals(0x7F80FF00, ColorUtil.withAlpha(color, 127));
        assertEquals(0xFF80FF00, ColorUtil.withAlpha(color, 300));
    }

    @Test
    void lerpsEndpointsMiddleAndClampsFactor() {
        int from = ColorUtil.argb(0, 0, 20, 40);
        int to = ColorUtil.argb(200, 100, 120, 240);

        assertEquals(from, ColorUtil.lerp(from, to, -1.0F));
        assertEquals(from, ColorUtil.lerp(from, to, 0.0F));
        assertEquals(ColorUtil.argb(100, 50, 70, 140), ColorUtil.lerp(from, to, 0.5F));
        assertEquals(to, ColorUtil.lerp(from, to, 1.0F));
        assertEquals(to, ColorUtil.lerp(from, to, 2.0F));
    }

    @Test
    void parsesSixAndEightDigitHexValues() {
        assertEquals(0xFFFF0080, ColorUtil.parseHex("#FF0080"));
        assertEquals(0xFFFF0080, ColorUtil.parseHex("FF0080"));
        assertEquals(0x80FF0080, ColorUtil.parseHex("#80FF0080"));
        assertEquals(0x80FF0080, ColorUtil.parseHex("80FF0080"));
        assertEquals(0xFFA0B0C0, ColorUtil.parseHex("#a0b0c0"));
    }

    @Test
    void rejectsInvalidHexValues() {
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.parseHex(null));
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.parseHex(""));
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.parseHex("#12345"));
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.parseHex("123456789"));
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.parseHex("#12GG56"));
    }

    @Test
    void formatsEightUppercaseDigitsWithLeadingZeros() {
        assertEquals("00000000", ColorUtil.toHex(0));
        assertEquals("00ABCDEF", ColorUtil.toHex(0x00ABCDEF));
        assertEquals("80FF0080", ColorUtil.toHex(0x80FF0080));
        assertEquals("FFFFFFFF", ColorUtil.toHex(-1));
    }

    @Test
    void multipliesAlphaAndClampsFactor() {
        int color = ColorUtil.argb(200, 10, 20, 30);

        assertEquals(ColorUtil.argb(0, 10, 20, 30), ColorUtil.multiplyAlpha(color, -1.0F));
        assertEquals(ColorUtil.argb(100, 10, 20, 30), ColorUtil.multiplyAlpha(color, 0.5F));
        assertEquals(ColorUtil.argb(200, 10, 20, 30), ColorUtil.multiplyAlpha(color, 1.0F));
        assertEquals(ColorUtil.argb(200, 10, 20, 30), ColorUtil.multiplyAlpha(color, 2.0F));
    }
}
