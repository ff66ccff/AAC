package dev.aac.core.state;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
        List<String> names = new ArrayList<String>();
        if (!Files.isDirectory(directory)) {
            return Collections.unmodifiableList(names);
        }
        try (Stream<Path> stream = Files.list(directory)) {
            stream.forEach(p -> {
                String file = p.getFileName().toString();
                if (file.endsWith(".json") && Files.isRegularFile(p)) {
                    names.add(file.substring(0, file.length() - 5));
                }
            });
        } catch (IOException ignored) {
            return Collections.unmodifiableList(names);
        }
        Collections.sort(names);
        return Collections.unmodifiableList(names);
    }

    /** Loads a profile by name; throws IllegalArgumentException if it does not exist. */
    public Profile load(String name) throws IOException {
        Path file = fileFor(name);
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("Profile not found: " + name);
        }
        String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        Object parsed = Json.parse(text);
        Map<String, Object> root = Json.asObject(parsed);
        String storedName = Json.asString(root.get("name"), name);
        Map<String, Object> state = Json.asObject(root.get("moduleState"));
        return new Profile(storedName, state);
    }

    /** Saves a profile atomically by writing a temp file and moving it into place. */
    public void save(Profile p) throws IOException {
        if (p == null) {
            throw new IllegalArgumentException("Profile must not be null");
        }
        Files.createDirectories(directory);
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("name", p.name());
        root.put("moduleState", p.state());
        Path target = fileFor(p.name());
        Path tmp = Files.createTempFile(directory, "profile-", ".tmp");
        try {
            Files.write(tmp, Json.stringify(root, true).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /** Deletes a profile; returns true when a file was removed. */
    public boolean delete(String name) {
        try {
            return Files.deleteIfExists(fileFor(name));
        } catch (IOException ignored) {
            return false;
        }
    }

    /** Encodes a profile as Base64 UTF-8 JSON containing "name" and "moduleState". */
    public String export(Profile p) {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("name", p.name());
        root.put("moduleState", p.state());
        byte[] bytes = Json.stringify(root).getBytes(StandardCharsets.UTF_8);
        return Base64.getEncoder().encodeToString(bytes);
    }

    /** Decodes a code produced by {@link #export(Profile)}. */
    public Profile importFrom(String code) {
        if (code == null) {
            throw new IllegalArgumentException("Import code must not be null");
        }
        byte[] bytes;
        try {
            bytes = Base64.getMimeDecoder().decode(code.trim());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid profile code: " + exception.getMessage());
        }
        String json = new String(bytes, StandardCharsets.UTF_8);
        Map<String, Object> root;
        try {
            root = Json.asObject(Json.parse(json));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid profile code: " + exception.getMessage());
        }
        Object nameValue = root.get("name");
        if (!(nameValue instanceof String) || ((String) nameValue).isEmpty()) {
            throw new IllegalArgumentException("Profile code has no name");
        }
        return new Profile((String) nameValue, Json.asObject(root.get("moduleState")));
    }

    /**
     * Loads a profile or returns an empty one if the file is missing, unreadable or malformed.
     * The fallback uses the requested name, or {@code "default"} for a null name.
     */
    public Profile loadOrDefault(String name) {
        try {
            return load(name);
        } catch (IOException | IllegalArgumentException ignored) {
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

    private Path fileFor(String name) {
        if (name == null) {
            throw new IllegalArgumentException("Profile name must not be null");
        }
        return directory.resolve(sanitizeName(name) + ".json");
    }
}
