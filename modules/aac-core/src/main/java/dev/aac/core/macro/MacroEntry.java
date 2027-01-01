package dev.aac.core.macro;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Immutable metadata. The content reference is opaque and permissions are
 * declarations only. Text limits count UTF-16 code units.
 */
public final class MacroEntry {
    public static final int MAX_ID_LENGTH = 64;
    public static final int MAX_NAME_LENGTH = 128;
    public static final int MAX_DESCRIPTION_LENGTH = 4096;
    public static final int MAX_CONTENT_REF_LENGTH = 512;
    public static final int MAX_LABEL_LENGTH = 64;
    public static final int MAX_LABELS = 32;

    private static final Pattern ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");
    private static final Pattern PERMISSION = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:-]*");

    private final String id;
    private final String name;
    private final String description;
    private final int version;
    private final String contentRef;
    private final Set<String> tags;
    private final Set<String> permissions;

    /**
     * IDs are case-sensitive. Versions start at one. The description may be
     * empty or multiline. Tags are unique ignoring case, permissions are exact.
     * Both collections may be empty. All fields are required.
     */
    public MacroEntry(String id, String name, String description, int version, String contentRef,
                      Collection<String> tags, Collection<String> permissions) {
        if (id == null || id.length() > MAX_ID_LENGTH || !ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid macro id");
        }
        if (version < 1) {
            throw new IllegalArgumentException("Expected a positive macro version");
        }
        this.id = id;
        this.name = text("name", name, MAX_NAME_LENGTH, false);
        this.description = text("description", description, MAX_DESCRIPTION_LENGTH, true);
        this.version = version;
        this.contentRef = text("contentRef", contentRef, MAX_CONTENT_REF_LENGTH, false);
        this.tags = labels(tags, false);
        this.permissions = labels(permissions, true);
    }

    private static String text(String field, String value, int limit, boolean multiline) {
        if (value == null || value.length() > limit) {
            throw new IllegalArgumentException("Invalid " + field);
        }
        if (!multiline && (value.isEmpty() || space(value.charAt(0)) || space(value.charAt(value.length() - 1)))) {
            throw new IllegalArgumentException("Invalid " + field);
        }
        for (int i = 0; i < value.length();) {
            int c = value.codePointAt(i);
            boolean lineSpace = multiline && (c == '\n' || c == '\r' || c == '\t');
            if (Character.getType(c) == Character.SURROGATE || (Character.isISOControl(c) && !lineSpace)) {
                throw new IllegalArgumentException("Invalid character in " + field);
            }
            i += Character.charCount(c);
        }
        return value;
    }

    private static boolean space(char c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c);
    }

    private static Set<String> labels(Collection<String> values, boolean permissions) {
        String field = permissions ? "permissions" : "tags";
        if (values == null || values.size() > MAX_LABELS) {
            throw new IllegalArgumentException("Invalid " + field);
        }
        Set<String> sorted = permissions ? new TreeSet<>() : new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String value : values) {
            text(field, value, MAX_LABEL_LENGTH, false);
            if ((permissions && !PERMISSION.matcher(value).matches()) || !sorted.add(value)) {
                throw new IllegalArgumentException("Invalid or duplicate value in " + field);
            }
        }
        return Collections.unmodifiableSet(new LinkedHashSet<>(sorted));
    }

    public String id() { return id; }
    public String name() { return name; }
    public String description() { return description; }
    public int version() { return version; }
    public String contentRef() { return contentRef; }
    public Set<String> tags() { return tags; }
    public Set<String> permissions() { return permissions; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof MacroEntry)) return false;
        MacroEntry entry = (MacroEntry) other;
        return version == entry.version && id.equals(entry.id) && name.equals(entry.name)
                && description.equals(entry.description) && contentRef.equals(entry.contentRef)
                && tags.equals(entry.tags) && permissions.equals(entry.permissions);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, description, version, contentRef, tags, permissions);
    }
}
