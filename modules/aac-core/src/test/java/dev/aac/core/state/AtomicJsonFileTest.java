package dev.aac.core.state;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class AtomicJsonFileTest {
    @TempDir Path home;

    @Test
    void concurrentPanelAndKeyWritersMergeWithoutLosingOtherFields() throws Exception {
        Path file = home.resolve("config.json");
        Files.write(file, "{\"future\":{\"list\":[1,2]}}".getBytes(StandardCharsets.UTF_8));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<?> keys = pool.submit(() -> {
                start.await();
                for (int i = 2; i <= 32; i++) assertTrue(MenuKeyConfig.write(file, i));
                return null;
            });
            Future<?> panels = pool.submit(() -> {
                start.await();
                for (int i = 0; i <= 30; i++) {
                    new LayoutStore(home).writePanels(Collections.singletonMap("hud", Arrays.asList(i, i)));
                }
                return null;
            });
            start.countDown();
            keys.get();
            panels.get();
        } finally {
            pool.shutdownNow();
        }
        Map<String, Object> root = AtomicJsonFile.decode(Files.readAllBytes(file));
        assertEquals(32L, root.get("menuKey"));
        assertEquals(Arrays.asList(30L, 30L), new LayoutStore(home).readPanels().get("hud"));
        assertEquals(Arrays.asList(1L, 2L), Json.asObject(root.get("future")).get("list"));
        assertNoTemps();
    }

    @Test
    void invalidPrimaryIsRepairedBeforeMergeAndUnchangedSavesDoNotRotate() throws Exception {
        Path file = home.resolve("config.json");
        LayoutStore layouts = new LayoutStore(home);
        layouts.writePanels(Collections.singletonMap("hud", Arrays.asList(7, 9)));
        assertTrue(MenuKeyConfig.write(file, 50));
        assertTrue(MenuKeyConfig.write(file, 60));
        assertTrue(MenuKeyConfig.write(file, 60));
        byte[] good = Files.readAllBytes(home.resolve("config.json.bak"));
        Files.write(file, new byte[] {(byte) 0xff});
        assertEquals(50, MenuKeyConfig.load(file).key());
        assertArrayEquals(good, Files.readAllBytes(file));
        Files.write(file, "{\"clickGuiLayout\":false}".getBytes(StandardCharsets.UTF_8));
        assertTrue(MenuKeyConfig.write(file, 70));
        assertEquals(Arrays.asList(7L, 9L), layouts.readPanels().get("hud"));
        assertArrayEquals(good, Files.readAllBytes(home.resolve("config.json.bak")));
    }

    @Test
    void hudRollbackValidatesShapeAndDoesNotPublishInvalidEdits() throws Exception {
        LayoutStore layouts = new LayoutStore(home);
        assertNull(layouts.readHud());
        Map<String, Object> saved = Json.asObject(Json.parse("{\"clock\":{\"x\":2,\"y\":3}}"));
        layouts.writeHud(saved);
        layouts.writeHud(Collections.emptyMap());
        assertTrue(layouts.readHud().isEmpty());
        Path file = home.resolve("hud.json");
        Files.write(file, "{\"clock\":{\"y\":1}}".getBytes(StandardCharsets.UTF_8));
        assertEquals(saved, layouts.readHud());
        Files.delete(file);
        assertEquals(saved, layouts.readHud());
        assertThrows(IllegalArgumentException.class, () -> layouts.writeHud(Collections.singletonMap("clock", 42)));
        assertEquals(saved, layouts.readHud());
        assertNoTemps();
    }

    @Test
    void neitherCorruptGenerationCanOverwriteTheOther() throws Exception {
        Path file = home.resolve("config.json");
        Path backup = home.resolve("config.json.bak");
        byte[] invalid = new byte[] {'{'};
        byte[] invalidBackup = new byte[] {'[', ']'};
        Files.write(file, invalid);
        Files.write(backup, invalidBackup);
        assertFalse(MenuKeyConfig.write(file, 73));
        assertEquals(MenuKeyConfig.DEFAULT_KEY, MenuKeyConfig.load(file).key());
        assertArrayEquals(invalid, Files.readAllBytes(file));
        assertArrayEquals(invalidBackup, Files.readAllBytes(backup));
        assertNoTemps();
    }

    @Test
    void failureToPublishBackupLeavesOriginalAndRuntimeKeyUntouched() throws Exception {
        Path file = home.resolve("config.json");
        MenuKeyConfig config = MenuKeyConfig.load(file);
        assertTrue(config.setKey(51));
        Files.createDirectory(home.resolve("config.json.bak"));
        assertFalse(config.setKey(52));
        assertEquals(51, config.key());
        assertEquals(51, MenuKeyConfig.load(file).key());
        assertNoTemps();
    }

    private void assertNoTemps() throws IOException {
        try (Stream<Path> entries = Files.list(home)) {
            assertFalse(entries.anyMatch(p -> p.toString().endsWith(".tmp")));
        }
    }
}
