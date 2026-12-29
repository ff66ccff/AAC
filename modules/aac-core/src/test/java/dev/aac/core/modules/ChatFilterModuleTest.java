package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatFilterModuleTest {
    private final ChatFilterModule module = new ChatFilterModule();

    @Test
    void defaultsApplyBeforeEnableAndOwnMessageSettingIsLive() {
        assertEquals("chat_filter", module.id());
        assertEquals(Category.HUD, module.category());
        assertEquals("CENSOR", module.setting("mode").asModeName());
        assertEquals("bad,toxic", module.setting("words").asText());
        assertFalse(module.setting("case_sensitive").asBool());
        assertTrue(module.matches("bad"));
        assertTrue(module.matches("toxic"));
        assertTrue(module.filterOwn());

        module.setting("filter_own").setBool(false);
        assertFalse(module.filterOwn());
    }

    @Test
    void csvTrimsEntriesSkipsBlanksAndReplacesDefaults() {
        module.setWordsText(" , spam , ,ads,, spam, ");
        module.setEnabled(true);

        assertTrue(module.matches("spam!"));
        assertTrue(module.matches("no ads"));
        assertFalse(module.matches("bad toxic"));
        assertEquals("*** and ***", module.apply("spam and ads"));
    }

    @Test
    void enableAndLiveSettingChangesRefreshTheWordList() {
        module.setting("words").setText("spoiler");
        module.setEnabled(true);
        assertTrue(module.matches("spoiler"));
        assertFalse(module.matches("bad"));

        module.setting("words").setText("spam");
        assertEquals("spoiler ***", module.apply("spoiler spam"));
        module.resetSettings();
        assertEquals("*** spam", module.apply("bad spam"));
    }

    @Test
    void censorUsesModelMaskLengthsAndPreservesOtherText() {
        assertTrue(module.matches("That is TOXIC!"));
        assertEquals("***, ***** and ***!", module.apply("bad, TOXIC and toxic!"));
        assertEquals("hello", module.apply("hello"));
    }

    @Test
    void caseSensitiveCensorOnlyMasksLiteralMatchesInConfiguredOrder() {
        module.setWordsText("a.b, toxic, tox");
        module.setting("case_sensitive").setBool(true);

        assertFalse(module.matches("axb TOXIC"));
        assertTrue(module.matches("a.b"));
        assertEquals("axb *** TOXIC ***", module.apply("axb a.b TOXIC toxic"));
    }

    @Test
    void hideDropsOnlyMatchingMessagesAndRespectsCaseChanges() {
        module.setting("mode").setMode("HIDE");
        assertEquals("", module.apply("a BAD day"));
        assertEquals("hello", module.apply("hello"));

        module.setting("case_sensitive").setBool(true);
        assertEquals("a BAD day", module.apply("a BAD day"));
        assertEquals("", module.apply("a bad day"));
    }

    @Test
    void blankAndNullWordListsClearAllMatches() {
        module.setWordsText(" , , ");
        assertFalse(module.matches("bad"));
        assertEquals("bad", module.apply("bad"));

        module.setting("case_sensitive").setBool(true);
        module.setWordsText("spam");
        module.setWordsText(null);
        assertFalse(module.matches("spam"));
        assertEquals("spam", module.apply("spam"));
    }

    @Test
    void emptyAndNullMessagesFollowEachModesContract() {
        assertFalse(module.matches(""));
        assertFalse(module.matches(null));
        assertEquals("", module.apply(""));
        assertEquals("", module.apply(null));

        module.setting("mode").setMode("HIDE");
        assertEquals("", module.apply(""));
        assertNull(module.apply(null));
    }
}
