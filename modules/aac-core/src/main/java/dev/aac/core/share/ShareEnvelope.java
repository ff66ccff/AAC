package dev.aac.core.share;

import dev.aac.core.state.Json;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable v1 configuration. Use {@link ShareCodec#create} or {@link ShareCodec#decode}.
 * The payload is the original JSON object text, including whitespace and number spelling.
 * The timestamp is supplied by the caller as milliseconds since the Unix epoch.
 *
 * <p>The lowercase SHA-256 covers the compact UTF-8 JSON of the first six fields
 * in the order below, with metadata sorted by key. The digest and reserved null
 * signature are excluded. Anyone can recompute the digest, so it cannot identify
 * the sender or authenticate a configuration.</p>
 */
public final class ShareEnvelope {
    public static final int SCHEMA_VERSION = 1;
    public static final String PAYLOAD_TYPE = "config";
    public static final String ENCODING = "utf-8";

    public final long createdAtMillis;
    public final Map<String, String> metadata;
    public final String payloadJson;
    public final String sha256;

    ShareEnvelope(String payloadJson, long createdAtMillis, Map<String, String> sortedMetadata) {
        this.payloadJson = payloadJson;
        this.createdAtMillis = createdAtMillis;
        this.metadata = Collections.unmodifiableMap(sortedMetadata);
        this.sha256 = digest(Json.stringify(fields()));
    }

    Map<String, Object> fields() {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("schemaVersion", SCHEMA_VERSION);
        fields.put("payloadType", PAYLOAD_TYPE);
        fields.put("encoding", ENCODING);
        fields.put("createdAtMillis", createdAtMillis);
        fields.put("metadata", metadata);
        fields.put("payload", payloadJson);
        return fields;
    }

    private static String digest(String json) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(json.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte b : bytes) {
                hex.append(Character.forDigit((b & 0xff) >>> 4, 16));
                hex.append(Character.forDigit(b & 15, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
