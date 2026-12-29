package dev.aac.core.i18n;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class I18nTest {
    @Test
    void loadsBothLanguagesWithMatchingKeys() {
        I18n i18n = I18n.get();
        assertTrue(i18n.keyCount(Language.EN_US) >= 260);
        assertEquals(i18n.keyCount(Language.EN_US), i18n.keyCount(Language.ZH_CN));
        assertEquals(i18n.entries(Language.EN_US).keySet(), i18n.entries(Language.ZH_CN).keySet());
        assertNotNull(i18n.entries(Language.EN_US));
    }

    @Test
    void translatesWithFallbackAndArguments() {
        I18n i18n = I18n.get();
        assertEquals("missing.translation.key", i18n.tr(Language.ZH_CN, "missing.translation.key"));
        assertEquals("missing x", i18n.tr(Language.ZH_CN, "missing {0}", "x"));
        assertEquals("Version {version}", i18n.tr(Language.EN_US, "app.version", "1.2"));
    }

    @Test
    void notifiesListenersWhenLanguageChanges() {
        I18n i18n = I18n.get();
        AtomicReference<Language> observed = new AtomicReference<Language>();
        i18n.addListener(observed::set);
        Language next = i18n.language().next();
        i18n.setLanguage(next);
        assertEquals(next, observed.get());
    }

    @Test
    void resolvesLanguageIdsLeniently() {
        assertEquals(Language.ZH_CN, Language.byId("zh_CN"));
        assertEquals(Language.ZH_CN, Language.byId("zh-cn"));
        assertEquals(Language.ZH_CN, Language.byId("ZH_CN"));
        assertEquals(Language.EN_US, Language.byId("unknown"));
        assertEquals(Language.EN_US, Language.byId(null));
    }
}
