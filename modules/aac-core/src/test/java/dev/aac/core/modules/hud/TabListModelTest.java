package dev.aac.core.modules.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

class TabListModelTest {
    private static final String COLOR = "\u00a7";

    @Test
    void stripColorRemovesCodesAndAnIsolatedTrailingMarker() {
        assertEquals("RedName", TabListModel.stripColor(COLOR + "aRed" + COLOR + "lName"));
        assertEquals("Name", TabListModel.stripColor("Name" + COLOR));
        assertEquals("", TabListModel.stripColor(null));
    }

    @Test
    void playersSplitsLinesTrimsSkipsEmptyEntriesAndAppliesLimit() {
        List<String> result = TabListModel.players(
                COLOR + "a Alice  \n\n  Bob\r\n" + COLOR + "bCarol\n  ", 2);

        assertEquals(2, result.size());
        assertEquals("Alice", result.get(0));
        assertEquals("Bob", result.get(1));
        assertThrows(UnsupportedOperationException.class, () -> result.add("Eve"));
        assertEquals(0, TabListModel.players(null, 3).size());
        assertEquals(0, TabListModel.players("Alice", -1).size());
    }

    @Test
    void cleanFooterRemovesColorsAndCollapsesWhitespace() {
        assertEquals("Players: 3 / 20", TabListModel.cleanFooter(
                "  " + COLOR + "ePlayers:\t3  /\n20  "));
        assertEquals("", TabListModel.cleanFooter(null));
    }

    @Test
    void countPlayersIgnoresBlankValuesAndDeduplicatesIgnoringCase() {
        assertEquals(2, TabListModel.countPlayers(
                COLOR + "aAlice", " alice ", "BOB", "bob", null, "  ", COLOR));
        assertEquals(0, TabListModel.countPlayers((String[]) null));
    }
}
