package dev.aac.core.modules;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchQueryModelTest {
    @Test
    void parsesTermsAndKeepsUniqueTermsInOrder() {
        SearchQueryModel.Query query = SearchQueryModel.parse("Diamond, ORE -stone\tDIAMOND -STONE");

        assertEquals(Arrays.asList("diamond", "ore"), query.include);
        assertEquals(Collections.singletonList("stone"), query.exclude);
    }

    @Test
    void nullAndBlankQueriesHaveNoTerms() {
        assertTrue(SearchQueryModel.parse(null).include.isEmpty());
        assertTrue(SearchQueryModel.parse(" \t,  ").include.isEmpty());
        assertTrue(SearchQueryModel.parse(" \t,  ").exclude.isEmpty());
    }

    @Test
    void queryCopiesInputListsAndExposesUnmodifiableLists() {
        List<String> include = new ArrayList<String>();
        include.add("diamond");
        SearchQueryModel.Query query = new SearchQueryModel.Query(include, Collections.<String>emptyList());
        include.add("gold");

        assertEquals(Collections.singletonList("diamond"), query.include);
        assertThrows(UnsupportedOperationException.class, () -> query.include.add("gold"));
    }

    @Test
    void excludeTermsTakePriorityOverIncludes() {
        SearchQueryModel.Query query = SearchQueryModel.parse("ore -deepslate");

        assertFalse(SearchQueryModel.matches(query, "minecraft:deepslate_diamond_ore"));
        assertTrue(SearchQueryModel.matches(query, "minecraft:diamond_ore"));
    }

    @Test
    void emptyIncludeMatchesAnythingNotExcluded() {
        SearchQueryModel.Query query = SearchQueryModel.parse("-stone");

        assertTrue(SearchQueryModel.matches(query, "minecraft:diamond_ore"));
        assertFalse(SearchQueryModel.matches(query, "minecraft:stone"));
    }

    @Test
    void matchingIsCaseInsensitiveAndUsesSubstringTerms() {
        assertTrue(SearchQueryModel.matches("DIAM", "Minecraft:Diamond_Ore"));
        assertTrue(SearchQueryModel.matches("diamond, gold", "minecraft:raw_gold_block"));
    }

    @Test
    void nullOrBlankInputsDoNotMatch() {
        SearchQueryModel.Query query = SearchQueryModel.parse("");

        assertFalse(SearchQueryModel.matches((SearchQueryModel.Query) null, "minecraft:stone"));
        assertFalse(SearchQueryModel.matches(query, null));
        assertFalse(SearchQueryModel.matches(query, "  "));
        assertTrue(SearchQueryModel.matches((String) null, "minecraft:stone"));
    }
}
