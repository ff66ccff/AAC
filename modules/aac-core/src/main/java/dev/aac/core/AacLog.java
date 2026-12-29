package dev.aac.core;

import dev.aac.core.state.Json;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;

/**
 * Append-only-ish text log for the runtime. Minecraft clients often hide stdout, so AAC
 * keeps its own small log file. Messages never include stack traces by default.
 */
public final class AacLog {
    private static final long MAX_BYTES = 1L << 20;
    private static final Object LOCK = new Object();
    private static File file;
    private static int level = 1;
    private static final String PROP_NO_LOG = "aac.nolog";

    private AacLog() {}

    public static void setFile(File f) {
        synchronized (LOCK) {
            file = f;
            if (f != null && !isDisabled()) {
                File parent = f.getParentFile();
                if (parent != null) parent.mkdirs();
            }
        }
    }

    public static File file() { return file; }

    public static void info(String message) { write("INFO", message); }
    public static void warn(String message) { write("WARN", message); }

    public static void error(String message, Throwable t) {
        StringBuilder sb = new StringBuilder(message == null ? "" : message);
        if (t != null) {
            sb.append(" | ").append(t.getClass().getName());
            if (t.getMessage() != null) sb.append(": ").append(t.getMessage());
            StackTraceElement[] st = t.getStackTrace();
            for (int i = 0; i < Math.min(6, st.length); i++) sb.append(" @ ").append(st[i]);
        }
        write("ERROR", sb.toString());
    }

    private static void write(String tag, String message) {
        if (isDisabled()) return;
        String line = "[" + new java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.ROOT).format(new java.util.Date())
                + "] [" + Thread.currentThread().getName() + "] [" + tag + "] " + message + "\n";
        synchronized (LOCK) {
            if (isDisabled()) return;
            if (file == null) return;
            try {
                File parent = file.getParentFile();
                if (parent != null) parent.mkdirs();
                if (file.length() > MAX_BYTES) rotate();
                try (Writer w = new OutputStreamWriter(new FileOutputStream(file, true), StandardCharsets.UTF_8)) {
                    w.write(line);
                }
            } catch (IOException ignored) {
                // Logging must never break the game.
            }
        }
    }

    private static boolean isDisabled() {
        return "true".equalsIgnoreCase(System.getProperty(PROP_NO_LOG));
    }

    private static void rotate() {
        try {
            File old = new File(file.getParentFile(), file.getName() + ".1");
            Files.move(file.toPath(), old.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
        }
    }

    /** Last {@code maxLines} lines of the current log (used by the GUI diagnostics tab). */
    public static java.util.List<String> tail(int maxLines) {
        synchronized (LOCK) {
            if (file == null || !file.isFile()) return Collections.emptyList();
            try {
                java.util.List<String> lines = new ArrayList<>(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8));
                int from = Math.max(0, lines.size() - maxLines);
                return new ArrayList<>(lines.subList(from, lines.size()));
            } catch (IOException e) {
                return Collections.emptyList();
            }
        }
    }
}
