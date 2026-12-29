package dev.aac.core.modules.hud;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatFilterModelTest {
    @Test
    void setWordsTrimsIgnoresEmptyEntriesAndRemovesDuplicates() {
        ChatFilterModel model = new ChatFilterModel();

        model.setWords(Arrays.asList(" spam ", "", "  ", "spam", null, " ads "));

        assertEquals(Arrays.asList("spam", "ads"), model.words());
    }

    @Test
    void matchesWordsIgnoringCaseAndRejectsNullMessages() {
        ChatFilterModel model = new ChatFilterModel();
        model.setWords(Arrays.asList("bad", "spoiler"));

        assertTrue(model.matches("This is BAD news."));
        assertTrue(model.matches("A spoiler appears here."));
        assertFalse(model.matches("Everything is fine."));
        assertFalse(model.matches(null));
    }

    @Test
    void filterReplacesExactAndDifferentCaseMatches() {
        ChatFilterModel model = new ChatFilterModel();
        model.setWords(Arrays.asList("bad", "spoiler"));

        assertEquals("This is *** and *******.", model.filter("This is bad and SPOILER."));
        assertEquals("*** ***", model.filter("BAD bad"));
        assertEquals("", model.filter(null));
    }

    @Test
    void addWordTrimsAndDoesNotAddDuplicates() {
        ChatFilterModel model = new ChatFilterModel();

        model.addWord(" spam ");
        model.addWord("spam");
        model.addWord(" ");
        model.addWord(null);

        assertEquals(Arrays.asList("spam"), model.words());
    }

    @Test
    void emptyWordListNeverMatchesAndLeavesMessagesUnchanged() {
        ChatFilterModel model = new ChatFilterModel();
        List<String> view = model.words();

        assertTrue(view.isEmpty());
        assertFalse(model.matches("spam"));
        assertEquals("spam", model.filter("spam"));
        assertThrows(UnsupportedOperationException.class, () -> view.add("spam"));
    }
}

