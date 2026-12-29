package dev.aac.core.state;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProfileTest {

    @Test
    void constructorAndStateCreateDeepCopies() {
        List<Object> values = new ArrayList<Object>();
        values.add(Long.valueOf(3L));
        Map<String, Object> nested = new LinkedHashMap<String, Object>();
        nested.put("enabled", Boolean.TRUE);
        nested.put("values", values);
        Map<String, Object> input = new LinkedHashMap<String, Object>();
        input.put("combat", nested);

        Profile profile = new Profile("ranked", input);
        input.clear();
        values.add("changed outside");

        Map<String, Object> first = profile.state();
        Map<String, Object> firstNested = castMap(first.get("combat"));
        assertEquals("ranked", profile.name());
        assertEquals(Boolean.TRUE, firstNested.get("enabled"));
        assertEquals(1, castList(firstNested.get("values")).size());

        firstNested.put("enabled", Boolean.FALSE);
        Map<String, Object> second = profile.state();
        assertEquals(Boolean.TRUE, castMap(second.get("combat")).get("enabled"));
        assertNotSame(first, second);
    }

    @Test
    void nullStateIsEmptyAndCopyChangesOnlyTheName() {
        Profile empty = new Profile("default", null);
        assertEquals("default", empty.name());
        assertEquals(new LinkedHashMap<String, Object>(), empty.state());

        Map<String, Object> state = new LinkedHashMap<String, Object>();
        state.put("enabled", Boolean.TRUE);
        Profile renamed = new Profile("old", state).copy("new");
        assertEquals("new", renamed.name());
        assertEquals(state, renamed.state());
        assertThrows(IllegalArgumentException.class, () -> new Profile(null, state));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> castList(Object value) {
        return (List<Object>) value;
    }
}
