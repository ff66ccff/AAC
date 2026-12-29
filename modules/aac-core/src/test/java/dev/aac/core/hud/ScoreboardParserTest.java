package dev.aac.core.hud;

import dev.aac.core.modules.hud.ScoreboardModel;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ScoreboardParserTest {
    @Test
    void parsesLinesIntoScoreboardModel() {
        ScoreboardModel model = ScoreboardParser.parse(Arrays.asList("Title", "Player: 7"), false);

        assertEquals(2, model.size());
        assertEquals("Title", model.lineAt(0));
        assertEquals("Player: 7", model.lineAt(1));
    }

    @Test
    void skipsNullAndBlankLines() {
        ScoreboardModel model = ScoreboardParser.parse(
                Arrays.asList(null, "", "  \t", "Visible"), false);

        assertEquals(1, model.size());
        assertEquals("Visible", model.lineAt(0));
    }

    @Test
    void truncatesToFifteenLines() {
        List<String> input = new ArrayList<String>();
        for (int index = 0; index < 20; index++) {
            input.add("Line " + index);
        }

        ScoreboardModel model = ScoreboardParser.parse(input, false);

        assertEquals(15, model.size());
        assertEquals("Line 14", model.lineAt(14));
    }

    @Test
    void stripsFormattingOnlyWhenRequested() {
        String formatted = "\u00a7aGreen \u00a7lBold";

        assertEquals("Green Bold", ScoreboardParser.parse(
                Arrays.asList(formatted), true).lineAt(0));
        assertEquals(formatted, ScoreboardParser.parse(
                Arrays.asList(formatted), false).lineAt(0));
    }

    @Test
    void extractsNumericSideNumberAfterColon() {
        assertEquals("123", ScoreboardParser.sideNumber("Score: 123"));
        assertEquals("9", ScoreboardParser.sideNumber("A:B:9"));
        assertNull(ScoreboardParser.sideNumber("Score: nine"));
        assertNull(ScoreboardParser.sideNumber("Score:"));
        assertNull(ScoreboardParser.sideNumber("Score 9"));
        assertNull(ScoreboardParser.sideNumber(null));
    }
}
