package dev.aac.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class EnvironmentTest {
    @Test
    void resolvesIdsCaseInsensitively() {
        assertSame(Environment.FORGE, Environment.byId("FoRgE"));
        assertSame(Environment.LUNAR, Environment.byId("lunar"));
        assertSame(Environment.FABRIC, Environment.byId("FABRIC"));
    }

    @Test
    void mapsNullAndUnknownIdsToUnknown() {
        assertSame(Environment.UNKNOWN, Environment.byId(null));
        assertSame(Environment.UNKNOWN, Environment.byId(""));
        assertSame(Environment.UNKNOWN, Environment.byId(" forge "));
        assertSame(Environment.UNKNOWN, Environment.byId("missing"));
    }

    @Test
    void exposesDistinctStableMetadataForEveryEnvironment() {
        Environment[] environments = Environment.values();
        assertEquals(9, environments.length);

        for (Environment environment : environments) {
            assertNotEquals("", environment.id());
            assertNotEquals("", environment.displayName());
            assertSame(environment, Environment.byId(environment.id()));
        }
    }
}