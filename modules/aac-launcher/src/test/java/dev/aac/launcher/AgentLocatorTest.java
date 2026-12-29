package dev.aac.launcher;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AgentLocatorTest {
    @TempDir
    Path temp;

    @Test
    void explicitPathHasPriority() throws IOException {
        Path launcher = createLauncher();
        Path explicit = touch(temp.resolve("chosen.jar"));
        Path property = touch(temp.resolve("property.jar"));

        assertEquals(explicit.toAbsolutePath().normalize(),
                AgentLocator.resolveAgentJar(launcher, property.toString(), null, explicit));
    }

    @Test
    void systemPropertyWinsOverEnvironmentVariable() throws IOException {
        Path launcher = createLauncher();
        Path property = touch(temp.resolve("property.jar"));
        Path environment = touch(temp.resolve("environment.jar"));

        assertEquals(property.toAbsolutePath().normalize(),
                AgentLocator.resolveAgentJar(launcher, property.toString(), environment.toString(), null));
    }

    @Test
    void discoversReleaseAgentDirectoryBeforeAdjacentAgentDirectory() throws IOException {
        Path launcher = createLauncher();
        Path releaseAgent = touch(temp.resolve("agent/aac-agent-1.0.jar"));
        touch(temp.resolve("launcher/agent/adjacent.jar"));

        assertEquals(releaseAgent.toAbsolutePath().normalize(),
                AgentLocator.resolveAgentJar(launcher, null, null, null));
    }

    @Test
    void discoversAdjacentAgentDirectory() throws IOException {
        Path launcher = createLauncher();
        Path adjacent = touch(temp.resolve("launcher/agent/aac-agent-2.0.jar"));
        touch(temp.resolve("launcher/agent/aac-agent-2.0-sources.jar"));
        touch(temp.resolve("launcher/agent/aac-agent-2.0-javadoc.jar"));

        assertEquals(adjacent.toAbsolutePath().normalize(),
                AgentLocator.resolveAgentJar(launcher, null, null, null));
    }

    @Test
    void returnsNullWhenNoAgentJarExists() throws IOException {
        assertNull(AgentLocator.resolveAgentJar(temp.resolve("launcher/aac-launcher.jar"), null, null, null));
    }

    private Path createLauncher() throws IOException {
        return touch(temp.resolve("launcher/aac-launcher.jar"));
    }

    private Path touch(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        return Files.createFile(path);
    }
}
