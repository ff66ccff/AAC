package dev.aac.core.state;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeyChordModelTest {
    @Test
    void addsPositiveKeysOnceAndKeepsInsertionOrderUpToLimit() {
        KeyChordModel chord = new KeyChordModel();
        chord.addKey(0);
        chord.addKey(-1);
        chord.addKey(17);
        chord.addKey(42);
        chord.addKey(17);
        chord.addKey(9);
        chord.addKey(31);
        chord.addKey(55);

        assertEquals(KeyChordModel.MAX_KEYS, chord.keys().size());
        assertEquals(Arrays.asList(Integer.valueOf(17), Integer.valueOf(42), Integer.valueOf(9),
                Integer.valueOf(31)), chord.keys());
        assertThrows(UnsupportedOperationException.class, () -> chord.keys().add(Integer.valueOf(8)));
    }

    @Test
    void removesAndClearsKeys() {
        KeyChordModel chord = new KeyChordModel();
        chord.addKey(10);
        chord.addKey(20);
        chord.removeKey(10);
        assertEquals(Collections.singletonList(Integer.valueOf(20)), chord.keys());
        chord.removeKey(99);
        chord.clear();
        assertTrue(chord.keys().isEmpty());
    }

    @Test
    void checksPressedStateForEveryKeyAndRejectsEmptyOrNullPredicate() {
        KeyChordModel chord = new KeyChordModel();
        assertFalse(chord.isPressed(key -> true));
        chord.addKey(2);
        chord.addKey(4);
        assertTrue(chord.isPressed(key -> key == 2 || key == 4));
        assertFalse(chord.isPressed(key -> key == 2));
        assertFalse(chord.isPressed(null));
    }

    @Test
    void matchesExactlyIgnoringOrderAndDuplicates() {
        KeyChordModel chord = new KeyChordModel();
        chord.addKey(3);
        chord.addKey(8);
        assertTrue(chord.matches(new int[] {8, 3, 8}));
        assertFalse(chord.matches(new int[] {3}));
        assertFalse(chord.matches(new int[] {3, 8, 9}));
        assertFalse(chord.matches(null));
        assertFalse(chord.matches(new int[0]));
        assertFalse(new KeyChordModel().matches(new int[] {3}));
    }

    @Test
    void labelsInInsertionOrderAndUsesFallbackNames() {
        KeyChordModel chord = new KeyChordModel();
        assertEquals("", chord.label(key -> "K" + key));
        chord.addKey(29);
        chord.addKey(75);
        assertEquals("Ctrl+K", chord.label(key -> key == 29 ? "Ctrl" : "K"));
        assertEquals("KEY_29+KEY_75", chord.label(null));
        assertEquals("KEY_29+KEY_75", chord.label(key -> null));
    }

    @Test
    void formatsSortedUniquePositiveCodesAndHandlesNulls() {
        IntFunction<String> names = key -> "K" + key;
        assertEquals("K3+K8", KeyChordModel.format(new int[] {8, 3, 8, 0, -2}, names));
        assertEquals("KEY_3+KEY_8", KeyChordModel.format(new int[] {8, 3, 8}, null));
        assertEquals("KEY_3+KEY_8", KeyChordModel.format(new int[] {8, 3}, key -> null));
        assertEquals("", KeyChordModel.format(null, names));
        assertEquals("", KeyChordModel.format(new int[0], names));
        assertEquals("", KeyChordModel.format(new int[] {0, -1}, names));
    }
}
