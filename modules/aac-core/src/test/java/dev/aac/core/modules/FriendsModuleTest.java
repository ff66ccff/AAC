package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests friend management and HUD settings. */
class FriendsModuleTest {
    private final FriendsModule module = new FriendsModule();

    @Test
    void registersHudIdentityAndDefaultSettings() {
        assertEquals("friends", module.id());
        assertEquals(Category.HUD, module.category());
        assertEquals(13, module.settings().size());
        Setting mode = module.setting("mode");
        assertEquals(Setting.Kind.MODE, mode.kind());
        assertArrayEquals(new String[] {"ALERT", "COLOR", "BOTH"}, mode.modes());
        assertEquals("BOTH", mode.asModeName());
        assertEquals(Setting.Kind.COLOR, module.setting("color").kind());
        assertEquals(0xFF55FF55, module.color());
        assertEquals(Setting.Kind.BOOL, module.setting("alert").kind());
        assertTrue(module.alert());
        assertEquals(Setting.Kind.BOOL, module.setting("highlight").kind());
        assertTrue(module.highlight());
    }

    @Test
    void reflectsSettingChangesAndResets() {
        module.setting("color").setColor(0x804488CC);
        module.setting("alert").setBool(false);
        assertEquals(0x804488CC, module.color());
        assertFalse(module.alert());
        assertTrue(module.highlight());

        module.setting("highlight").setBool(false);
        assertFalse(module.highlight());
        module.setting("mode").setMode("COLOR");
        assertEquals("COLOR", module.setting("mode").asModeName());

        module.resetSettings();
        assertEquals("BOTH", module.setting("mode").asModeName());
        assertEquals(0xFF55FF55, module.color());
        assertTrue(module.alert());
        assertTrue(module.highlight());
    }

    @Test
    void addsOnceAndFindsNamesRegardlessOfCase() {
        assertFalse(module.isFriend("Alice"));
        assertTrue(module.addFriend("  Alice\t"));
        assertFalse(module.addFriend("ALICE"));
        assertTrue(module.isFriend(" aLiCe "));
        assertFalse(module.isFriend("Ali"));
        assertEquals(Collections.singletonList("Alice"), module.friends());
    }

    @Test
    void removesOnlyTheMatchingFriendAndReportsWhetherItExisted() {
        module.addFriend("Alice");
        module.addFriend("Bob");
        assertFalse(module.removeFriend("unknown"));
        assertTrue(module.removeFriend(" ALICE "));
        assertFalse(module.isFriend("Alice"));
        assertFalse(module.removeFriend("alice"));
        assertEquals(Collections.singletonList("Bob"), module.friends());
    }

    @Test
    void ignoresNullAndBlankNames() {
        assertFalse(module.addFriend(null));
        assertFalse(module.addFriend(" \t\n"));
        assertFalse(module.isFriend(null));
        assertFalse(module.removeFriend(null));
        assertTrue(module.friends().isEmpty());
    }

    @Test
    void returnsAnImmutableSnapshotInInsertionOrder() {
        module.addFriend("Zoe");
        module.addFriend("Alice");
        List<String> snapshot = module.friends();
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add("Bob"));
        module.removeFriend("Zoe");
        assertEquals(Arrays.asList("Zoe", "Alice"), snapshot);
        assertEquals(Collections.singletonList("Alice"), module.friends());
    }
}
