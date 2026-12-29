package dev.aac.api;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Classpath resource opener with a code-source JAR fallback. The agent JAR is appended to the
 * bootstrap search path by the JVMTI native injector, where {@code Class.getResourceAsStream}
 * does not always see the JAR's resources through the bootstrap or context loader. Reading the
 * entry straight from the agent JAR keeps mapping tables and language files available in both
 * the premain and native-inject paths.
 */
public final class Resources {
    private static volatile String fallbackJar;
    private Resources() {}

    /** Native injector entry: records the agent JAR path for bootstrap-loaded resources. */
    public static void setFallbackJar(String path) {
        fallbackJar = path;
    }

    public static InputStream open(Class<?> anchor, String path) {
        if (anchor == null || path == null) return null;
        String normalized = path.startsWith("/") ? path : "/" + path;
        InputStream in = anchor.getResourceAsStream(normalized);
        if (in != null) return in;
        ClassLoader loader = anchor.getClassLoader();
        if (loader != null) {
            in = loader.getResourceAsStream(path.startsWith("/") ? path.substring(1) : path);
            if (in != null) return in;
        }
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        if (context != null) {
            in = context.getResourceAsStream(path.startsWith("/") ? path.substring(1) : path);
            if (in != null) return in;
        }
        return openFromCodeSource(anchor, path.startsWith("/") ? path.substring(1) : path);
    }

    private static InputStream openFromCodeSource(Class<?> anchor, String entryName) {
        java.util.ArrayList<File> candidates = new java.util.ArrayList<File>();
        try {
            URL url = anchor.getProtectionDomain() == null ? null
                    : anchor.getProtectionDomain().getCodeSource().getLocation();
            if (url != null) candidates.add(new File(url.toURI()));
        } catch (Throwable ignored) {
        }
        try {
            String fallback = fallbackJar;
            if (fallback != null && !fallback.isEmpty()) candidates.add(new File(fallback));
        } catch (Throwable ignored) {
        }
        for (File file : candidates) {
            try {
                if (file.isFile()) {
                    try (JarFile jar = new JarFile(file)) {
                        JarEntry entry = jar.getJarEntry(entryName);
                        if (entry == null) continue;
                        try (InputStream raw = jar.getInputStream(entry)) {
                            ByteArrayOutputStream out = new ByteArrayOutputStream();
                            byte[] buf = new byte[8192];
                            int n;
                            while ((n = raw.read(buf)) > 0) out.write(buf, 0, n);
                            return new ByteArrayInputStream(out.toByteArray());
                        }
                    }
                }
                File plain = new File(file, entryName);
                if (plain.isFile()) return new FileInputStream(plain);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }
}
