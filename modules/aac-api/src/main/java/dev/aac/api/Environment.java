package dev.aac.api;

/**
 * The client host AAC has been injected into.
 *
 * <p>Vanilla and OptiFine share the obfuscated 1.8.9 jar, Forge runs with SRG names and
 * LaunchWrapper, CheatBreaker ships a fully obfuscated fork and Lunar Client runs a patched
 * jar under its own {@code Genesis} class loader.</p>
 */
public enum Environment {
    VANILLA("vanilla", "Vanilla"),
    OPTIFINE("optifine", "OptiFine"),
    FORGE("forge", "Forge"),
    LUNAR("lunar", "Lunar Client"),
    CHEATBREAKER("cheatbreaker", "CheatBreaker"),
    BADLION("badlion", "Badlion Client"),
    FEATHER("feather", "Feather Client"),
    FABRIC("fabric", "Fabric"),
    UNKNOWN("unknown", "Unknown client");

    private final String id;
    private final String displayName;

    Environment(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String id() { return id; }
    public String displayName() { return displayName; }

    public static Environment byId(String id) {
        if (id == null) return UNKNOWN;
        for (Environment e : values()) if (e.id.equalsIgnoreCase(id)) return e;
        return UNKNOWN;
    }
}
