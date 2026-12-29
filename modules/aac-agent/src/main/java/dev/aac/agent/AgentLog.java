package dev.aac.agent;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The agent logs before the runtime (and its logging setup) exists, so it keeps its own
 * tiny log in {@code ~/.aac/logs/agent.log}.
 */
final class AgentLog {
    private static final Object LOCK = new Object();
    private static final String PROP_NO_LOG = "aac.nolog";
    private static File file;

    private AgentLog() {}

    static void note(String msg) {
        info(msg);
    }

    static void start(String mode) {
        String home = System.getProperty("aac.home");
        File dir = home != null && !home.trim().isEmpty()
                ? new File(home.trim(), "logs")
                : new File(System.getProperty("user.home", "."), ".aac/logs");
        file = new File(dir, "agent.log");
        info("---- agent start (" + mode + ") on Java " + System.getProperty("java.version") + " ----");
    }

    static void info(String msg) {
        write("INFO", msg);
    }

    static void warn(String msg) {
        write("WARN", msg);
    }

    static void error(String msg, Throwable t) {
        StringBuilder sb = new StringBuilder(String.valueOf(msg));
        if (t != null) {
            sb.append(" | ").append(t);
            StackTraceElement[] st = t.getStackTrace();
            for (int i = 0; i < Math.min(5, st.length); i++) sb.append(" @ ").append(st[i]);
        }
        write("ERROR", sb.toString());
    }

    private static void write(String tag, String msg) {
        if (isDisabled()) return;
        String line = "[" + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT).format(new Date()) + "] [" + tag + "] " + msg + "\n";
        synchronized (LOCK) {
            if (isDisabled()) return;
            if (file == null) return;
            try {
                File parent = file.getParentFile();
                if (parent != null) parent.mkdirs();
                try (Writer w = new OutputStreamWriter(new FileOutputStream(file, true), StandardCharsets.UTF_8)) {
                    w.write(line);
                }
            } catch (IOException ignored) {
            }
        }
    }

    private static boolean isDisabled() {
        return "true".equalsIgnoreCase(System.getProperty(PROP_NO_LOG));
    }
}
