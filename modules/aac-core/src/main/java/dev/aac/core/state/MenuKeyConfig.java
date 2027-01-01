package dev.aac.core.state;

import java.io.IOException;
import java.nio.file.Path;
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
    private volatile int key;

    private MenuKeyConfig(Path file, int key) {
        this.file = file;
        this.key = isValidMenuKey(key) ? key : DEFAULT_KEY;
    }

    /** Loads the menu key from a JSON config file, falling back to the default on any error. */
    public static MenuKeyConfig load(Path file) {
        int loaded = DEFAULT_KEY;
        if (file != null) {
            try {
                Map<String, Object> root = LayoutStore.config(file).read();
                if (root != null) loaded = Json.asInt(root.get(JSON_KEY), DEFAULT_KEY);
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

    /** Changes the menu key and persists it; returns false for an invalid key code. */
    public synchronized boolean setKey(int keyCode) {
        if (!isValidMenuKey(keyCode)) {
            return false;
        }
        if (file != null && !write(file, keyCode)) return false;
        key = keyCode;
        return true;
    }

    public void reset() {
        setKey(DEFAULT_KEY);
    }

    public synchronized boolean save() {
        return file != null && write(file, key);
    }

    /** Writes {@code menuKey} into the config file while preserving other JSON fields. */
    public static boolean write(Path file, int keyCode) {
        if (file == null || !isValidMenuKey(keyCode)) {
            return false;
        }
        try {
            LayoutStore.config(file).update(root -> root.put(JSON_KEY, keyCode));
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
