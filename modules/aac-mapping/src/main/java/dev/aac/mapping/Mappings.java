package dev.aac.mapping;

import dev.aac.api.McVersion;
import dev.aac.api.Namespace;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads bundled mapping tables ({@code aac/mapping/<version>/<file>.tsv}).
 */
public final class Mappings {
    private static final String ROOT = "aac/mapping/";
    private static final Map<String, MappingTable> CACHE = new ConcurrentHashMap<>();

    private Mappings() {}

    public static MappingTable forSrg(String version) {
        return load(version, "mcp_to_srg.tsv", false);
    }

    public static MappingTable forObf(String version) {
        return load(version, "mcp_to_obf.tsv", false);
    }

    public static MappingTable forCheatBreaker(String version) {
        return load(version, "cb_names.tsv", true);
    }

    /** Picks the table that matches {@code env} and {@code ns}. */
    public static MappingTable forEnvironment(McVersion version, Namespace ns) {
        switch (ns) {
            case SRG:
            case NAMED:
                return forSrg(version.id());
            case OBF:
            case CB:
            default:
                return forObf(version.id());
        }
    }

    private static MappingTable load(String version, String file, boolean classOnly) {
        String key = version + "/" + file;
        MappingTable cached = CACHE.get(key);
        if (cached != null) return cached;

        String path = ROOT + version + "/" + file;
        try (InputStream in = open(path)) {
            if (in == null) throw new IllegalStateException("Bundled mapping not found: " + path);
            MappingTable table = parse(in, classOnly);
            CACHE.put(key, table);
            return table;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read mapping " + path, e);
        }
    }

    /**
     * Opens a bundled resource independently of the class loader that defined this class:
     * the agent jar is appended to the bootstrap loader, where {@code getClassLoader()} is null.
     */
    private static InputStream open(String path) {
        InputStream in = Mappings.class.getResourceAsStream("/" + path);
        if (in != null) return in;
        ClassLoader cl = Mappings.class.getClassLoader();
        if (cl != null) {
            in = cl.getResourceAsStream(path);
            if (in != null) return in;
        }
        cl = Thread.currentThread().getContextClassLoader();
        if (cl != null) return cl.getResourceAsStream(path);
        return null;
    }

    static MappingTable parse(InputStream in, boolean classOnly) throws IOException {
        MappingTable table = new MappingTable();
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isEmpty() || line.charAt(0) == '#') continue;
            String[] p = line.split("\t", -1);
            if (p.length < 2) continue;
            switch (p[0]) {
                case "C":
                    if (p.length >= 3) table.addClass(p[1], p[2]);
                    break;
                case "T":
                    if (p.length >= 4) table.addHierarchy(p[1], p[2].isEmpty() ? null : p[2], p[3].isEmpty() ? new String[0] : p[3].split(","));
                    break;
                case "M":
                    if (!classOnly && p.length >= 5) table.addMethod(p[1], p[2], p[3], p[4]);
                    break;
                case "F":
                    if (!classOnly && p.length >= 5) table.addField(p[1], p[2], p[4]);
                    break;
                default:
                    break;
            }
        }
        return table;
    }

    /** Names of the versions that ship with at least one mapping table. */
    public static List<String> bundledVersions() {
        // Kept explicit so it is testable without scanning the classpath.
        List<String> versions = new ArrayList<>();
        versions.add("1.8.9");
        return versions;
    }
}
