package dev.aac.core.state;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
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
        if (!trimmed.isEmpty()) {
            names.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
        }
    }

    /** Removes a friend by name, ignoring case and surrounding whitespace. */
    public void remove(String name) {
        if (name != null) {
            names.remove(name.trim().toLowerCase(Locale.ROOT));
        }
    }

    /** Checks membership, ignoring case and surrounding whitespace. */
    public boolean isFriend(String name) {
        return name != null && names.containsKey(name.trim().toLowerCase(Locale.ROOT));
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

    /** Replaces all friends with valid names from the supplied list, if present. */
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
