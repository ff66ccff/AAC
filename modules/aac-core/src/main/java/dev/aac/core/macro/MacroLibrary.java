package dev.aac.core.macro;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * In-memory macro metadata with independent JSON storage. Callers provide any
 * synchronization and own the streams. No content is resolved or executed.
 *
 * <p>The empty document is {@code {"schemaVersion":1,"entries":[]}}. Each
 * entry requires id, name, description, version, contentRef, tags and permissions.
 * The two versions are JSON integers, tags and permissions are string arrays,
 * and the other fields are strings. Unknown fields are rejected.</p>
 *
 * <p>The byte limit applies to incoming UTF-8 (including whitespace) and
 * compact exports. A failed import or edit leaves the library unchanged.</p>
 */
public final class MacroLibrary {
    public static final int MAX_ENTRIES = 1024;
    public static final int MAX_JSON_BYTES = 1024 * 1024;

    private static final Comparator<MacroEntry> BY_NAME = Comparator
            .comparing(MacroEntry::name, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(MacroEntry::id);

    private Map<String, MacroEntry> byId = new TreeMap<>();
    private int encodedBytes = MacroJson.EMPTY_BYTES;

    public int size() {
        return byId.size();
    }

    public Optional<MacroEntry> get(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** Adds a new ID, rejecting duplicates even when their versions differ. */
    public void create(MacroEntry entry) {
        Objects.requireNonNull(entry, "entry");
        if (byId.containsKey(entry.id())) {
            throw new IllegalArgumentException("Duplicate macro id");
        }
        if (size() >= MAX_ENTRIES) {
            throw new IllegalArgumentException("Too many macros");
        }
        // Account for the comma between adjacent entries in the compact JSON.
        put(entry, encodedBytes + (byId.isEmpty() ? 0 : 1));
    }

    /** Replaces an existing ID with a strictly newer version. */
    public void update(MacroEntry entry) {
        Objects.requireNonNull(entry, "entry");
        MacroEntry previous = byId.get(entry.id());
        if (previous == null || entry.version() <= previous.version()) {
            throw new IllegalArgumentException("Expected an existing macro and a newer version");
        }
        put(entry, encodedBytes - MacroJson.entryBytes(previous));
    }

    private void put(MacroEntry entry, int baseBytes) {
        int total = baseBytes + MacroJson.entryBytes(entry);
        if (total > MAX_JSON_BYTES) {
            throw new IllegalArgumentException("Macro library exceeds JSON size limit");
        }
        byId.put(entry.id(), entry);
        encodedBytes = total;
    }

    public boolean delete(String id) {
        MacroEntry removed = byId.remove(id);
        if (removed == null) {
            return false;
        }
        encodedBytes -= MacroJson.entryBytes(removed) + (byId.isEmpty() ? 0 : 1);
        return true;
    }

    /** Returns an immutable snapshot sorted by case-insensitive name, then ID. */
    public List<MacroEntry> entries() {
        return select(null);
    }

    /** Matches a whole tag ignoring case, in the same order as {@link #entries()}. */
    public List<MacroEntry> findByTag(String tag) {
        return select(Objects.requireNonNull(tag, "tag"));
    }

    private List<MacroEntry> select(String tag) {
        List<MacroEntry> result = new ArrayList<>();
        for (MacroEntry entry : byId.values()) {
            if (tag == null || entry.tags().stream().anyMatch(tag::equalsIgnoreCase)) {
                result.add(entry);
            }
        }
        result.sort(BY_NAME);
        return Collections.unmodifiableList(result);
    }

    /** Exports compact JSON in ID order, independent of insertion order. */
    public String toJson() {
        return MacroJson.encode(byId.values());
    }

    /** Writes UTF-8 without flushing or closing the output. */
    public void writeTo(OutputStream output) throws IOException {
        output.write(toJson().getBytes(StandardCharsets.UTF_8));
    }

    /** Replaces the whole library only after validating the entire document. */
    public void importJson(String json) {
        replaceWith(MacroJson.decode(json));
    }

    /** Reads one UTF-8 document to EOF without closing the input. */
    public void readFrom(InputStream input) throws IOException {
        replaceWith(MacroJson.read(input));
    }

    private void replaceWith(MacroLibrary replacement) {
        byId = replacement.byId;
        encodedBytes = replacement.encodedBytes;
    }
}
