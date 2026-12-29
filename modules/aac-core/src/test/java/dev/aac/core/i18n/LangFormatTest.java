package dev.aac.core.i18n;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Checks argument forwarding and fallback text in the translation facade. */
class LangFormatTest {
    @Test
    void substitutesRepeatedAndReorderedArgumentsInMissingKeys() {
        assertEquals("7 / Alex / 7 / {2}", Lang.trf("{1} / {0} / {1} / {2}", "Alex", 7));
    }

    @Test
    void distinguishesMissingArgumentsFromAnExplicitNullValue() {
        assertEquals("Value {0}", Lang.trf("Value {0}", (Object[]) null));
        assertEquals("Value null", Lang.trf("Value {0}", (Object) null));
        assertNull(Lang.trf(null, "ignored"));
    }

    @Test
    void resolvesKnownKeysWithoutChangingTheActiveLanguage() {
        assertEquals(Lang.tr("app.title"), Lang.trf("app.title", "unused"));
    }
}
