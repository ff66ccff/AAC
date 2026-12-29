package dev.aac.launcher;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Locates the agent jar without depending on the layout of the other modules. */
public final class AgentLocator {
    private AgentLocator() {
    }

    /**
     * Resolves an agent jar from the explicit path, configuration values, or the release layout.
     * A supplied explicit path is authoritative: an invalid explicit path does not fall back to
     * another location.
     */
    public static Path resolveAgentJar(Path launcherJar, String sysProp, String envVar, Path explicit) {
        if (explicit != null) {
            return existingJar(explicit);
        }

        Path configured = existingJar(valuePath(sysProp));
        if (configured != null) {
            return configured;
        }

        configured = existingJar(valuePath(envVar));
        if (configured != null) {
            return configured;
        }

        if (launcherJar == null) {
            return null;
        }

        Path launcherDirectory = launcherJar.toAbsolutePath().normalize().getParent();
        if (launcherDirectory == null) {
            return null;
        }

        Path releaseAgentDirectory = launcherDirectory.resolve(".." + java.io.File.separator + "agent").normalize();
        Path adjacentAgentDirectory = launcherDirectory.resolve("agent");

        Path result = firstMatching(releaseAgentDirectory, "aac-agent-*.jar");
        if (result != null) {
            return result;
        }
        return firstMatching(adjacentAgentDirectory, "*.jar");
    }

    private static Path valuePath(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return Paths.get(value.trim());
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static Path existingJar(Path path) {
        if (path == null || !Files.isRegularFile(path) || !isUsableAgentJar(path)) {
            return null;
        }
        return path.toAbsolutePath().normalize();
    }

    private static Path firstMatching(Path directory, String glob) {
        if (!Files.isDirectory(directory)) {
            return null;
        }

        List<Path> matches = new ArrayList<Path>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, glob)) {
            for (Path path : stream) {
                if (Files.isRegularFile(path) && isUsableAgentJar(path)) {
                    matches.add(path.toAbsolutePath().normalize());
                }
            }
        } catch (IOException ignored) {
            return null;
        }

        Collections.sort(matches, new Comparator<Path>() {
            @Override
            public int compare(Path left, Path right) {
                return left.toString().compareTo(right.toString());
            }
        });
        return matches.isEmpty() ? null : matches.get(0);
    }

    private static boolean isUsableAgentJar(Path path) {
        String name = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        return name.endsWith(".jar")
                && !name.endsWith("-sources.jar")
                && !name.endsWith("-javadoc.jar");
    }
}
