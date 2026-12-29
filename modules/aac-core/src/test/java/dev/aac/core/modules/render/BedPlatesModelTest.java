package dev.aac.core.modules.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.modules.render.BedPlatesModel.Bed;
import dev.aac.core.modules.render.BedPlatesModel.Defense;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Tests bed identity, defense counts and plate text. */
class BedPlatesModelTest {
    private static final Bed HEAD = new Bed(-3, 64, 9, false);
    private static final Bed FOOT = new Bed(-3, 64, 10, true);

    @Test
    void bedEqualityIncludesCoordinatesAndHalf() {
        Bed same = new Bed(-3, 64, 9, false);
        assertEquals(HEAD, same);
        assertEquals(HEAD.hashCode(), same.hashCode());
        assertNotEquals(HEAD, new Bed(3, 64, 9, false));
        assertNotEquals(HEAD, new Bed(-3, 65, 9, false));
        assertNotEquals(HEAD, new Bed(-3, 64, 10, false));
        assertNotEquals(HEAD, new Bed(-3, 64, 9, true));
    }

    @Test
    void countsEveryBlockForEachBedInInputOrder() {
        List<String> names = Arrays.asList("minecraft:crying_obsidian", "oak_planks",
                "stripped_birch_log", "end_stone_bricks", "red_wool", "red_wool", "glass");
        List<Defense> defenses = BedPlatesModel.analyze(Arrays.asList(FOOT, HEAD), names);

        assertEquals(2, defenses.size());
        assertEquals(FOOT, defenses.get(0).bed);
        assertEquals(HEAD, defenses.get(1).bed);
        for (Defense d : defenses) {
            assertEquals(1, d.obsidian);
            assertEquals(2, d.wood);
            assertEquals(1, d.endStone);
            assertEquals(2, d.wool);
            assertEquals(1, d.other);
            assertEquals(names.size(), d.total());
        }
    }

    @Test
    void onlyFirstMatchingCategoryCounts() {
        Defense d = BedPlatesModel.analyze(Collections.singletonList(HEAD),
                Arrays.asList("obsidian_planks", "log_end_stone", "end_stone_wool")).get(0);

        assertEquals(1, d.obsidian);
        assertEquals(1, d.wood);
        assertEquals(1, d.endStone);
        assertEquals(0, d.wool);
        assertEquals(3, d.total());
    }

    @Test
    void nullOrEmptyBedsProduceNoDefenses() {
        List<String> names = Collections.singletonList("obsidian");
        assertTrue(BedPlatesModel.analyze(null, names).isEmpty());
        assertTrue(BedPlatesModel.analyze(Collections.emptyList(), names).isEmpty());
    }

    @Test
    void nullOrEmptyBlockListsKeepBedsWithZeroCounts() {
        List<Bed> beds = Collections.singletonList(HEAD);
        assertEquals(0, BedPlatesModel.analyze(beds, null).get(0).total());
        assertEquals(0, BedPlatesModel.analyze(beds, Collections.emptyList()).get(0).total());
    }

    @Test
    void skipsNullBedsButKeepsRepeatedBedsAndCountsUnknownNames() {
        List<Defense> defenses = BedPlatesModel.analyze(Arrays.asList(FOOT, null, FOOT),
                Arrays.asList(null, "", "glass", "blue_wool"));

        assertEquals(2, defenses.size());
        for (Defense d : defenses) {
            assertEquals(FOOT, d.bed);
            assertEquals(4, d.total());
            assertEquals("[foot] bed@-3,64,10: obs=0 wood=0 end=0 wool=1 other=3",
                    BedPlatesModel.summary(d));
        }
    }

    @Test
    void summaryMarksOnlyTheFoot() {
        assertEquals("bed@-3,64,9: obs=1 wood=2 end=3 wool=4 other=5",
                BedPlatesModel.summary(new Defense(HEAD, 1, 2, 3, 4, 5)));
        assertEquals("[foot] bed@-3,64,10: obs=0 wood=0 end=0 wool=0 other=0",
                BedPlatesModel.summary(new Defense(FOOT, 0, 0, 0, 0, 0)));
    }
}
