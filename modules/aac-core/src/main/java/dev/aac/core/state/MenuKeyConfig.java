package dev.aac.core.state;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persistent ClickGUI menu-key binding stored in the AAC home config file.
 * The default is LWJGL key code 41 (Keyboard.KEY_GRAVE, the tilde/grave key).
 */
public final class MenuKeyConfig {
    /** LWJGL Keyboard.KEY_GRAVE, the tilde/grave key above Tab. */
    public static final int DEFAULT_KEY = 41;
    public static final String FILE_NAME = "config.json";
    public static final String JSON_KEY = "menuKey";

    private final Path file;
    private int key;

    private MenuKeyConfig(Path file, int key) {
        this.file = file;
        this.key = isValidMenuKey(key) ? key : DEFAULT_KEY;
    }

    /** Loads the menu key from a JSON config file, falling back to the default on any error. */
    public static MenuKeyConfig load(Path file) {
        int loaded = DEFAULT_KEY;
        if (file != null && Files.isRegularFile(file)) {
            try {
                String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                Map<String, Object> root = Json.asObject(Json.parse(text));
                Object value = root.get(JSON_KEY);
                if (value instanceof Number) {
                    int parsed = ((Number) value).intValue();
                    if (isValidMenuKey(parsed)) {
                        loaded = parsed;
                    }
                }
            } catch (IOException | RuntimeException ignored) {
            }
        }
        return new MenuKeyConfig(file, loaded);
    }

    /** Creates a memory-only configuration for tests and previews. */
    public static MenuKeyConfig inMemory() {
        return new MenuKeyConfig(null, DEFAULT_KEY);
    }

    public int key() {
        return key;
    }

    /**
     * Updates the menu key and attempts to save it. Returns true if the key code
     * was accepted, even if saving failed.
     */
    public boolean setKey(int keyCode) {
        if (!isValidMenuKey(keyCode)) {
            return false;
        }
        key = keyCode;
        save();
        return true;
    }

    public void reset() {
        setKey(DEFAULT_KEY);
    }

    public boolean save() {
        return file != null && write(file, key);
    }

    /** Writes {@code menuKey} into the config file while preserving other JSON fields. */
    public static boolean write(Path file, int keyCode) {
        if (file == null || !isValidMenuKey(keyCode)) {
            return false;
        }
        try {
            Map<String, Object> root = new LinkedHashMap<String, Object>();
            if (Files.isRegularFile(file)) {
                try {
                    String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                    root = Json.asObject(Json.parse(text));
                } catch (RuntimeException ignored) {
                }
            }
            root.put(JSON_KEY, Long.valueOf(keyCode));
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path tmp = Files.createTempFile(parent, "aac-config-", ".tmp");
            try {
                Files.write(tmp, Json.stringify(root, true).getBytes(StandardCharsets.UTF_8));
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(tmp);
            }
            return true;
        } catch (IOException | RuntimeException ignored) {
            return false;
        }
    }

    /** Keyboard codes 2..255 are valid; Escape (1) is reserved for closing interfaces. */
    public static boolean isValidMenuKey(int keyCode) {
        return keyCode >= 2 && keyCode <= 255;
    }
}
