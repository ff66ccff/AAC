package dev.aac.core.state;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

/** Shared storage for the ClickGUI panel layout and the independent HUD snapshot. */
public final class LayoutStore {
    private static final String PANELS = "clickGuiLayout";
    private final AtomicJsonFile config;
    private final AtomicJsonFile hud;

    public LayoutStore(Path home) {
        config = config(home.resolve(MenuKeyConfig.FILE_NAME));
        hud = new AtomicJsonFile(home.resolve("hud.json"), root -> {
            for (Object entry : root.values()) {
                Map<String, Object> position = Json.asObject(entry);
                if (!ProfileValidator.isInteger(position.get("x")) || !ProfileValidator.isInteger(position.get("y"))) {
                    throw new IllegalArgumentException("Invalid HUD position");
                }
            }
        });
    }

    static AtomicJsonFile config(Path file) {
        return new AtomicJsonFile(file, root -> {
            if (root.containsKey(PANELS) && !(root.get(PANELS) instanceof Map)) {
                throw new IllegalArgumentException("Invalid panel layout");
            }
            Object key = root.get(MenuKeyConfig.JSON_KEY);
            if (root.containsKey(MenuKeyConfig.JSON_KEY) && (!ProfileValidator.isInteger(key)
                    || !MenuKeyConfig.isValidMenuKey(((Number) key).intValue()))) {
                throw new IllegalArgumentException("Invalid menu key");
            }
        });
    }

    public Map<String, Object> readPanels() throws IOException {
        Map<String, Object> root = config.read();
        return root == null ? null : Json.asObject(root.get(PANELS));
    }

    public void writePanels(Map<String, Object> layout) throws IOException {
        config.update(root -> root.put(PANELS, layout));
    }

    public Map<String, Object> readHud() throws IOException {
        return hud.read();
    }

    public void writeHud(Map<String, Object> layout) throws IOException {
        hud.update(root -> {
            root.clear();
            root.putAll(layout);
        });
    }
}
