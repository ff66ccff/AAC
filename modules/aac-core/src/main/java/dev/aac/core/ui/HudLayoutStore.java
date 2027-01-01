package dev.aac.core.ui;

import dev.aac.core.state.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;

/** Global layout shared by all profiles. The exchange file is never loaded automatically. */
public final class HudLayoutStore {
    public enum Load { DEFAULTS, LOADED, RECOVERED, DAMAGED }

    private final Path primary;
    private final Path backup;
    private final Path exchange;

    public HudLayoutStore(Path home) {
        primary = home.resolve("hud.json");
        backup = home.resolve("hud.json.bak");
        exchange = home.resolve("hud-layout.json");
    }

    public Load load(HudEditorState state) {
        if (Files.notExists(primary) && Files.notExists(backup)) {
            state.reset();
            return Load.DEFAULTS;
        }
        try {
            state.load(read(primary));
            return Load.LOADED;
        } catch (IOException invalid) {
            try {
                state.load(read(backup));
                return Load.RECOVERED;
            } catch (IOException unavailable) {
                state.reset();
                return Load.DAMAGED;
            }
        }
    }

    public void save(HudEditorState state) throws IOException {
        Map<String, Object> previous = null;
        if (Files.isRegularFile(primary)) {
            try {
                previous = read(primary);
            } catch (IOException invalid) {
                // Never rotate a corrupt primary over a known good backup.
            }
        }
        if (previous != null) write(backup, previous);
        else {
            try {
                read(backup);
            } catch (IOException unavailable) {
                write(backup, state.toMap());
            }
        }
        write(primary, state.toMap());
    }

    public void exportLayout(HudEditorState state) throws IOException {
        write(exchange, state.toMap());
    }

    /** Return a detached, validated document so a failed import cannot affect history or disk. */
    public Map<String, Object> importLayout() throws IOException {
        return read(exchange);
    }

    private static Map<String, Object> read(Path file) throws IOException {
        if (!Files.isRegularFile(file) || Files.size(file) > 65536) throw new IOException("Invalid layout file");
        byte[] bytes = Files.readAllBytes(file);
        try {
            Object parsed = Json.parse(new String(bytes, StandardCharsets.UTF_8));
            if (!(parsed instanceof Map)) throw new IllegalArgumentException("Expected layout object");
            HudEditorState checked = new HudEditorState();
            for (Map.Entry<String, Object> item : Json.asObject(parsed).entrySet()) {
                if (HudWidgetRegistry.byId(item.getKey()) == null) throw new IllegalArgumentException("Unknown widget");
                checked.readEntry(item.getKey(), item.getValue());
            }
            return checked.toMap();
        } catch (RuntimeException invalid) {
            throw new IOException("Invalid HUD layout", invalid);
        }
    }

    private static void write(Path path, Map<String, Object> data) throws IOException {
        Path dir = Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(dir, "hud-", ".tmp");
        try {
            Files.write(temp, Json.stringify(data, true).getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
