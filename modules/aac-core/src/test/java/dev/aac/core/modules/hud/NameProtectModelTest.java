package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Tests name replacement and null handling in {@link NameProtectModel}. */
class NameProtectModelTest {
    @Test
    void replacesEveryOccurrenceIgnoringCase() {
        NameProtectModel model = new NameProtectModel();
        model.setRealName("PlayerOne");
        model.setAlias("Guest");

        assertEquals("Guest met GUEST and guest.",
                model.protect("PlayerOne met PLAYERONE and playerone."));
    }

    @Test
    void returnsNullTextAndLeavesTextUnchangedWhenNotConfigured() {
        NameProtectModel model = new NameProtectModel();
        assertNull(model.protect(null));
        assertEquals("PlayerOne", model.protect("PlayerOne"));

        model.setRealName("PlayerOne");
        assertEquals("PlayerOne", model.protect("PlayerOne"));

        model.setAlias("Guest");
        model.setRealName("");
        assertEquals("PlayerOne", model.protect("PlayerOne"));
    }

    @Test
    void protectsMultipleLinesAndPreservesNullEntries() {
        NameProtectModel model = new NameProtectModel();
        model.setRealName("PlayerOne");
        model.setAlias("Guest");
        List<String> lines = Arrays.asList("Hello PlayerOne", null, "PLAYERONE left");

        List<String> protectedLines = model.protectAll(lines);

        assertNotSame(lines, protectedLines);
        assertEquals(Arrays.asList("Hello Guest", null, "Guest left"), protectedLines);
    }

    @Test
    void emptyAliasRemovesEveryOccurrence() {
        NameProtectModel model = new NameProtectModel();
        model.setRealName("PlayerOne");
        model.setAlias("");

        assertEquals("Hello !", model.protect("Hello PlayerOne!"));
    }

    @Test
    void exposesConfiguredNames() {
        NameProtectModel model = new NameProtectModel();
        model.setRealName("PlayerOne");
        model.setAlias("Guest");

        assertEquals("PlayerOne", model.realName());
        assertEquals("Guest", model.alias());
    }
}
