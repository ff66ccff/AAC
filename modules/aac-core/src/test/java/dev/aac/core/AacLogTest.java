package dev.aac.core;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AacLogTest {
    private Path directory;

    @AfterEach
    void clearLogFile() throws Exception {
        AacLog.setFile(null);
        if (directory != null) {
            Files.walk(directory)
                    .sorted(java.util.Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (java.io.IOException ignored) {
                            // Best-effort cleanup for the temporary test directory.
                        }
                    });
        }
    }

    @Test
    void missingFileIsSafeAndTailHandlesEmptyBounds() throws Exception {
        AacLog.setFile(null);
        AacLog.info(null);
        assertTrue(AacLog.tail(10).isEmpty());

        directory = Files.createTempDirectory("aac-log-test");
        File file = directory.resolve("aac.log").toFile();
        AacLog.setFile(file);
        assertEquals(file, AacLog.file());
        assertTrue(AacLog.tail(0).isEmpty());
    }

    @Test
    void writesTaggedMessagesAndReturnsRequestedTail() throws Exception {
        directory = Files.createTempDirectory("aac-log-test");
        File file = directory.resolve("nested").resolve("aac.log").toFile();
        AacLog.setFile(file);

        AacLog.info("hello");
        AacLog.warn("careful");
        AacLog.error("failed", new IllegalStateException("broken"));

        assertEquals(3, Files.readAllLines(file.toPath(), StandardCharsets.UTF_8).size());
        assertEquals(2, AacLog.tail(2).size());
        assertTrue(AacLog.tail(2).get(0).contains("[WARN] careful"));
        assertTrue(AacLog.tail(2).get(1).contains("[ERROR] failed | java.lang.IllegalStateException: broken"));
        assertEquals(3, AacLog.tail(20).size());
    }

    @Test
    void nologSuppressesWritesAndDoesNotCreateDirectories() throws Exception {
        String oldNoLog = System.getProperty("aac.nolog");
        PrintStream oldOut = System.out;
        PrintStream oldErr = System.err;
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        directory = Files.createTempDirectory("aac-log-disabled-test");
        File file = directory.resolve("not-created").resolve("aac.log").toFile();

        try {
            System.setProperty("aac.nolog", "TrUe");
            System.setOut(new PrintStream(stdout));
            System.setErr(new PrintStream(stderr));
            AacLog.setFile(file);
            AacLog.info("hidden info");
            AacLog.warn("hidden warning");
            AacLog.error("hidden error", new IllegalStateException("hidden"));

            assertTrue(!file.exists());
            assertTrue(!file.getParentFile().exists());
            assertTrue(AacLog.tail(10).isEmpty());
        } finally {
            System.setOut(oldOut);
            System.setErr(oldErr);
            if (oldNoLog == null) System.clearProperty("aac.nolog");
            else System.setProperty("aac.nolog", oldNoLog);
        }

        assertEquals("", stdout.toString("UTF-8"));
        assertEquals("", stderr.toString("UTF-8"));
    }
}
