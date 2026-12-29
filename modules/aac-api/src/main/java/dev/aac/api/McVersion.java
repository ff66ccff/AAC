package dev.aac.api;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A semantic Minecraft version, e.g. {@code 1.8.9} or {@code 26.2}. */
public final class McVersion implements Comparable<McVersion> {
    private static final Pattern PATTERN = Pattern.compile("(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?");

    private final int major;
    private final int minor;
    private final int patch;

    public McVersion(int major, int minor, int patch) {
        this.major = major;
        this.minor = minor;
        this.patch = patch;
    }

    public static McVersion parse(String text) {
        if (text == null) throw new IllegalArgumentException("version is null");
        Matcher m = PATTERN.matcher(text.trim());
        if (!m.find()) throw new IllegalArgumentException("Not a Minecraft version: " + text);
        return new McVersion(
                Integer.parseInt(m.group(1)),
                m.group(2) == null ? 0 : Integer.parseInt(m.group(2)),
                m.group(3) == null ? 0 : Integer.parseInt(m.group(3)));
    }

    public int major() { return major; }
    public int minor() { return minor; }
    public int patch() { return patch; }

    public boolean isLegacy() { return major == 1 && minor <= 12; }
    public boolean isModern() { return !isLegacy(); }

    @Override
    public int compareTo(McVersion o) {
        int c = Integer.compare(major, o.major);
        if (c != 0) return c;
        c = Integer.compare(minor, o.minor);
        return c != 0 ? c : Integer.compare(patch, o.patch);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof McVersion)) return false;
        McVersion v = (McVersion) o;
        return major == v.major && minor == v.minor && patch == v.patch;
    }

    @Override
    public int hashCode() { return Objects.hash(major, minor, patch); }

    @Override
    public String toString() { return major + "." + minor + "." + patch; }

    /** Folder/table key, e.g. {@code 1.8.9}. */
    public String id() { return toString(); }
}
