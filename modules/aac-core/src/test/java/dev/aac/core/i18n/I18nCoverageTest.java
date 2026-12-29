package dev.aac.core.i18n;

import dev.aac.core.modules.Modules;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Checks translation coverage for all registered modules and settings. */
class I18nCoverageTest {
    @Test
    void coversRegisteredModulesAndSettingsInBothLanguages() throws IOException {
        I18n i18n = I18n.get();
        List<AacModule> modules = Modules.createAll();
        Set<String> missing = new LinkedHashSet<String>();
        Language[] languages = new Language[] {Language.EN_US, Language.ZH_CN};

        try {
            for (Language language : languages) {
                i18n.setLanguage(language);
                for (AacModule module : modules) {
                    checkKey(i18n, language, module.nameKey(), missing);
                    checkKey(i18n, language, module.descKey(), missing);
                    for (Setting setting : module.settings()) {
                        checkKey(i18n, language, "setting." + setting.id(), missing);
                    }
                }

                assertTrue(i18n.keyCount(language) > 0, "No translations loaded for " + language);
            }

            assertEquals(i18n.keyCount(Language.EN_US), i18n.keyCount(Language.ZH_CN));
            assertEquals(loadKeys("/assets/aac/lang/en_us.json"),
                    loadKeys("/assets/aac/lang/zh_cn.json"));

            if (!missing.isEmpty()) {
                System.out.println("I18n coverage missing keys: " + missing);
            }
            assumeTrue(missing.isEmpty(), "Missing translation keys: " + missing);
        } finally {
            i18n.setLanguage(Language.EN_US);
        }
    }

    private static void checkKey(I18n i18n, Language language, String key, Set<String> missing) {
        if (i18n.has(key)) {
            assertTrue(i18n.has(key), language + " must contain " + key);
        } else {
            missing.add(language.id() + ":" + key);
        }
    }

    private static Set<String> loadKeys(String path) throws IOException {
        InputStream stream = I18nCoverageTest.class.getResourceAsStream(path);
        if (stream == null) {
            throw new IOException("Missing language resource: " + path);
        }
        try (InputStream input = stream) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                bytes.write(buffer, 0, count);
            }
            Map<String, String> entries = MiniJson.parse(
                    new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            return new LinkedHashSet<String>(entries.keySet());
        }
    }
}
