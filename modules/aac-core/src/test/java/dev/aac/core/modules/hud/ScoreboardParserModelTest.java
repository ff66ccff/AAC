package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests scoreboard text normalization and parsing. */
final class ScoreboardParserModelTest {
    @Test
    void stripsFormattingCodesAndTrailingSectionSign() {
        assertEquals("Hello World", ScoreboardParserModel.stripColor("\u00a7aHello \u00a7lWorld"));
        assertEquals("end", ScoreboardParserModel.stripColor("end\u00a7"));
        assertEquals("", ScoreboardParserModel.stripColor(null));
    }

    @Test
    void parsesTrimmedColorFreeNonemptyLines() {
        List<String> lines = ScoreboardParserModel.parseLines("  \u00a7aFirst  \r\n\r\n \u00a7bSecond\n   ");
        assertEquals(2, lines.size());
        assertEquals("First", lines.get(0));
        assertEquals("Second", lines.get(1));
        assertThrows(UnsupportedOperationException.class, () -> lines.add("Third"));
        assertEquals(0, ScoreboardParserModel.parseLines(null).size());
    }

    @Test
    void limitsParsedLinesToFifteen() {
        StringBuilder input = new StringBuilder();
        for (int index = 1; index <= 18; index++) {
            if (index > 1) {
                input.append('\n');
            }
            input.append("line").append(index);
        }
        List<String> lines = ScoreboardParserModel.parseLines(input.toString());
        assertEquals(15, lines.size());
        assertEquals("line15", lines.get(14));
    }

    @Test
    void parsesLastColonSuffixAsInteger() {
        assertEquals(42, ScoreboardParserModel.parseScore("Points: 12: 42  "));
        assertEquals(-7, ScoreboardParserModel.parseScore("Score: -7"));
        assertEquals(Integer.MIN_VALUE, ScoreboardParserModel.parseScore("Score: nope"));
        assertEquals(Integer.MIN_VALUE, ScoreboardParserModel.parseScore("No score"));
        assertEquals(Integer.MIN_VALUE, ScoreboardParserModel.parseScore(null));
    }

    @Test
    void truncatesToRequestedWidthWithoutEllipsis() {
        assertEquals("abc", ScoreboardParserModel.trimToWidth("abcdef", 3));
        assertEquals("abc", ScoreboardParserModel.trimToWidth("abc", 3));
        assertEquals("", ScoreboardParserModel.trimToWidth("abc", 0));
        assertEquals("", ScoreboardParserModel.trimToWidth("abc", -2));
        assertEquals("", ScoreboardParserModel.trimToWidth(null, 3));
    }
}
