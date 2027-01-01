package dev.aac.core.macro;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.nCopies;
import static java.util.Collections.singletonList;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MacroEntryTest {
    @Test
    void copiesCollectionsAndPreservesSpellingInStableOrder() {
        List<String> tags = new ArrayList<>(asList("draft", "Blue"));
        List<String> permissions = new ArrayList<>(asList("notes:write", "notes:read"));
        MacroEntry entry = new MacroEntry("item-1", "Sample", "", 1, "ref.1", tags, permissions);
        tags.clear();
        permissions.clear();
        assertEquals(asList("Blue", "draft"), new ArrayList<>(entry.tags()));
        assertEquals(asList("notes:read", "notes:write"), new ArrayList<>(entry.permissions()));
        assertThrows(UnsupportedOperationException.class, () -> entry.tags().add("extra"));
        assertThrows(UnsupportedOperationException.class, () -> entry.permissions().clear());

        MacroEntry equal = new MacroEntry("item-1", "Sample", "", 1, "ref.1",
                asList("Blue", "draft"), asList("notes:read", "notes:write"));
        assertEquals(entry, equal);
        assertEquals(entry.hashCode(), equal.hashCode());
        assertNotEquals(entry, new MacroEntry("item-1", "Sample", "", 2, "ref.1",
                equal.tags(), equal.permissions()));
    }

    @Test
    void acceptsInclusiveFieldLimits() {
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < MacroEntry.MAX_LABELS; i++) {
            labels.add("label-" + i);
        }
        labels.set(0, chars(MacroEntry.MAX_LABEL_LENGTH));
        MacroEntry entry = new MacroEntry(chars(MacroEntry.MAX_ID_LENGTH), chars(MacroEntry.MAX_NAME_LENGTH),
                chars(MacroEntry.MAX_DESCRIPTION_LENGTH), Integer.MAX_VALUE,
                chars(MacroEntry.MAX_CONTENT_REF_LENGTH), labels, labels);
        assertEquals(Integer.MAX_VALUE, entry.version());
        assertEquals(MacroEntry.MAX_LABELS, entry.tags().size());
        assertEquals(MacroEntry.MAX_LABELS, entry.permissions().size());
        labels.add("extra");
        rejectLabels(labels, emptyList());
        rejectLabels(emptyList(), labels);
    }

    @Test
    void rejectsInvalidIdsAndNonPositiveVersions() {
        for (String id : asList(null, "", " ", "a/b", "..", "a b", chars(MacroEntry.MAX_ID_LENGTH + 1))) {
            assertThrows(IllegalArgumentException.class,
                    () -> new MacroEntry(id, "Name", "", 1, "ref", emptyList(), emptyList()));
        }
        for (int version : new int[]{0, -1, Integer.MIN_VALUE}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new MacroEntry("id", "Name", "", version, "ref", emptyList(), emptyList()));
        }
    }

    @Test
    void distinguishesSingleLineTextFromDescriptionsAndRejectsBrokenSurrogates() {
        for (String value : asList(null, "", " ", " name", "\u3000", "a\tb", "x\n", "a\ud800b", "\udc00")) {
            rejectText(value, "", "ref");
            rejectText("Name", "", value);
            rejectLabels(singletonList(value), emptyList());
        }
        rejectText(chars(MacroEntry.MAX_NAME_LENGTH + 1), "", "ref");
        rejectText("Name", "", chars(MacroEntry.MAX_CONTENT_REF_LENGTH + 1));
        for (String description : asList(null, "\0", "\ud800", chars(MacroEntry.MAX_DESCRIPTION_LENGTH + 1))) {
            rejectText("Name", description, "ref");
        }
    }

    @Test
    void rejectsDuplicateInvalidOrMissingLabels() {
        rejectLabels(null, emptyList());
        rejectLabels(emptyList(), null);
        rejectLabels(asList("Blue", "blue"), emptyList());
        rejectLabels(emptyList(), asList("notes.read", "notes.read"));
        rejectLabels(singletonList(chars(MacroEntry.MAX_LABEL_LENGTH + 1)), emptyList());
        for (String value : asList(null, "", "bad value", "*", chars(MacroEntry.MAX_LABEL_LENGTH + 1))) {
            rejectLabels(emptyList(), singletonList(value));
        }
    }

    private static void rejectText(String name, String description, String ref) {
        assertThrows(IllegalArgumentException.class,
                () -> new MacroEntry("id", name, description, 1, ref, emptyList(), emptyList()));
    }

    private static void rejectLabels(List<String> tags, List<String> permissions) {
        assertThrows(IllegalArgumentException.class,
                () -> new MacroEntry("id", "Name", "", 1, "ref", tags, permissions));
    }

    private static String chars(int count) {
        return String.join("", nCopies(count, "x"));
    }
}
