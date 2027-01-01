package dev.aac.core.state;

import java.util.LinkedHashMap;
import java.util.Map;

/** Named snapshot of module state; the map is deep-copied on construction. */
public final class Profile {
    public static final int SCHEMA_VERSION = 1;

    private final String name;
    private final Map<String, Object> moduleState;

    /** Creates a profile, deep-copying the state map through JSON serialization. */
    public Profile(String name, Map<String, Object> state) {
        if (name == null) {
            throw new IllegalArgumentException("Profile name must not be null");
        }
        Object copy = Json.parse(Json.stringify(state == null ? new LinkedHashMap<String, Object>() : state));
        this.name = name;
        this.moduleState = Json.asObject(copy);
    }

    /** Returns the profile name. */
    public String name() {
        return name;
    }

    /** Returns a deep copy of the module state map. */
    public Map<String, Object> state() {
        return Json.asObject(Json.parse(Json.stringify(moduleState)));
    }

    /** Returns a new profile with the given name and a deep copy of this state. */
    public Profile copy(String newName) {
        return new Profile(newName, moduleState);
    }
}
