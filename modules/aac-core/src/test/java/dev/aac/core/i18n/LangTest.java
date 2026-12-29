package dev.aac.core.i18n;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LangTest {
    @Test
    void translatesApplicationTitle() {
        String title = Lang.tr("app.title");
        assertFalse(title.trim().isEmpty());
        assertTrue(title.contains("AAC"));
    }
}
