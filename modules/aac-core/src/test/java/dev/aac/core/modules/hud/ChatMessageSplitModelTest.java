package dev.aac.core.modules.hud;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests chat message wrapping and hard splitting. */
final class ChatMessageSplitModelTest {
    @Test
    void returnsEmptyForNullBlankOrInvalidLength() {
        assertEquals(Collections.emptyList(), ChatMessageSplitModel.split(null, 10));
        assertEquals(Collections.emptyList(), ChatMessageSplitModel.split("   ", 10));
        assertEquals(Collections.emptyList(), ChatMessageSplitModel.split("hello", 0));
        assertEquals(Collections.emptyList(), ChatMessageSplitModel.split("hello", -1));
    }

    @Test
    void wrapsAtSpacesAndUsesSingleSpacesWithinLines() {
        assertEquals(Arrays.asList("alpha beta", "gamma delta"),
                ChatMessageSplitModel.split("alpha beta gamma delta", 11));
    }

    @Test
    void collapsesMultipleSpacesAndTrimsEmptyEdges() {
        assertEquals(Arrays.asList("alpha beta", "gamma"),
                ChatMessageSplitModel.split("  alpha   beta  gamma  ", 10));
    }

    @Test
    void hardSplitsLongWordsAtTheMaximumLength() {
        List<String> parts = ChatMessageSplitModel.split("abcdefghijk", 4);

        assertEquals(Arrays.asList("abcd", "efgh", "ijk"), parts);
        assertEquals("abcdefghijk", withoutSpaces(parts));
    }

    @Test
    void keepsFollowingWordsAfterAHardSplit() {
        List<String> parts = ChatMessageSplitModel.split("abcdefgh ij", 5);

        assertEquals(Arrays.asList("abcde", "fgh", "ij"), parts);
        assertEquals("abcdefghij", withoutSpaces(parts));
    }

    @Test
    void keepsTextOnOneLineAtTheExactBoundary() {
        assertEquals(Collections.singletonList("four word"),
                ChatMessageSplitModel.split("four word", 9));
        assertEquals(Collections.singletonList("word"), ChatMessageSplitModel.split("word", 4));
    }

    @Test
    void defaultLengthDelegatesToMaxLengthAndPartCountMatches() {
        String message = "one two three";

        assertEquals(ChatMessageSplitModel.split(message, ChatMessageSplitModel.MAX_LENGTH),
                ChatMessageSplitModel.split(message));
        assertEquals(2, ChatMessageSplitModel.partCount("one two three", 7));
        assertEquals(0, ChatMessageSplitModel.partCount(null, 7));
    }

    private static String withoutSpaces(List<String> parts) {
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            result.append(part.replace(" ", ""));
        }
        return result.toString();
    }
}
