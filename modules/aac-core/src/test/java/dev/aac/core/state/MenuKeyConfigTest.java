package dev.aac.core.state;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuKeyConfigTest {
    @Test
    void defaultsToTildeGraveKey() {
        assertEquals(41, MenuKeyConfig.DEFAULT_KEY);
        MenuKeyConfig config = MenuKeyConfig.inMemory();
        assertEquals(MenuKeyConfig.DEFAULT_KEY, config.key());
        assertEquals("~", KeyNames.menuName(config.key()));
    }

    @Test
    void persistsCustomKeyAndReloadsIt(@TempDir Path dir) {
        Path file = dir.resolve(MenuKeyConfig.FILE_NAME);
        MenuKeyConfig config = MenuKeyConfig.load(file);
        assertEquals(MenuKeyConfig.DEFAULT_KEY, config.key());

        assertTrue(config.setKey(60));
        assertEquals(60, config.key());
        assertTrue(Files.isRegularFile(file));
        assertEquals(60, MenuKeyConfig.load(file).key());
    }

    @Test
    void resetRestoresAndPersistsDefault(@TempDir Path dir) {
        Path file = dir.resolve(MenuKeyConfig.FILE_NAME);
        MenuKeyConfig config = MenuKeyConfig.load(file);
        assertTrue(config.setKey(88));
        config.reset();
        assertEquals(MenuKeyConfig.DEFAULT_KEY, config.key());
        assertEquals(MenuKeyConfig.DEFAULT_KEY, MenuKeyConfig.load(file).key());
    }

    @Test
    void rejectsEscapeAndOutOfRangeCodes(@TempDir Path dir) {
        Path file = dir.resolve(MenuKeyConfig.FILE_NAME);
        MenuKeyConfig config = MenuKeyConfig.load(file);
        assertFalse(config.setKey(1));
        assertFalse(config.setKey(0));
        assertFalse(config.setKey(-1));
        assertFalse(config.setKey(256));
        assertFalse(config.setKey(1000));
        assertEquals(MenuKeyConfig.DEFAULT_KEY, config.key());
        assertFalse(Files.exists(file));
    }

    @Test
    void preservesUnknownConfigFieldsAndFallsBackOnBadValues(@TempDir Path dir) throws Exception {
        Path file = dir.resolve(MenuKeyConfig.FILE_NAME);
        Files.write(file, "{\"other\":\"keep\",\"menuKey\":60}".getBytes(StandardCharsets.UTF_8));
        MenuKeyConfig config = MenuKeyConfig.load(file);
        assertEquals(60, config.key());
        assertTrue(config.setKey(61));
        Object parsed = Json.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
        Map<String, Object> root = Json.asObject(parsed);
        assertEquals("keep", root.get("other"));
        assertEquals(61, Json.asInt(root.get(MenuKeyConfig.JSON_KEY), -1));

        // Exercise the no-backup fallback separately from recovery of the previous generation.
        Files.delete(file.resolveSibling("config.json.bak"));
        Files.write(file, "{\"menuKey\":1}".getBytes(StandardCharsets.UTF_8));
        assertEquals(MenuKeyConfig.DEFAULT_KEY, MenuKeyConfig.load(file).key());
        Files.write(file, "not json".getBytes(StandardCharsets.UTF_8));
        assertEquals(MenuKeyConfig.DEFAULT_KEY, MenuKeyConfig.load(file).key());
    }
}
