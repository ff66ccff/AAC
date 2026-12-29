package dev.aac.core.i18n;

import java.util.LinkedHashMap;
import java.util.Map;

/** Minimal parser for a flat JSON object whose keys and values are strings. */
final class MiniJson {
    private final String input;
    private int position;

    private MiniJson(String input) {
        if (input == null) throw new IllegalArgumentException("JSON input is null");
        this.input = input;
    }

    static Map<String, String> parse(String input) {
        MiniJson parser = new MiniJson(input);
        return parser.parseObject();
    }

    private Map<String, String> parseObject() {
        Map<String, String> result = new LinkedHashMap<String, String>();
        whitespace();
        expect('{');
        whitespace();
        if (take('}')) {
            finish();
            return result;
        }
        while (true) {
            whitespace();
            String key = string();
            whitespace();
            expect(':');
            whitespace();
            String value = string();
            if (result.put(key, value) != null) fail("duplicate key");
            whitespace();
            if (take('}')) break;
            expect(',');
        }
        finish();
        return result;
    }

    private String string() {
        expect('"');
        StringBuilder value = new StringBuilder();
        while (position < input.length()) {
            char c = input.charAt(position++);
            if (c == '"') return value.toString();
            if (c < 0x20) fail("unescaped control character");
            if (c != '\\') {
                value.append(c);
                continue;
            }
            if (position >= input.length()) fail("unfinished escape");
            char escaped = input.charAt(position++);
            switch (escaped) {
                case '"': value.append('"'); break;
                case '\\': value.append('\\'); break;
                case '/': value.append('/'); break;
                case 'b': value.append('\b'); break;
                case 'f': value.append('\f'); break;
                case 'n': value.append('\n'); break;
                case 'r': value.append('\r'); break;
                case 't': value.append('\t'); break;
                case 'u': value.append(unicodeEscape()); break;
                default: fail("invalid escape");
            }
        }
        fail("unterminated string");
        return "";
    }

    private char unicodeEscape() {
        if (position + 4 > input.length()) fail("incomplete unicode escape");
        int value = 0;
        for (int i = 0; i < 4; i++) {
            int digit = Character.digit(input.charAt(position++), 16);
            if (digit < 0) fail("invalid unicode escape");
            value = (value << 4) | digit;
        }
        return (char) value;
    }

    private void whitespace() {
        while (position < input.length()) {
            char c = input.charAt(position);
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') position++;
            else return;
        }
    }

    private boolean take(char expected) {
        if (position < input.length() && input.charAt(position) == expected) {
            position++;
            return true;
        }
        return false;
    }

    private void expect(char expected) {
        if (!take(expected)) fail("expected '" + expected + "'");
    }

    private void finish() {
        whitespace();
        if (position != input.length()) fail("trailing content");
    }

    private void fail(String message) {
        throw new IllegalArgumentException(message + " at position " + position);
    }
}
