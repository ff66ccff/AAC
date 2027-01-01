package dev.aac.core.share;

import dev.aac.core.state.Json;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static dev.aac.core.share.ShareFormatException.Reason.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShareCodecTest {
    // Independently computed over the compact JSON through the payload field.
    private static final String DIGEST = "e8cd4d211b8fab963031545af971596a"
            + "ad23623fdf98f58f0161b96ac68b04fa";
    private static final String DOCUMENT = "{\"schemaVersion\":1,\"payloadType\":\"config\","
            + "\"encoding\":\"utf-8\",\"createdAtMillis\":42,\"metadata\":{\"a\":\"one\",\"z\":\"two\"},"
            + "\"payload\":\"{\\\"n\\\":1}\",\"sha256\":\"" + DIGEST + "\",\"signature\":null}";

    @Test
    void matchesFixedV1VectorAndSnapshotsMetadataInSortedOrder() {
        Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("z", "two");
        metadata.put("a", "one");
        ShareEnvelope original = ShareCodec.create("{\"n\":1}", 42, metadata);
        metadata.clear();
        assertEquals(DIGEST, original.sha256);
        assertEquals(DOCUMENT, ShareCodec.toJson(original));
        assertEquals(asText(DOCUMENT), ShareCodec.encode(original));
        assertThrows(UnsupportedOperationException.class, () -> original.metadata.put("a", "new"));

        ShareEnvelope reordered = ShareCodec.fromJson(DOCUMENT.replace(
                "\"a\":\"one\",\"z\":\"two\"", "\"z\":\"two\",\"a\":\"one\""));
        assertEquals(ShareCodec.encode(original), ShareCodec.encode(reordered));
        assertEquals(ShareCodec.encode(original), ShareCodec.encode(ShareCodec.decode(asText(DOCUMENT))));
    }

    @Test
    void roundTripsOriginalUnicodeWhitespaceNumbersAndEscapes() {
        String payload = " \r\n{\"label\":\"\u96ea\uD83D\uDE80\\n\\\"\\\\\", \"v\":[-0,1.00,2e+3,"
                + "true,null,{\"u\":\"\\uD83D\\uDE80\"}]}\t";
        Map<String, String> metadata = Collections.singletonMap("label.v_1-a", "\u03bb\uD83D\uDE80\n");
        ShareEnvelope original = ShareCodec.create(payload, Long.MAX_VALUE, metadata);
        String text = ShareCodec.encode(original);
        assertTrue(text.matches("[A-Za-z0-9_-]+"));
        ShareEnvelope decoded = ShareCodec.decode(text);
        assertEquals(payload, decoded.payloadJson);
        assertEquals(metadata, decoded.metadata);
        assertEquals(Long.MAX_VALUE, decoded.createdAtMillis);
        assertEquals(original.sha256, decoded.sha256);
        assertEquals(text, ShareCodec.encode(decoded));
    }

    @Test
    void reportsUnsupportedVersionBeforeInterpretingFutureFields() {
        rejects(UNSUPPORTED_VERSION, () -> ShareCodec.decode(asText("{\"schemaVersion\":2,\"future\":true}")));
        rejects(UNSUPPORTED_VERSION, () -> ShareCodec.fromJson(with("schemaVersion", 0)));
        rejects(INVALID_FIELD, () -> ShareCodec.fromJson(with("schemaVersion", "1")));
        rejects(INVALID_FIELD, () -> ShareCodec.fromJson(DOCUMENT.replace("Version\":1", "Version\":1.0")));
    }

    @Test
    void requiresAllAndOnlyV1FieldsWithExactTypes() {
        Map<String, Object> fields = fields();
        for (String name : fields.keySet()) {
            Map<String, Object> missing = new LinkedHashMap<>(fields);
            missing.remove(name);
            rejects(INVALID_FIELD, () -> ShareCodec.fromJson(Json.stringify(missing)));
            if (!"signature".equals(name)) {
                rejects(INVALID_FIELD, () -> ShareCodec.fromJson(with(name, null)));
            }
        }
        rejects(INVALID_FIELD, () -> ShareCodec.fromJson(with("extra", null)));
        rejects(INVALID_FIELD, () -> ShareCodec.fromJson(with("payloadType", "other")));
        rejects(INVALID_FIELD, () -> ShareCodec.fromJson(with("encoding", "other")));
        rejects(INVALID_FIELD, () -> ShareCodec.fromJson(with("createdAtMillis", -1)));
        rejects(INVALID_FIELD, () -> ShareCodec.fromJson(with("createdAtMillis", 1.5)));
        rejects(INVALID_FIELD, () -> ShareCodec.fromJson(with("metadata", Collections.emptyList())));
        rejects(INVALID_FIELD, () -> ShareCodec.fromJson(with("metadata", Collections.singletonMap("a", 1))));
        rejects(INVALID_FIELD, () -> ShareCodec.fromJson(with("payload", Collections.emptyMap())));
        rejects(INVALID_FIELD, () -> ShareCodec.fromJson(with("signature", "")));
    }

    @Test
    void detectsChangesToPayloadTimeAndMetadataEvenInWellFormedText() {
        rejects(CHECKSUM_MISMATCH, () -> ShareCodec.decode(asText(with("payload", "{\"n\":2}"))));
        rejects(CHECKSUM_MISMATCH, () -> ShareCodec.fromJson(with("payload", "{\"n\":1} ")));
        rejects(CHECKSUM_MISMATCH, () -> ShareCodec.fromJson(with("createdAtMillis", 43)));
        rejects(CHECKSUM_MISMATCH, () -> ShareCodec.fromJson(DOCUMENT.replace("two", "changed")));
    }

    @Test
    void distinguishesCorruptDigestFromMalformedDigest() {
        rejects(CHECKSUM_MISMATCH, () -> ShareCodec.fromJson(with("sha256", "0" + DIGEST.substring(1))));
        for (String bad : Arrays.asList("", DIGEST.substring(1), DIGEST + "0", repeat('g', 64), repeat('A', 64))) {
            rejects(INVALID_FIELD, () -> ShareCodec.fromJson(with("sha256", bad)));
        }
    }

    @Test
    void rejectsDuplicateKeysIncludingEscapedNamesAndNestedPayloads() {
        rejects(INVALID_JSON, () -> ShareCodec.fromJson("{\"schemaVersion\":1," + DOCUMENT.substring(1)));
        rejects(INVALID_JSON, () -> ShareCodec.fromJson(DOCUMENT.replace("\"z\"", "\"\\u0061\"")));
        rejects(INVALID_JSON, () -> ShareCodec.fromJson(with("payload", "{\"k\":[{\"a\":null,\"a\":2}]}")));
    }

    @Test
    void rejectsInvalidAndExcessivelyDeepDocumentsWithoutEchoingInput() {
        rejects(INVALID_JSON, () -> create(""));
        rejects(INVALID_JSON, () -> ShareCodec.fromJson(""));
        for (String invalid : Arrays.asList("{}{}", "{", "{\"a\":+1}", "{\"a\":-01}",
                "{\"n\":1e999}", "{\"v\":\"\\uD800\"}", "{\"v\":\"\\uDC00\"}",
                "{\"v\":\"\\u000\uff11\"}", "{\"x\":\"\n\"}", "{\"a\":1,}",
                "{\"a\":" + repeat('[', 2000) + repeat(']', 2000) + "}")) {
            rejects(INVALID_JSON, () -> create(invalid));
            rejects(INVALID_JSON, () -> ShareCodec.decode(asText(invalid)));
        }
        for (String scalar : Arrays.asList("null", "[]", "false", "\"{}\"", "0")) {
            rejects(INVALID_FIELD, () -> create(scalar));
            rejects(INVALID_FIELD, () -> ShareCodec.fromJson(scalar));
        }
    }

    @Test
    void rejectsInvalidUtf8AndUnpairedRawSurrogates() {
        String invalid = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[]{(byte) 0xc0, (byte) 0xaf});
        rejects(INVALID_UTF8, () -> ShareCodec.decode(invalid));
        rejects(INVALID_UTF8, () -> create("{\"v\":\"\uD800\"}"));
        rejects(INVALID_UTF8, () -> ShareCodec.create("{}", 0, Collections.singletonMap("a", "\uDC00")));
    }

    @Test
    void rejectsPaddingWhitespaceStandardAlphabetAndNonCanonicalBits() {
        String valid = asText(DOCUMENT);
        assertFalse(valid.contains("="));
        for (String invalid : Arrays.asList(null, "", "A", "++//", "e31", "e30=", valid + "=",
                " " + valid, valid + "\n", valid + "!", valid + "\u2603")) {
            rejects(INVALID_BASE64URL, () -> ShareCodec.decode(invalid));
        }
    }

    @Test
    void checksEnvelopeAndTextBoundsBeforeParsing() {
        String exact = DOCUMENT + repeat(' ', ShareCodec.MAX_JSON_BYTES - DOCUMENT.length());
        assertEquals(ShareCodec.MAX_TEXT_LENGTH, asText(exact).length());
        assertEquals(DIGEST, ShareCodec.decode(asText(exact)).sha256);
        rejects(TOO_LARGE, () -> ShareCodec.fromJson(exact + " "));
        rejects(TOO_LARGE, () -> ShareCodec.decode(repeat('!', ShareCodec.MAX_TEXT_LENGTH + 1)));
        rejects(TOO_LARGE, () -> ShareCodec.fromJson(repeat('\u96ea', ShareCodec.MAX_JSON_BYTES / 3 + 1)));
    }

    @Test
    void acceptsWorstCaseEscapingAtLimitsAndRejectsOneExtraByte() {
        String payload = "{" + repeat('\t', ShareCodec.MAX_PAYLOAD_BYTES - 2) + "}";
        Map<String, String> metadata = new LinkedHashMap<>();
        for (int i = 0; i < ShareCodec.MAX_METADATA_ENTRIES; i++) {
            metadata.put(repeat('a', 63) + (char) ('a' + i), repeat('\u0001', ShareCodec.MAX_METADATA_VALUE_BYTES));
        }
        ShareEnvelope largest = ShareCodec.create(payload, Long.MAX_VALUE, metadata);
        ShareEnvelope decoded = ShareCodec.decode(ShareCodec.encode(largest));
        assertEquals(payload, decoded.payloadJson);
        assertEquals(metadata, decoded.metadata);
        rejects(TOO_LARGE, () -> create(payload + " "));
        rejects(TOO_LARGE, () -> ShareCodec.fromJson(with("payload", payload + " ")));
        metadata.put("another", "");
        rejects(TOO_LARGE, () -> ShareCodec.create("{}", 0, metadata));
    }

    @Test
    void countsPayloadAndMetadataInUtf8Bytes() {
        String payload = "{\"x\":\"" + repeat('\u00e9', (ShareCodec.MAX_PAYLOAD_BYTES - 8) / 2) + "\"}";
        assertEquals(ShareCodec.MAX_PAYLOAD_BYTES, payload.getBytes(UTF_8).length);
        assertEquals(payload, ShareCodec.decode(ShareCodec.encode(create(payload))).payloadJson);
        rejects(TOO_LARGE, () -> create(payload + " "));
        String value = repeat('\u00e9', ShareCodec.MAX_METADATA_VALUE_BYTES / 2);
        ShareCodec.create("{}", 0, Collections.singletonMap("a", value));
        rejects(TOO_LARGE, () -> ShareCodec.create("{}", 0, Collections.singletonMap("a", value + "x")));
    }

    @Test
    void rejectsMissingInputsAndInvalidMetadataAtCreation() {
        rejects(INVALID_FIELD, () -> ShareCodec.encode(null));
        rejects(INVALID_FIELD, () -> ShareCodec.fromJson(null));
        rejects(INVALID_FIELD, () -> create(null));
        rejects(INVALID_FIELD, () -> ShareCodec.create("{}", -1, Collections.emptyMap()));
        rejects(INVALID_FIELD, () -> ShareCodec.create("{}", 0, null));
        rejects(INVALID_FIELD, () -> ShareCodec.create("{}", 0, Collections.singletonMap("a", null)));
        for (String key : Arrays.asList(null, "", "1", "a b", "a\n", "\u03bb", repeat('a', 65))) {
            rejects(INVALID_FIELD, () -> ShareCodec.create("{}", 0, Collections.singletonMap(key, "v")));
        }
    }

    private static ShareEnvelope create(String payload) {
        return ShareCodec.create(payload, 0, Collections.emptyMap());
    }

    private static Map<String, Object> fields() {
        return Json.asObject(Json.parse(DOCUMENT));
    }

    private static String with(String field, Object value) {
        Map<String, Object> fields = fields();
        fields.put(field, value);
        return Json.stringify(fields);
    }

    private static String asText(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(UTF_8));
    }

    private static String repeat(char value, int length) {
        char[] chars = new char[length];
        Arrays.fill(chars, value);
        return new String(chars);
    }

    private static void rejects(ShareFormatException.Reason expected, Executable action) {
        ShareFormatException failure = assertThrows(ShareFormatException.class, action);
        assertEquals(expected, failure.reason);
        assertEquals(expected.name(), failure.getMessage());
        assertNull(failure.getCause());
    }
}
