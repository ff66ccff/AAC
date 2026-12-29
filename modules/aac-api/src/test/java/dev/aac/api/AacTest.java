package dev.aac.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AacTest {
    @Test
    void exposesStableClientMetadata() {
        assertEquals("AAC", Aac.NAME);
        assertEquals("Aether Assist Client", Aac.FULL_NAME);
        assertEquals("0.1.0", Aac.VERSION);
    }
}