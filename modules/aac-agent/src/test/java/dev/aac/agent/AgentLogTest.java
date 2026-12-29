package dev.aac.agent;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;

class AgentLogTest {
    @Test
    void nologSuppressesAgentFileAndDirectoryCreation() throws Exception {
        String oldNoLog = System.getProperty("aac.nolog");
        String oldHome = System.getProperty("aac.home");
        Path home = Files.createTempDirectory("aac-agent-log-disabled-test");

        try {
            System.setProperty("aac.nolog", "TRUE");
            System.setProperty("aac.home", home.toString());
            AgentLog.start("test");
            AgentLog.info("hidden info");
            AgentLog.warn("hidden warning");
            AgentLog.error("hidden error", new IllegalStateException("hidden"));

            assertFalse(Files.exists(home.resolve("logs")));
        } finally {
            if (oldNoLog == null) System.clearProperty("aac.nolog");
            else System.setProperty("aac.nolog", oldNoLog);
            if (oldHome == null) System.clearProperty("aac.home");
            else System.setProperty("aac.home", oldHome);
            try (java.util.stream.Stream<Path> paths = Files.walk(home)) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (java.io.IOException ignored) {
                    }
                });
            }
        }
    }
}
