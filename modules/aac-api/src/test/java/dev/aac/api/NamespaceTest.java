package dev.aac.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NamespaceTest {
    @Test
    void declaresAllRuntimeMappingNamespacesInStableOrder() {
        assertArrayEquals(new Namespace[] {
                Namespace.OBF,
                Namespace.SRG,
                Namespace.CB,
                Namespace.NAMED
        }, Namespace.values());
    }

    @Test
    void exposesEnumNamesAsStableIdentifiers() {
        assertEquals("OBF", Namespace.OBF.name());
        assertEquals("SRG", Namespace.SRG.name());
        assertEquals("CB", Namespace.CB.name());
        assertEquals("NAMED", Namespace.NAMED.name());
    }
}