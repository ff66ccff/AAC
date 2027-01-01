package dev.aac.core.macro;

import dev.aac.core.state.Json;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.aac.core.macro.MacroLibrary.MAX_JSON_BYTES;
import static java.nio.charset.StandardCharsets.UTF_8;

final class MacroJson {
    private static final int SCHEMA_VERSION = 1;
    static final int EMPTY_BYTES = encode(Collections.emptyList()).getBytes(UTF_8).length;

    private MacroJson() {
    }

    static String encode(Iterable<MacroEntry> entries) {
        List<Object> rows = new ArrayList<>();
        for (MacroEntry entry : entries) {
            rows.add(row(entry));
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schemaVersion", SCHEMA_VERSION);
        root.put("entries", rows);
        return Json.stringify(root);
    }

    static int entryBytes(MacroEntry entry) {
        return Json.stringify(row(entry)).getBytes(UTF_8).length;
    }

    private static Map<String, Object> row(MacroEntry entry) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", entry.id());
        row.put("name", entry.name());
        row.put("description", entry.description());
        row.put("version", entry.version());
        row.put("contentRef", entry.contentRef());
        row.put("tags", entry.tags());
        row.put("permissions", entry.permissions());
        return row;
    }

    static MacroLibrary read(InputStream input) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        while (true) {
            int remaining = MAX_JSON_BYTES - bytes.size();
            int count = input.read(buffer, 0, Math.min(buffer.length, remaining + 1));
            if (count == -1) {
                break;
            }
            if (count > remaining) {
                throw new IllegalArgumentException("Macro JSON exceeds size limit");
            }
            bytes.write(buffer, 0, count);
        }
        try {
            CharBuffer json = UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray()));
            return parse(json.toString());
        } catch (CharacterCodingException e) {
            throw new IllegalArgumentException("Invalid UTF-8 in macro JSON", e);
        }
    }

    static MacroLibrary decode(String json) {
        if (json == null || json.length() > MAX_JSON_BYTES) {
            throw new IllegalArgumentException("Invalid macro JSON size");
        }
        try {
            if (UTF_8.newEncoder().encode(CharBuffer.wrap(json)).remaining() > MAX_JSON_BYTES) {
                throw new IllegalArgumentException("Macro JSON exceeds size limit");
            }
        } catch (CharacterCodingException e) {
            throw new IllegalArgumentException("Invalid Unicode in macro JSON", e);
        }
        return parse(json);
    }

    private static MacroLibrary parse(String json) {
        Map<?, ?> root = object(Json.parseStrict(json), 2);
        if (!Long.valueOf(SCHEMA_VERSION).equals(root.get("schemaVersion"))) {
            throw new IllegalArgumentException("Unsupported macro schema version");
        }
        List<?> entries = array(root.get("entries"), MacroLibrary.MAX_ENTRIES);
        MacroLibrary library = new MacroLibrary();
        for (Object item : entries) {
            Map<?, ?> row = object(item, 7);
            Object version = row.get("version");
            if (!(version instanceof Long) || (long) version < 1 || (long) version > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Invalid macro version");
            }
            library.create(new MacroEntry(string(row.get("id")), string(row.get("name")),
                    string(row.get("description")), ((Long) version).intValue(), string(row.get("contentRef")),
                    labels(row.get("tags")), labels(row.get("permissions"))));
        }
        return library;
    }

    // Every field is required and type-checked, so the count also rules out extra fields.
    private static Map<?, ?> object(Object value, int fields) {
        if (!(value instanceof Map) || ((Map<?, ?>) value).size() != fields) {
            throw new IllegalArgumentException("Unexpected macro object structure");
        }
        return (Map<?, ?>) value;
    }

    private static List<?> array(Object value, int limit) {
        if (!(value instanceof List) || ((List<?>) value).size() > limit) {
            throw new IllegalArgumentException("Expected a bounded array");
        }
        return (List<?>) value;
    }

    private static String string(Object value) {
        if (!(value instanceof String)) {
            throw new IllegalArgumentException("Expected a string");
        }
        return (String) value;
    }

    private static List<String> labels(Object value) {
        List<String> labels = new ArrayList<>();
        for (Object item : array(value, MacroEntry.MAX_LABELS)) {
            labels.add(string(item));
        }
        return labels;
    }
}
