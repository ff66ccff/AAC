package dev.aac.core.state;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal JSON reader/writer for the generic value model used by profiles and module state.
 *
 * <p>Mapped types: objects become {@code LinkedHashMap<String,Object>} (key order is preserved),
 * arrays become {@code ArrayList<Object>}, JSON strings become {@code String}, integral numbers
 * become {@code Long}, fractional or exponent numbers become {@code Double}, and literals become
 * {@code Boolean} or {@code null}.</p>
 *
 * <p>Number formatting on output: integral doubles (for example {@code 3.0}) are written without
 * a fractional part ({@code "3"}) when the value is finite, equal to its nearest integer and has
 * an absolute value below {@code 1e15}; every other double uses {@link Double#toString(double)}.
 * {@code Long} values are always written as plain integers. Non-finite doubles
 * ({@code NaN}, infinities) are written as {@code null} because JSON has no such literals.</p>
 */
public final class Json {
    private static final int MAX_DEPTH = 256;
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private Json() {
    }

    /**
     * Parses a JSON document.
     *
     * @param text JSON source, must not be null
     * @return the parsed generic value
     * @throws IllegalArgumentException if the input is null or malformed; the message contains
     *         the character position of the problem
     */
    public static Object parse(String text) {
        return parse(text, false);
    }

    /**
     * Parses untrusted JSON, rejecting duplicate names, unpaired surrogates,
     * non-JSON number syntax, non-finite results and non-ASCII escape digits.
     * Callers must bound the input size before parsing.
     */
    public static Object parseStrict(String text) {
        return parse(text, true);
    }

    private static Object parse(String text, boolean strict) {
        if (text == null) {
            throw new IllegalArgumentException("JSON input is null at position 0");
        }
        Parser p = new Parser(text, strict);
        p.skipWs();
        Object value = p.value(0);
        p.skipWs();
        if (p.pos != p.len) {
            throw p.error("Unexpected trailing content");
        }
        return value;
    }

    /** Serializes a value as compact JSON. */
    public static String stringify(Object value) {
        return stringify(value, false);
    }

    /**
     * Serializes a value as JSON.
     *
     * @param value generic value (maps, lists, strings, numbers, booleans, null)
     * @param pretty when true uses a two-space indent and line breaks; key order is preserved
     * @return the JSON text
     */
    public static String stringify(Object value, boolean pretty) {
        StringBuilder sb = new StringBuilder();
        write(value, sb, 0, pretty);
        return sb.toString();
    }

    /** Returns the value as a map, or an empty map when it is not a JSON object. */
    public static Map<String, Object> asObject(Object value) {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        if (value instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) value).entrySet()) {
                out.put(String.valueOf(e.getKey()), e.getValue());
            }
        }
        return out;
    }

    /** Returns the value as a list, or an empty list when it is not a JSON array. */
    public static List<Object> asArray(Object value) {
        List<Object> out = new ArrayList<Object>();
        if (value instanceof List) {
            for (Object o : (List<?>) value) {
                out.add(o);
            }
        }
        return out;
    }

    /** Returns the string value, or {@code def} when the value is not a String. */
    public static String asString(Object value, String def) {
        return value instanceof String ? (String) value : def;
    }

    /** Returns the boolean value, or {@code def} when the value is not a Boolean. */
    public static boolean asBool(Object value, boolean def) {
        return value instanceof Boolean ? ((Boolean) value).booleanValue() : def;
    }

    /** Returns the numeric value as a double, or {@code def} when the value is not a Number. */
    public static double asNumber(Object value, double def) {
        return value instanceof Number ? ((Number) value).doubleValue() : def;
    }

    /** Returns the numeric value rounded toward zero to an int, or {@code def} when not a Number. */
    public static int asInt(Object value, int def) {
        return value instanceof Number ? ((Number) value).intValue() : def;
    }

    private static void write(Object value, StringBuilder sb, int depth, boolean pretty) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof String) {
            writeString((String) value, sb);
        } else if (value instanceof Boolean) {
            sb.append(((Boolean) value).booleanValue() ? "true" : "false");
        } else if (value instanceof Number) {
            writeNumber((Number) value, sb);
        } else if (value instanceof Map) {
            writeObject((Map<?, ?>) value, sb, depth, pretty);
        } else if (value instanceof Iterable) {
            writeArray((Iterable<?>) value, sb, depth, pretty);
        } else {
            writeString(String.valueOf(value), sb);
        }
    }

    private static void writeNumber(Number n, StringBuilder sb) {
        if (n instanceof Double || n instanceof Float) {
            double d = n.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                sb.append("null");
            } else if (d == Math.rint(d) && Math.abs(d) < 1e15) {
                sb.append((long) d);
            } else {
                sb.append(Double.toString(d));
            }
        } else {
            sb.append(n.toString());
        }
    }

    private static void writeObject(Map<?, ?> map, StringBuilder sb, int depth, boolean pretty) {
        if (map.isEmpty()) {
            sb.append("{}");
            return;
        }
        sb.append('{');
        boolean first = true;
        for (Map.Entry<?, ?> e : map.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            if (pretty) {
                sb.append('\n');
                indent(sb, depth + 1);
            }
            writeString(String.valueOf(e.getKey()), sb);
            sb.append(pretty ? ": " : ":");
            write(e.getValue(), sb, depth + 1, pretty);
        }
        if (pretty) {
            sb.append('\n');
            indent(sb, depth);
        }
        sb.append('}');
    }

    private static void writeArray(Iterable<?> list, StringBuilder sb, int depth, boolean pretty) {
        if (!list.iterator().hasNext()) {
            sb.append("[]");
            return;
        }
        sb.append('[');
        boolean first = true;
        for (Object item : list) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            if (pretty) {
                sb.append('\n');
                indent(sb, depth + 1);
            }
            write(item, sb, depth + 1, pretty);
        }
        if (pretty) {
            sb.append('\n');
            indent(sb, depth);
        }
        sb.append(']');
    }

    private static void indent(StringBuilder sb, int depth) {
        for (int i = 0; i < depth; i++) {
            sb.append("  ");
        }
    }

    private static void writeString(String s, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append("\\u00").append(HEX[(c >> 4) & 0xF]).append(HEX[c & 0xF]);
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
    }

    private static final class Parser {
        private final String text;
        private final int len;
        private final boolean strict;
        private int pos;

        Parser(String text, boolean strict) {
            this.text = text;
            this.len = text.length();
            this.strict = strict;
        }

        IllegalArgumentException error(String msg) {
            return new IllegalArgumentException(msg + " at position " + pos);
        }

        void skipWs() {
            while (pos < len) {
                char c = text.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        Object value(int depth) {
            if (depth > MAX_DEPTH) {
                throw error("Nesting too deep");
            }
            if (pos >= len) {
                throw error("Unexpected end of input");
            }
            char c = text.charAt(pos);
            switch (c) {
                case '{': return object(depth);
                case '[': return array(depth);
                case '"': return string();
                case 't': return literal("true", Boolean.TRUE);
                case 'f': return literal("false", Boolean.FALSE);
                case 'n': return literal("null", null);
                default:
                    if (c == '-' || (!strict && c == '+') || isDigit(c)) {
                        return number();
                    }
                    throw error("Unexpected character '" + c + "'");
            }
        }

        private Object literal(String word, Object result) {
            if (!text.startsWith(word, pos)) {
                throw error("Invalid literal");
            }
            pos += word.length();
            return result;
        }

        private Map<String, Object> object(int depth) {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            pos++; // '{'
            skipWs();
            if (pos < len && text.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipWs();
                if (pos >= len || text.charAt(pos) != '"') {
                    throw error("Expected object key");
                }
                String key = string();
                if (strict && map.containsKey(key)) {
                    throw error("Duplicate object key");
                }
                skipWs();
                if (pos >= len || text.charAt(pos) != ':') {
                    throw error("Expected ':'");
                }
                pos++;
                skipWs();
                map.put(key, value(depth + 1));
                skipWs();
                if (pos >= len) {
                    throw error("Unterminated object");
                }
                char c = text.charAt(pos++);
                if (c == '}') {
                    return map;
                }
                if (c != ',') {
                    pos--;
                    throw error("Expected ',' or '}'");
                }
            }
        }

        private List<Object> array(int depth) {
            List<Object> list = new ArrayList<Object>();
            pos++; // '['
            skipWs();
            if (pos < len && text.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (true) {
                skipWs();
                list.add(value(depth + 1));
                skipWs();
                if (pos >= len) {
                    throw error("Unterminated array");
                }
                char c = text.charAt(pos++);
                if (c == ']') {
                    return list;
                }
                if (c != ',') {
                    pos--;
                    throw error("Expected ',' or ']'");
                }
            }
        }

        private String string() {
            pos++; // opening quote
            StringBuilder sb = new StringBuilder();
            while (true) {
                if (pos >= len) {
                    throw error("Unterminated string");
                }
                char c = text.charAt(pos++);
                if (c == '"') {
                    if (strict) {
                        checkSurrogates(sb);
                    }
                    return sb.toString();
                }
                if (c == '\\') {
                    if (pos >= len) {
                        throw error("Unterminated escape");
                    }
                    char e = text.charAt(pos++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u': sb.append(unicodeEscape()); break;
                        default:
                            pos--;
                            throw error("Invalid escape '\\" + e + "'");
                    }
                } else if (c < 0x20) {
                    pos--;
                    throw error("Unescaped control character");
                } else {
                    sb.append(c);
                }
            }
        }

        private void checkSurrogates(StringBuilder value) {
            for (int i = 0; i < value.length(); i++) {
                if (Character.isSurrogate(value.charAt(i))) {
                    if (!Character.isSupplementaryCodePoint(value.codePointAt(i))) {
                        throw error("Unpaired surrogate");
                    }
                    i++;
                }
            }
        }

        private char unicodeEscape() {
            if (pos + 4 > len) {
                throw error("Incomplete unicode escape");
            }
            int v = 0;
            for (int i = 0; i < 4; i++) {
                char digit = text.charAt(pos + i);
                int d = Character.digit(digit, 16);
                if (d < 0 || (strict && digit > 127)) {
                    pos += i;
                    throw error("Invalid hex digit in unicode escape");
                }
                v = (v << 4) | d;
            }
            pos += 4;
            return (char) v;
        }

        private Object number() {
            int start = pos;
            if (text.charAt(pos) == '-' || text.charAt(pos) == '+') {
                pos++;
            }
            int digits = 0;
            while (pos < len && isDigit(text.charAt(pos))) {
                pos++;
                digits++;
            }
            if (digits == 0 || (strict && digits > 1 && text.charAt(pos - digits) == '0')) {
                throw error("Invalid number");
            }
            boolean floating = false;
            if (pos < len && text.charAt(pos) == '.') {
                pos++;
                floating = true;
                int frac = 0;
                while (pos < len && isDigit(text.charAt(pos))) {
                    pos++;
                    frac++;
                }
                if (frac == 0) {
                    throw error("Invalid fraction");
                }
            }
            if (pos < len && (text.charAt(pos) == 'e' || text.charAt(pos) == 'E')) {
                pos++;
                floating = true;
                if (pos < len && (text.charAt(pos) == '+' || text.charAt(pos) == '-')) {
                    pos++;
                }
                int exp = 0;
                while (pos < len && isDigit(text.charAt(pos))) {
                    pos++;
                    exp++;
                }
                if (exp == 0) {
                    throw error("Invalid exponent");
                }
            }
            String raw = text.substring(start, pos);
            if (!floating) {
                try {
                    return Long.valueOf(Long.parseLong(raw));
                } catch (NumberFormatException ignored) {
                    // fall through to double for huge integers
                }
            }
            try {
                double value = Double.parseDouble(raw);
                if (strict && !Double.isFinite(value)) {
                    throw error("Non-finite number");
                }
                return Double.valueOf(value);
            } catch (NumberFormatException e) {
                pos = start;
                throw error("Invalid number '" + raw + "'");
            }
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }
    }
}
