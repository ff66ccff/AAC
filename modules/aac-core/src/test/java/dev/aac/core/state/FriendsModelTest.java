package dev.aac.core.state;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests friend name handling and persistence. */
class FriendsModelTest {
    private final FriendsModel friends = new FriendsModel();

    @Test
    void trimsNamesAndKeepsFirstSpellingAcrossCaseVariants() {
        friends.add("  Alice\t");
        friends.add("ALICE");
        friends.add("alice");

        assertEquals(1, friends.size());
        assertEquals(Collections.singleton("Alice"), friends.all());
        assertTrue(friends.isFriend(" aLiCe "));
        assertFalse(friends.isFriend("Ali"));
    }

    @Test
    void treatsBothLowercaseSigmaFormsAsTheSameFriend() {
        friends.add("\u03a3");
        friends.add("\u03c2");

        assertEquals(Collections.singleton("\u03a3"), friends.all());
        assertTrue(friends.isFriend("\u03c2"));
        friends.remove("\u03c2");
        assertEquals(0, friends.size());
    }

    @Test
    void rejectsUnicodeWhitespaceOnlyNamesOnAddAndImport() {
        friends.add(" \u2003\t");
        assertEquals(0, friends.size());

        friends.fromMap(Collections.singletonMap("friends", Arrays.asList("\u3000", "Bob")));
        assertEquals(Collections.singleton("Bob"), friends.all());
    }

    @Test
    void ignoresNullAndBlankNames() {
        friends.add(null);
        friends.add("");
        friends.add(" \t\n ");

        assertEquals(0, friends.size());
        assertFalse(friends.isFriend(null));
        assertFalse(friends.isFriend(" "));
    }

    @Test
    void removesOnlyTheMatchingFriendRegardlessOfCase() {
        friends.add("Alice");
        friends.add("Bob");
        friends.remove(null);
        friends.remove("unknown");
        friends.remove(" ALICE ");

        assertFalse(friends.isFriend("Alice"));
        assertEquals(Collections.singleton("Bob"), friends.all());
    }

    @Test
    void clearRemovesAllFriends() {
        friends.add("Alice");
        friends.add("Bob");
        friends.clear();

        assertEquals(0, friends.size());
        assertTrue(friends.all().isEmpty());
        assertFalse(friends.isFriend("Bob"));
    }

    @Test
    void allReturnsAnImmutableSnapshot() {
        friends.add("Alice");
        Set<String> snapshot = friends.all();
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add("Bob"));
        friends.clear();
        assertEquals(Collections.singleton("Alice"), snapshot);
    }

    @Test
    void roundTripPreservesOrderAndSpellingAndReplacesExistingNames() {
        friends.add("Zoe");
        friends.add("aLiCe");
        Map<String, Object> saved = friends.toMap();
        friends.clear();
        assertEquals(Collections.singletonMap("friends", Arrays.asList("Zoe", "aLiCe")), saved);

        FriendsModel restored = new FriendsModel();
        restored.add("Old");
        restored.fromMap(saved);
        assertEquals(saved, restored.toMap());
        assertTrue(restored.isFriend("ALICE"));
        assertFalse(restored.isFriend("Old"));
        assertTrue(friends.all().isEmpty());
    }

    @Test
    void skipsInvalidItemsAndDeduplicatesImportedNames() {
        friends.fromMap(Collections.singletonMap("friends",
                Arrays.asList(" Bob ", null, 42, " ", "BOB", false, "Alice")));

        assertEquals(Arrays.asList("Bob", "Alice"), friends.toMap().get("friends"));
    }

    @Test
    void missingOrMalformedListsReplaceExistingNamesWithAnEmptySet() {
        friends.add("Alice");
        friends.fromMap(Collections.emptyMap());
        assertTrue(friends.all().isEmpty());

        friends.add("Bob");
        friends.fromMap(Collections.singletonMap("friends", "Bob"));
        assertTrue(friends.all().isEmpty());

        friends.add("Zoe");
        friends.fromMap(null);
        assertTrue(friends.all().isEmpty());
    }
}
