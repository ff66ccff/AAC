package dev.aac.core.state;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Stores friends in insertion order with case-insensitive name lookup. */
public final class FriendsModel {
    private final Map<String, String> names = new LinkedHashMap<String, String>();

    /** Adds a nonblank name, keeping the first spelling after trimming. */
    public void add(String name) {
        if (name == null) {
            return;
        }
        String trimmed = name.trim();
        if (!trimmed.chars().allMatch(Character::isWhitespace)) {
            names.putIfAbsent(key(trimmed), trimmed);
        }
    }

    /** Removes a friend by name, ignoring case and surrounding whitespace. */
    public void remove(String name) {
        if (name != null) {
            names.remove(key(name.trim()));
        }
    }

    /** Checks membership, ignoring case and surrounding whitespace. */
    public boolean isFriend(String name) {
        return name != null && names.containsKey(key(name.trim()));
    }

    /** Mirrors the upper-then-lower comparison used by String.equalsIgnoreCase. */
    private String key(String trimmed) {
        StringBuilder key = new StringBuilder(trimmed.length());
        for (int i = 0; i < trimmed.length();) {
            int codePoint = trimmed.codePointAt(i);
            key.appendCodePoint(Character.toLowerCase(Character.toUpperCase(codePoint)));
            i += Character.charCount(codePoint);
        }
        return key.toString();
    }

    /** Returns an immutable snapshot of the names in insertion order. */
    public Set<String> all() {
        return Collections.unmodifiableSet(new LinkedHashSet<String>(names.values()));
    }

    /** Returns the number of friends. */
    public int size() {
        return names.size();
    }

    /** Removes all friends. */
    public void clear() {
        names.clear();
    }

    /** Writes a copy of the ordered names under the friends key. */
    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("friends", new ArrayList<String>(names.values()));
        return out;
    }

    /** Replaces all friends with valid names. A missing or malformed list clears the model. */
    public void fromMap(Map<String, Object> in) {
        clear();
        Object value = in == null ? null : in.get("friends");
        if (value instanceof List<?>) {
            for (Object item : (List<?>) value) {
                if (item instanceof String) {
                    add((String) item);
                }
            }
        }
    }
}
