package dev.aac.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class TextLayoutCacheTest {
    private int calls;

    private float measure(String text) {
        calls++;
        return 1.5f * text.codePointCount(0, text.length());
    }

    @Test
    void reusesWidthAndLastTruncationByContentAndExactLimit() {
        TextLayoutCache cache = new TextLayoutCache(2, this::measure, ".");
        String label = "abcd";
        assertEquals(6f, cache.width(label));
        assertSame(label, cache.truncate(label, 6f));
        assertEquals(1, calls);

        String shortened = cache.truncate(label, 4.5f);
        assertEquals("ab.", shortened);
        int afterMiss = calls;
        assertSame(shortened, cache.truncate(new String(label), 4.5f));
        assertEquals(6f, cache.width(new String(label)));
        assertEquals(afterMiss, calls);
        assertEquals("a.", cache.truncate(label, 4.49f));
        assertEquals(1, cache.size());
    }

    @Test
    void evictsLeastRecentlyUsedTextAndClearsBothResultsOnFontChange() {
        int[] scale = {1};
        TextLayoutCache cache = new TextLayoutCache(2, s -> scale[0] * measure(s), ".");
        String first = cache.truncate("abcd", 3f);
        cache.width("b");
        assertSame(first, cache.truncate("abcd", 3f));
        cache.width("c");
        assertEquals(2, cache.size());
        int beforeHit = calls;
        assertSame(first, cache.truncate("abcd", 3f));
        assertEquals(beforeHit, calls);
        cache.width("b");
        assertEquals(beforeHit + 1, calls);
        assertSame(first, cache.truncate("abcd", 3f));

        scale[0] = 2;
        cache.clear();
        assertEquals(0, cache.size());
        assertEquals(12f, cache.width("abcd"));
        assertEquals(".", cache.truncate("abcd", 3f));
    }

    @Test
    void handlesEmptyTextNarrowLimitsAndSupplementaryCharacters() {
        TextLayoutCache cache = new TextLayoutCache(1, this::measure, ".");
        assertEquals("", cache.truncate("", 0f));
        assertEquals("", cache.truncate("abcd", 1.49f));
        assertEquals(".", cache.truncate("abcd", 1.5f));
        String emoji = "\uD83D\uDE00";
        assertEquals(emoji + ".", cache.truncate(emoji + "xy", 3f));
        assertEquals(1, cache.size());
        TextLayoutCache plain = new TextLayoutCache(1, this::measure, "");
        assertEquals(emoji, plain.truncate(emoji + "xy", 1.5f));
    }

    @Test
    void measuresPrefixAndSuffixTogether() {
        TextLayoutCache cache = new TextLayoutCache(1,
                s -> s.equals("ab.") ? 3.5f : s.length(), ".");
        assertEquals("a.", cache.truncate("abcd", 3f));
    }

    @Test
    void rejectsInvalidInputsAndDoesNotStoreInvalidWidths() {
        assertThrows(IllegalArgumentException.class, () -> new TextLayoutCache(0, this::measure, ""));
        TextLayoutCache cache = new TextLayoutCache(1, s -> Float.NaN, "");
        assertThrows(IllegalArgumentException.class, () -> cache.truncate("a", -1));
        assertThrows(IllegalArgumentException.class, () -> cache.truncate("a", Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> cache.width("a"));
        assertEquals(0, cache.size());
    }
}
