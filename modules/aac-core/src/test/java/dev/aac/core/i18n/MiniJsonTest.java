package dev.aac.core.i18n;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MiniJsonTest {
    @Test
    void parsesEscapedStrings() {
        Map<String, String> parsed = MiniJson.parse("{\"value\":\"quote: \\\" slash: \\\\ line: \\n tab: \\t unicode: \\u4e2d\"}");
        assertEquals("quote: \" slash: \\ line: \n tab: \t unicode: \u4E2D", parsed.get("value"));
    }

    @Test
    void parsesEmptyObject() {
        assertEquals(Collections.emptyMap(), MiniJson.parse(" { } \n"));
    }

    @Test
    void rejectsInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> MiniJson.parse(""));
        assertThrows(IllegalArgumentException.class, () -> MiniJson.parse("{\"a\":1}"));
        assertThrows(IllegalArgumentException.class, () -> MiniJson.parse("{\"a\":\"x\",}"));
        assertThrows(IllegalArgumentException.class, () -> MiniJson.parse("{\"a\":\"\\u12xz\"}"));
    }
}
