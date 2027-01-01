package dev.aac.core.macro;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.nCopies;
import static java.util.Collections.singletonList;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MacroLibraryTest {
    private final MacroLibrary library = new MacroLibrary();

    @Test
    void createUpdateAndDeleteHaveDistinctPreconditions() {
        MacroEntry first = entry("sample", "Original", 2, "blue");
        MacroEntry next = entry("sample", "Revised", 3, "green");
        assertFalse(library.get("sample").isPresent());
        assertThrows(IllegalArgumentException.class, () -> library.update(first));
        library.create(first);
        assertThrows(IllegalArgumentException.class, () -> library.create(next));
        assertThrows(IllegalArgumentException.class, () -> library.update(first));
        assertThrows(IllegalArgumentException.class, () -> library.update(entry("sample", "Old", 1)));
        assertEquals(first, library.get("sample").get());
        library.update(next);
        assertEquals(1, library.size());
        assertEquals(next, library.get("sample").get());
        assertTrue(library.findByTag("blue").isEmpty());
        assertEquals(singletonList(next), library.findByTag("green"));
        assertTrue(library.delete("sample"));
        assertFalse(library.delete("sample"));
        assertEquals(0, library.size());
        assertEquals(new MacroLibrary().toJson(), library.toJson());
    }

    @Test
    void snapshotsSortByNameThenIdAndMatchOnlyWholeTagsIgnoringCase() {
        MacroEntry a = entry("A", "Alpha", 1, "Blue");
        MacroEntry b = entry("a", "alpha", 1, "green", "blue");
        MacroEntry c = entry("c", "Beta", 1, "BLUE");
        MacroEntry d = entry("d", "Before", 1, "blueberry");
        library.create(c);
        library.create(d);
        library.create(b);
        library.create(a);
        List<MacroEntry> all = library.entries();
        List<MacroEntry> matches = library.findByTag("bLuE");
        assertTrue(library.findByTag("blu").isEmpty());
        assertThrows(UnsupportedOperationException.class, all::clear);
        assertThrows(UnsupportedOperationException.class, matches::clear);
        library.delete("a");
        assertEquals(asList(a, b, d, c), all);
        assertEquals(asList(a, b, c), matches);
        assertEquals(asList(a, c), library.findByTag("blue"));
    }

    @Test
    void countLimitAppliesToCreationAndImportButAllowsUpdates() {
        for (int i = 0; i < MacroLibrary.MAX_ENTRIES; i++) {
            library.create(entry("m" + i, "Example", 1));
        }
        library.update(entry("m0", "Revised", 2));
        MacroEntry extra = entry("extra", "Example", 1);
        assertThrows(IllegalArgumentException.class, () -> library.create(extra));
        String full = library.toJson();
        library.importJson(full);
        assertEquals(MacroLibrary.MAX_ENTRIES, library.size());
        MacroLibrary another = new MacroLibrary();
        another.create(extra);
        String one = another.toJson();
        String tooMany = full.substring(0, full.length() - 2) + "," + one.substring(one.indexOf('[') + 1);
        assertThrows(IllegalArgumentException.class, () -> library.importJson(tooMany));
        assertEquals(full, library.toJson());
        library.delete("m0");
        library.create(extra);
        assertEquals(MacroLibrary.MAX_ENTRIES, library.size());
    }

    @Test
    void countsEscapesAndUtf8BytesAndReleasesCapacityOnReplacementAndDeletion() throws IOException {
        int count = MacroLibrary.MAX_JSON_BYTES / MacroEntry.MAX_DESCRIPTION_LENGTH;
        for (int i = 0; i < count; i++) {
            library.create(sized(i, 1, 0));
        }
        int remaining = MacroLibrary.MAX_JSON_BYTES - library.toJson().getBytes(UTF_8).length;
        for (int i = 0; remaining > 0; i++) {
            int added = Math.min(remaining, MacroEntry.MAX_DESCRIPTION_LENGTH);
            library.update(sized(i, 2, added));
            remaining -= added;
        }
        byte[] exact = library.toJson().getBytes(UTF_8);
        assertEquals(MacroLibrary.MAX_JSON_BYTES, exact.length);
        library.readFrom(new ByteArrayInputStream(exact));
        String oneByteOver = library.toJson() + " ";
        assertTrue(oneByteOver.length() < MacroLibrary.MAX_JSON_BYTES);
        assertThrows(IllegalArgumentException.class, () -> library.importJson(oneByteOver));
        MacroEntry extra = entry("extra", "Another", 1);
        assertThrows(IllegalArgumentException.class, () -> library.create(extra));
        int last = count - 1;
        assertThrows(IllegalArgumentException.class, () -> library.update(sized(last, 3, 1)));
        assertEquals(new String(exact, UTF_8), library.toJson());
        library.update(sized(0, 3, MacroEntry.MAX_DESCRIPTION_LENGTH - 1));
        library.update(sized(last, 3, 1));
        assertEquals(exact.length, library.toJson().getBytes(UTF_8).length);
        library.delete("m0");
        library.create(extra);
        assertEquals(extra, library.get("extra").get());
    }

    private static MacroEntry sized(int index, int version, int length) {
        return new MacroEntry("m" + index, "\u4e2d\"\\", String.join("", nCopies(length, "d")),
                version, "ref", emptyList(), emptyList());
    }

    private static MacroEntry entry(String id, String name, int version, String... tags) {
        return new MacroEntry(id, name, "", version, "ref", asList(tags), emptyList());
    }
}
