package dev.aac.core.state;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;

/** Stores named profiles as JSON files inside a directory and exports them as Base64 codes. */
public final class ProfileStore {
    private final Path directory;

    /** Creates a store rooted at the given directory (created lazily on save). */
    public ProfileStore(Path directory) {
        if (directory == null) {
            throw new IllegalArgumentException("Directory must not be null");
        }
        this.directory = directory;
    }

    /** Returns the sorted profile names found in the directory. */
    public List<String> list() {
        TreeSet<String> names = new TreeSet<>();
        if (!Files.isDirectory(directory)) return Collections.emptyList();
        try (Stream<Path> stream = Files.list(directory)) {
            stream.forEach(p -> {
                String file = p.getFileName().toString();
                if (!Files.isRegularFile(p)) return;
                String suffix = file.endsWith(".json.bak") ? ".json.bak" : ".json";
                if (!file.endsWith(suffix)) return;
                String name = file.substring(0, file.length() - suffix.length());
                if (name.equals(sanitizeName(name))) names.add(name);
            });
        } catch (IOException e) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(new ArrayList<>(names));
    }

    /** Loads a profile by name; throws IllegalArgumentException if it does not exist. */
    public Profile load(String name) throws IOException {
        Map<String, Object> root = fileFor(name).read();
        if (root == null) throw new IllegalArgumentException("Profile not found");
        return new Profile(Json.asString(root.get("name"), name), Json.asObject(root.get("moduleState")));
    }

    /** Retains metadata such as a preset description when refreshing its module state. */
    public void save(Profile profile) throws IOException {
        Map<String, Object> fields = encode(profile);
        fileFor(profile.name()).update(root -> root.putAll(fields));
    }

    public void create(Profile profile) throws IOException {
        Map<String, Object> fields = encode(profile);
        fileFor(profile.name()).update(root -> {
            if (!root.isEmpty()) throw new IllegalArgumentException("Profile already exists");
            root.putAll(fields);
        });
    }

    public boolean delete(String name) {
        try {
            return fileFor(name).delete();
        } catch (IOException e) {
            return false;
        }
    }

    public String export(Profile profile) {
        byte[] bytes = Json.stringify(encode(profile)).getBytes(StandardCharsets.UTF_8);
        return Base64.getEncoder().encodeToString(bytes);
    }

    public Profile importFrom(String code) {
        if (code == null) throw new IllegalArgumentException("Missing profile code");
        byte[] bytes = Base64.getDecoder().decode(code.replaceAll("\\s+", ""));
        Map<String, Object> root = AtomicJsonFile.decode(bytes);
        try {
            validate(root);
        } catch (IOException unsupported) {
            throw new IllegalArgumentException("Unsupported profile schema", unsupported);
        }
        if (!root.containsKey("name")) throw new IllegalArgumentException("Missing profile name");
        return new Profile((String) root.get("name"), Json.asObject(root.get("moduleState")));
    }

    private static Map<String, Object> encode(Profile profile) {
        if (profile == null) throw new IllegalArgumentException("Missing profile");
        checkName(profile.name());
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schemaVersion", Profile.SCHEMA_VERSION);
        root.put("name", profile.name());
        Map<String, Object> state = profile.state();
        ProfileValidator.checkStructure(state);
        root.put("moduleState", state);
        return root;
    }

    private static void checkName(Object value) {
        if (!(value instanceof String) || !value.equals(sanitizeName((String) value))) {
            throw new IllegalArgumentException("Invalid profile name");
        }
    }

    private static void validate(Map<String, Object> root) throws IOException {
        // Unversioned runtime files (v0) and v1 presets share the same moduleState map.
        // Upgrade on the next explicit save/export. Never roll back a newer format.
        for (String key : new String[] {"schemaVersion", "version"}) {
            if (!root.containsKey(key)) continue;
            Object version = root.get(key);
            if (!(version instanceof Number) || ((Number) version).doubleValue() < 0
                    || ((Number) version).doubleValue() > Profile.SCHEMA_VERSION
                    || !ProfileValidator.isInteger(version)) {
                throw new IOException("Unsupported profile schema");
            }
        }
        if (root.containsKey("name")) checkName(root.get("name"));
        if (!(root.get("moduleState") instanceof Map)) throw new IllegalArgumentException("Missing module state");
        ProfileValidator.checkStructure(Json.asObject(root.get("moduleState")));
    }

    /** Only use for startup defaults. Switching must distinguish a failed load from an empty profile. */
    public Profile loadOrDefault(String name) {
        try {
            return load(name);
        } catch (IOException | IllegalArgumentException e) {
            return new Profile(name == null ? "default" : name, new LinkedHashMap<String, Object>());
        }
    }

    /** Normalizes a profile name to characters [A-Za-z0-9_- ], max 32 chars, falling back to "default". */
    public static String sanitizeName(String raw) {
        if (raw == null) {
            return "default";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < raw.length() && sb.length() < 32; i++) {
            char c = raw.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == ' ';
            if (ok) {
                sb.append(c);
            }
        }
        String out = sb.toString().trim();
        if (out.isEmpty()) {
            return "default";
        }
        return out;
    }

    private AtomicJsonFile fileFor(String name) {
        checkName(name);
        return new AtomicJsonFile(directory.resolve(name + ".json"), ProfileStore::validate);
    }
}
