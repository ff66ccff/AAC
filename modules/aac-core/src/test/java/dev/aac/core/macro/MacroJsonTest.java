package dev.aac.core.macro;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.singletonList;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MacroJsonTest {
    private static final String ROW = "{\"id\":\"a\",\"name\":\"Sample\",\"description\":\"\","
            + "\"version\":1,\"contentRef\":\"ref\",\"tags\":[\"Blue\"],\"permissions\":[\"notes.read\"]}";
    private static final String DOCUMENT = document(ROW);
    private final MacroLibrary library = new MacroLibrary();

    @Test
    void readsSchemaOneAndReplacesRatherThanMerging() {
        library.create(original());
        library.importJson(" \n" + DOCUMENT + "\t");
        MacroEntry expected = new MacroEntry("a", "Sample", "", 1, "ref",
                singletonList("Blue"), singletonList("notes.read"));
        assertEquals(singletonList(expected), library.entries());
        assertEquals(DOCUMENT, library.toJson());
        library.importJson("{\"entries\":[], \"schemaVersion\":1}");
        assertEquals(0, library.size());
        assertEquals(document(""), library.toJson());
    }

    @Test
    void roundTripsEscapesAndUnicodeWithDeterministicIdAndLabelOrdering() throws IOException {
        MacroEntry first = new MacroEntry("a", "\u793a\u4f8b \ud83d\udcd6", "a\"b\\c\r\n\t", Integer.MAX_VALUE,
                "item:1", asList("z", "Blue", "\u7ec4"), asList("notes:write", "notes:read"));
        library.create(original());
        library.create(first);
        String json = library.toJson();
        MacroLibrary other = new MacroLibrary();
        other.create(first);
        other.create(original());
        assertEquals(json, other.toJson());

        ByteArrayOutputStream out = new ByteArrayOutputStream() {
            @Override public void close() { throw new AssertionError("Output closed"); }
            @Override public void flush() { throw new AssertionError("Output flushed"); }
        };
        library.writeTo(out);
        assertArrayEquals(json.getBytes(UTF_8), out.toByteArray());
        ByteArrayInputStream in = new ByteArrayInputStream(out.toByteArray()) {
            @Override public int read(byte[] data, int offset, int length) {
                return super.read(data, offset, Math.min(1, length));
            }
            @Override public void close() { throw new AssertionError("Input closed"); }
        };
        MacroLibrary restored = new MacroLibrary();
        restored.readFrom(in);
        assertEquals(first, restored.get("a").get());
        assertEquals(json, restored.toJson());
    }

    @Test
    void rejectsMalformedDocumentsUnknownSchemasAndDuplicateKeysAtomically() {
        library.create(original());
        for (String invalid : asList(null, "", "null", "{}", "[]", "{", DOCUMENT + "x",
                DOCUMENT.substring(0, DOCUMENT.length() - 1), document(ROW + ","),
                "{\"entries\":[]}", "{\"schemaVersion\":1,\"entries\":false}",
                "{\"schemaVersion\":1,\"entries\":[],\"extra\":true}",
                "{\"schemaVersion\":2,\"schemaVersion\":1,\"entries\":[]}",
                document(ROW.replace("\"id\":", "\"\\u0069d\":\"b\",\"id\":")),
                document(ROW.replace("Sample", "\\udc00")), document(ROW.replace("Sample", "\ud800")),
                document(ROW.replace("Sample", "\\q")), document(ROW.replace("Sample", "x\ny")))) {
            reject(invalid);
        }
        for (String version : asList("0", "2", "null", "\"1\"", "1.0", "1e0", "01", "+1")) {
            reject("{\"schemaVersion\":" + version + ",\"entries\":[]}");
        }
    }

    @Test
    void rejectsDuplicateIdsMistypedFieldsAndInvalidVersionsAfterValidRows() {
        library.create(original());
        reject(document(ROW + "," + ROW.replace("\"version\":1", "\"version\":2")));
        String second = ROW.replace("\"a\"", "\"b\"");
        for (String invalid : asList("null", "[]", "false", second.replace("\"description\":\"\",", ""),
                second.replace("\"contentRef\"", "\"unknown\""), second.replace("\"ref\"", "null"),
                second.replace("\"Sample\"", "2"), second.replace("\"id\":\"b\"", "\"id\":\"\""),
                second.replace("[\"Blue\"]", "{}"), second.replace("[\"Blue\"]", "[null]"),
                second.replace("[\"Blue\"]", "[\"x\",\"X\"]"), second.replace("[\"notes.read\"]", "false"),
                second.replace("[\"notes.read\"]", "[1]"), second.replace("\"notes.read\"", "\"*\""))) {
            reject(document(ROW + "," + invalid));
        }
        for (String version : asList("0", "-1", "1.5", "1.0", "1e0", "2147483648", "9223372036854775808",
                "\"1\"", "null", "true", "01", "+1")) {
            reject(document(ROW + "," + second.replace("\"version\":1", "\"version\":" + version)));
        }
    }

    @Test
    void stopsAtFirstExcessByteAndRejectsMalformedUtf8WithinOtherwiseValidText() {
        library.create(original());
        byte[] spaces = new byte[MacroLibrary.MAX_JSON_BYTES + 50];
        Arrays.fill(spaces, (byte) ' ');
        ByteArrayInputStream oversized = new ByteArrayInputStream(spaces);
        assertThrows(IllegalArgumentException.class, () -> library.readFrom(oversized));
        assertEquals(49, oversized.available());
        byte[] damaged = DOCUMENT.getBytes(UTF_8);
        damaged[DOCUMENT.indexOf("Sample")] = (byte) 0xff;
        assertThrows(IllegalArgumentException.class, () -> library.readFrom(new ByteArrayInputStream(damaged)));
        assertEquals(singletonList(original()), library.entries());
    }

    @Test
    void propagatesStreamErrorsWithoutCommittingPartialReads() {
        library.create(original());
        InputStream brokenInput = new InputStream() {
            int index;
            @Override public int read() throws IOException {
                if (index == DOCUMENT.length()) throw new IOException("Read failed");
                return DOCUMENT.charAt(index++);
            }
        };
        OutputStream brokenOutput = new OutputStream() {
            @Override public void write(int b) throws IOException { throw new IOException("Write failed"); }
        };
        assertThrows(IOException.class, () -> library.readFrom(brokenInput));
        assertThrows(IOException.class, () -> library.writeTo(brokenOutput));
        assertEquals(singletonList(original()), library.entries());
    }

    private void reject(String json) {
        assertThrows(IllegalArgumentException.class, () -> library.importJson(json));
        assertEquals(singletonList(original()), library.entries());
    }

    private static String document(String rows) {
        return "{\"schemaVersion\":1,\"entries\":[" + rows + "]}";
    }

    private static MacroEntry original() {
        return new MacroEntry("before", "Previous", "", 1, "previous", emptyList(), emptyList());
    }
}
