package dev.aac.core.i18n;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class LanguageTest {

    @Test
    void resolvesNormalizedIdsAndDefaultsUnknownValues() {
        assertEquals("en_us", Language.EN_US.id());
        assertEquals(Language.EN_US, Language.byId(null));
        assertEquals(Language.EN_US, Language.byId(" en-US "));
        assertEquals(Language.ZH_CN, Language.byId("ZH-cn"));
        assertEquals(Language.EN_US, Language.byId("fr_fr"));
    }

    @Test
    void nextCyclesThroughAllLanguages() {
        assertSame(Language.ZH_CN, Language.EN_US.next());
        assertSame(Language.EN_US, Language.ZH_CN.next());
    }
}
