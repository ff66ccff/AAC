package dev.aac.core.state;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonTest {

    @Test
    void strictParsingRejectsAmbiguousInputWithoutChangingLegacyParsing() {
        String duplicate = "{\"k\":null,\"\\u006b\":1}";
        String unicodeDigit = "\"\\u00\uFF141\"";
        assertEquals(1L, Json.asObject(Json.parse(duplicate)).get("k"));
        assertEquals(1L, Json.parse("+01"));
        assertEquals("A", Json.parse(unicodeDigit));
        for (String text : Arrays.asList(duplicate, unicodeDigit, "+1", "01", "-01", "00.1")) {
            assertThrows(IllegalArgumentException.class, () -> Json.parseStrict(text));
        }
        assertEquals(Json.parse("[0,-0,0.1,1e+2]"), Json.parseStrict("[0,-0,0.1,1e+2]"));
    }

    @Test
    void parsesObjectsArraysAndPrimitives() {
        Object v = Json.parse(" { \"a\" : 1 , \"b\" : [ true , false , null , 2.5 , -3e2 , \"x\" ] } ");
        Map<String, Object> obj = Json.asObject(v);
        assertEquals(Long.valueOf(1L), obj.get("a"));
        List<Object> arr = Json.asArray(obj.get("b"));
        assertEquals(Boolean.TRUE, arr.get(0));
        assertEquals(Boolean.FALSE, arr.get(1));
        assertNull(arr.get(2));
        assertEquals(Double.valueOf(2.5), arr.get(3));
        assertEquals(Double.valueOf(-300.0), arr.get(4));
        assertEquals("x", arr.get(5));
    }

    @Test
    void parsesEscapesIncludingUnicode() {
        Object v = Json.parse("\"a\\\"b\\\\c\\/d\\b\\f\\n\\r\\t\\u4e2d\\uD83D\\uDE00\"");
        assertEquals("a\"b\\c/d\b\f\n\r\t\u4e2d\uD83D\uDE00", v);
    }

    @Test
    void roundTripsNestedStructure() {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("name", "Aim \"Assist\"\n");
        root.put("n", Double.valueOf(0.5));
        root.put("list", Arrays.<Object>asList(Long.valueOf(7L), Boolean.TRUE, null));
        String json = Json.stringify(root);
        Object back = Json.parse(json);
        assertEquals(json, Json.stringify(back));
        assertEquals(root, Json.asObject(back));
    }

    @Test
    void integralDoublesSerializeWithoutFraction() {
        assertEquals("3", Json.stringify(Double.valueOf(3.0)));
        assertEquals("0", Json.stringify(Double.valueOf(-0.0)));
        assertEquals("1.5", Json.stringify(Double.valueOf(1.5)));
        assertEquals("1.0E16", Json.stringify(Double.valueOf(1e16)));
        assertEquals("-4", Json.stringify(Long.valueOf(-4L)));
    }

    @Test
    void prettyOutputHasNewlinesAndTwoSpaceIndent() {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("b", Long.valueOf(1L));
        root.put("a", Arrays.<Object>asList("x", Boolean.TRUE));
        String pretty = Json.stringify(root, true);
        assertTrue(pretty.contains("\n"));
        assertTrue(pretty.contains("\n  \"b\": 1"));
        assertTrue(pretty.indexOf("\"b\"") < pretty.indexOf("\"a\""));
        assertEquals(pretty, Json.stringify(Json.parse(pretty), true));
        assertEquals("{}", Json.stringify(new LinkedHashMap<String, Object>(), true));
    }

    @Test
    void malformedInputThrowsWithPosition() {
        String[] bad = {"", "{", "[1,]", "{\"a\":}", "\"abc", "\"\\q\"", "tru", "01x", "\"\\u12\"", "{\"a\" 1}"};
        for (String s : bad) {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> Json.parse(s), s);
            assertTrue(ex.getMessage().contains("position"), "missing position for: " + s);
        }
        assertThrows(IllegalArgumentException.class, () -> Json.parse("1 2"));
    }

    @Test
    void typedHelpersFallBackToDefaults() {
        Map<String, Object> o = Json.asObject(Json.parse("{\"s\":\"hi\",\"b\":true,\"n\":4}"));
        assertEquals("hi", Json.asString(o.get("s"), "d"));
        assertEquals("d", Json.asString(o.get("b"), "d"));
        assertTrue(Json.asBool(o.get("b"), false));
        assertEquals(true, Json.asBool(o.get("s"), true));
        assertEquals(4.0, Json.asNumber(o.get("n"), 0.0));
        assertEquals(9.0, Json.asNumber(o.get("s"), 9.0));
        assertEquals(4, Json.asInt(o.get("n"), 0));
        assertEquals(2, Json.asInt(o.get("s"), 2));
        assertTrue(Json.asObject("not a map").isEmpty());
        assertTrue(Json.asArray(Long.valueOf(1)).isEmpty());
    }
}
