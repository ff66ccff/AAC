package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NameTagsModelTest {
    @Test
    void buildsAllRequestedLinesWithOneDecimalFormatting() {
        List<String> lines = NameTagsModel.tagLines("Steve", 16.54, 20.0,
                12.34, true, true, 1.5);
        assertEquals(Arrays.asList("Steve", "HP: 16.5/20.0", "12.3m"), lines);
    }

    @Test
    void blankNameFallsBackAndSwitchesHideOptionalLines() {
        assertEquals(Arrays.asList("Unknown"),
                NameTagsModel.tagLines("  ", 0.0, 0.0, 0.0, false, false, 0.0));
        assertEquals(Arrays.asList("Unknown", "HP: 0.0/0.0"),
                NameTagsModel.tagLines(null, 0.0, 0.0, 0.0, true, false, -1.0));
    }

    @Test
    void preservesNegativeAndUnknownNumericValuesUsingHudFormats() {
        List<String> lines = NameTagsModel.tagLines("Alex", -1.25, Double.NaN,
                -2.25, true, true, 1.0);
        assertEquals(Arrays.asList("Alex", "HP: -1.3/NaN", "-2.3m"), lines);
    }

    @Test
    void tagCopiesItsInputAndHandlesNull() {
        NameTagsModel.Tag empty = new NameTagsModel.Tag(null);
        assertEquals("", empty.lines);

        NameTagsModel.Tag tag = new NameTagsModel.Tag("A\nB");
        assertEquals("A\nB", tag.lines);
    }
}
