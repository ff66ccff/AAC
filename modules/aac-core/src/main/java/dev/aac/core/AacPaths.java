package dev.aac.core;

import dev.aac.api.Aac;

/**
 * Static configuration of the runtime: install locations and system properties.
 * All paths are derived lazily so that unit tests do not touch the file system.
 */
public final class AacPaths {
    /** System property that overrides the AAC home directory. */
    public static final String PROP_HOME = "aac.home";

    private AacPaths() {}

    /** Directory that holds profiles/, config and logs. Default: {@code <user.home>/.aac}. */
    public static java.io.File home() {
        String override = System.getProperty(PROP_HOME);
        if (override != null && !override.trim().isEmpty()) {
            return new java.io.File(override.trim());
        }
        return new java.io.File(System.getProperty("user.home", "."), "." + Aac.NAME.toLowerCase(java.util.Locale.ROOT));
    }

    public static java.io.File profilesDir() {
        return new java.io.File(home(), "profiles");
    }

    public static java.io.File logsDir() {
        return new java.io.File(home(), "logs");
    }
}
