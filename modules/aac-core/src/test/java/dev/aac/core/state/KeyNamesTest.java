package dev.aac.core.state;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests display names and validation for key codes. */
public final class KeyNamesTest {
    @Test
    public void namesUnboundAndLetters() {
        assertEquals("NONE", KeyNames.name(-1));
        int[] codes = { 30, 48, 46, 32, 18, 33, 34, 35, 23, 36, 37, 38, 50,
                49, 24, 25, 16, 19, 31, 20, 22, 47, 17, 45, 21, 44 };
        for (int i = 0; i < codes.length; i++) {
            assertEquals(String.valueOf((char) ('A' + i)), KeyNames.name(codes[i]));
        }
    }

    @Test
    public void namesNumbersAndFunctionKeys() {
        for (int i = 1; i <= 9; i++) {
            assertEquals(String.valueOf(i), KeyNames.name(i + 1));
        }
        assertEquals("0", KeyNames.name(11));
        for (int i = 1; i <= 10; i++) {
            assertEquals("F" + i, KeyNames.name(58 + i));
        }
        assertEquals("F11", KeyNames.name(87));
        assertEquals("F12", KeyNames.name(88));
    }

    @Test
    public void namesNamedAndUnknownCodes() {
        assertEquals("ESCAPE", KeyNames.name(1));
        assertEquals("BACKSPACE", KeyNames.name(14));
        assertEquals("ENTER", KeyNames.name(28));
        assertEquals("LCONTROL", KeyNames.name(29));
        assertEquals("RCONTROL", KeyNames.name(157));
        assertEquals("LSHIFT", KeyNames.name(42));
        assertEquals("SPACE", KeyNames.name(57));
        assertEquals("HOME", KeyNames.name(199));
        assertEquals("GRAVE", KeyNames.name(41));
        assertEquals("~", KeyNames.menuName(41));
        assertEquals("F8", KeyNames.menuName(66));
        assertEquals("UP", KeyNames.name(200));
        assertEquals("NUMPAD_MINUS", KeyNames.name(74));
        assertEquals("NUMPAD0", KeyNames.name(82));
        assertEquals("KEY_250", KeyNames.name(250));
        assertEquals("LMB", KeyNames.name(1000));
        assertEquals("RMB", KeyNames.name(1001));
        assertEquals("MMB", KeyNames.name(1002));
        assertEquals("MOUSE_3", KeyNames.name(1003));
        assertEquals("KEY_300", KeyNames.name(300));
        assertEquals("KEY_-5", KeyNames.name(-5));
    }

    @Test
    public void commonNamesAndFallbacksAreStable() {
        int[] codes = { 0, 30, 31, 32, 33, 34, 57, 256, -2 };
        for (int i = 0; i < codes.length; i++) {
            String first = KeyNames.name(codes[i]);
            assertFalse(first.isEmpty());
            assertEquals(first, KeyNames.name(codes[i]));
        }
        assertEquals("KEY_256", KeyNames.name(256));
        assertEquals("KEY_-2", KeyNames.name(-2));
    }

    @Test
    public void classifiesBoundaries() {
        assertFalse(KeyNames.isMouse(-1));
        assertFalse(KeyNames.isMouse(999));
        assertTrue(KeyNames.isMouse(1000));
        assertTrue(KeyNames.isMouse(1002));
        assertFalse(KeyNames.isMouse(1003));

        assertTrue(KeyNames.isKeyboard(0));
        assertTrue(KeyNames.isKeyboard(255));
        assertFalse(KeyNames.isKeyboard(-1));
        assertFalse(KeyNames.isKeyboard(256));

        assertTrue(KeyNames.isValid(-1));
        assertTrue(KeyNames.isValid(0));
        assertTrue(KeyNames.isValid(255));
        assertFalse(KeyNames.isValid(256));
        assertFalse(KeyNames.isValid(999));
        assertTrue(KeyNames.isValid(1000));
        assertTrue(KeyNames.isValid(1002));
        assertFalse(KeyNames.isValid(1003));
    }

    @Test
    public void convertsMouseButtons() {
        assertEquals(1000, KeyNames.mouseCode(0));
        assertEquals(1001, KeyNames.mouseCode(1));
        assertEquals(1002, KeyNames.mouseCode(2));
        assertEquals(-1, KeyNames.mouseCode(-1));
        assertEquals(-1, KeyNames.mouseCode(3));
    }
}
