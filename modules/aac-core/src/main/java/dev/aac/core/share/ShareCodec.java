package dev.aac.core.share;

import dev.aac.core.state.Json;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import static dev.aac.core.share.ShareFormatException.Reason.*;

/**
 * Offline v1 format. The share text is unpadded Base64URL of the UTF-8 envelope JSON.
 * All entry points reject malformed input with {@link ShareFormatException}.
 * Decoding validates the format only and never applies the configuration.
 */
public final class ShareCodec {
    public static final int MAX_PAYLOAD_BYTES = 64 * 1024;
    public static final int MAX_METADATA_ENTRIES = 16;
    public static final int MAX_METADATA_VALUE_BYTES = 256;
    // Payload escaping can double its size. Metadata controls can expand sixfold.
    public static final int MAX_JSON_BYTES = 160 * 1024;
    public static final int MAX_TEXT_LENGTH = (MAX_JSON_BYTES * 4 + 2) / 3;

    private static final Pattern KEY = Pattern.compile("[A-Za-z][A-Za-z0-9_.-]{0,63}");
    private static final Pattern CHECKSUM = Pattern.compile("[0-9a-f]{64}");
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    private ShareCodec() {
    }

    /**
     * Creates a checked snapshot. Metadata keys are 1-64 ASCII letters, digits,
     * dots, underscores or hyphens and must start with a letter.
     */
    public static ShareEnvelope create(String payloadJson, long createdAtMillis, Map<String, String> metadata) {
        return validate(payloadJson, createdAtMillis, metadata);
    }

    private static ShareEnvelope validate(String payloadJson, long createdAtMillis, Map<?, ?> metadata) {
        if (createdAtMillis < 0 || metadata == null) {
            throw new ShareFormatException(INVALID_FIELD);
        }
        if (metadata.size() > MAX_METADATA_ENTRIES) {
            throw new ShareFormatException(TOO_LARGE);
        }
        Map<String, String> sorted = new TreeMap<>();
        for (Map.Entry<?, ?> entry : metadata.entrySet()) {
            String key = string(entry.getKey());
            String value = string(entry.getValue());
            if (!KEY.matcher(key).matches()) {
                throw new ShareFormatException(INVALID_FIELD);
            }
            checkSize(value, MAX_METADATA_VALUE_BYTES);
            sorted.put(key, value);
        }
        parseObject(payloadJson, MAX_PAYLOAD_BYTES);
        return new ShareEnvelope(payloadJson, createdAtMillis, sorted);
    }

    /** Serializes the complete envelope in fixed field order. */
    public static String toJson(ShareEnvelope envelope) {
        if (envelope == null) {
            throw new ShareFormatException(INVALID_FIELD);
        }
        Map<String, Object> fields = envelope.fields();
        fields.put("sha256", envelope.sha256);
        fields.put("signature", null);
        return Json.stringify(fields);
    }

    /** Reads a JSON envelope, checking its version before interpreting v1 fields. */
    public static ShareEnvelope fromJson(String json) {
        Map<?, ?> fields = parseObject(json, MAX_JSON_BYTES);
        Object version = fields.get("schemaVersion");
        if (!(version instanceof Long)) {
            throw new ShareFormatException(INVALID_FIELD);
        }
        if ((Long) version != ShareEnvelope.SCHEMA_VERSION) {
            throw new ShareFormatException(UNSUPPORTED_VERSION);
        }
        if (fields.size() != 8
                || !ShareEnvelope.PAYLOAD_TYPE.equals(fields.get("payloadType"))
                || !ShareEnvelope.ENCODING.equals(fields.get("encoding"))
                || !(fields.get("createdAtMillis") instanceof Long)
                || !(fields.get("metadata") instanceof Map)
                || !fields.containsKey("signature") || fields.get("signature") != null) {
            throw new ShareFormatException(INVALID_FIELD);
        }
        String checksum = string(fields.get("sha256"));
        if (!CHECKSUM.matcher(checksum).matches()) {
            throw new ShareFormatException(INVALID_FIELD);
        }
        ShareEnvelope envelope = validate(string(fields.get("payload")),
                (Long) fields.get("createdAtMillis"), (Map<?, ?>) fields.get("metadata"));
        if (!envelope.sha256.equals(checksum)) {
            throw new ShareFormatException(CHECKSUM_MISMATCH);
        }
        return envelope;
    }

    public static String encode(ShareEnvelope envelope) {
        return ENCODER.encodeToString(toJson(envelope).getBytes(StandardCharsets.UTF_8));
    }

    public static ShareEnvelope decode(String text) {
        if (text == null || text.isEmpty()) {
            throw new ShareFormatException(INVALID_BASE64URL);
        }
        if (text.length() > MAX_TEXT_LENGTH) {
            throw new ShareFormatException(TOO_LARGE);
        }
        byte[] bytes;
        try {
            bytes = Base64.getUrlDecoder().decode(text);
        } catch (IllegalArgumentException invalid) {
            throw new ShareFormatException(INVALID_BASE64URL);
        }
        // The JDK also accepts padding and nonzero unused bits in the last digit.
        if (!ENCODER.encodeToString(bytes).equals(text)) {
            throw new ShareFormatException(INVALID_BASE64URL);
        }
        try {
            return fromJson(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString());
        } catch (CharacterCodingException invalid) {
            throw new ShareFormatException(INVALID_UTF8);
        }
    }

    private static String string(Object value) {
        if (!(value instanceof String)) {
            throw new ShareFormatException(INVALID_FIELD);
        }
        return (String) value;
    }

    private static Map<?, ?> parseObject(String json, int limit) {
        checkSize(json, limit);
        Object parsed;
        try {
            parsed = Json.parseStrict(json);
        } catch (IllegalArgumentException invalid) {
            throw new ShareFormatException(INVALID_JSON);
        }
        if (!(parsed instanceof Map)) {
            throw new ShareFormatException(INVALID_FIELD);
        }
        return (Map<?, ?>) parsed;
    }

    private static void checkSize(String text, int limit) {
        if (text == null) {
            throw new ShareFormatException(INVALID_FIELD);
        }
        if (text.length() > limit) {
            throw new ShareFormatException(TOO_LARGE);
        }
        try {
            if (StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap(text)).remaining() > limit) {
                throw new ShareFormatException(TOO_LARGE);
            }
        } catch (CharacterCodingException invalid) {
            throw new ShareFormatException(INVALID_UTF8);
        }
    }
}
