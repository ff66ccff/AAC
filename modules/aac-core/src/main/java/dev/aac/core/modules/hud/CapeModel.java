package dev.aac.core.modules.hud;

/** Provides cape texture URLs and visibility rules. */
public final class CapeModel {
    private static final String MOJANG_URL =
            "https://textures.minecraft.net/texture/2340c0e03dd24a11b15a8b33c2a7e9e32abb2051b2481d0ba7defd635ca7a933";
    private static final String OPTIFINE_URL = "http://s.optifine.net/capes/player.png";

    private CapeModel() {
    }

    /** Available cape texture sources. */
    public enum Cape {
        NONE,
        CUSTOM,
        MOJANG,
        OPTIFINE
    }

    /** Returns the texture URL for the selected cape source. */
    public static String textureUrl(Cape cape, String customUrl) {
        return textureUrl(cape, customUrl, null);
    }

    /** Returns the texture URL for the selected cape source using a player name when needed. */
    public static String textureUrl(Cape cape, String customUrl, String playerName) {
        switch (cape) {
            case NONE:
                return "";
            case CUSTOM:
                if (customUrl == null) return "";
                try {
                    java.net.URI uri = java.net.URI.create(customUrl.trim());
                    if (uri.getHost() == null || uri.getUserInfo() != null) return "";
                    String scheme = uri.getScheme();
                    return "https".equals(scheme) || "http".equals(scheme) ? uri.toString() : "";
                } catch (IllegalArgumentException invalid) {
                    return "";
                }
            case MOJANG:
                return MOJANG_URL;
            case OPTIFINE:
                String name = sanitizePlayerName(playerName);
                return name.isEmpty() ? OPTIFINE_URL
                        : "http://s.optifine.net/capes/" + name + ".png";
            default:
                return "";
        }
    }

    /** Returns a safe 16-character player name for URL construction, or an empty string. */
    public static String sanitizePlayerName(String playerName) {
        if (playerName == null) return "";
        String trimmed = playerName.trim();
        if (trimmed.length() == 0 || trimmed.length() > 16) return "";
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            boolean valid = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9') || c == '_';
            if (!valid) return "";
        }
        return trimmed;
    }

    /** True when vanilla/OptiFine player info already supplies a cape and should be kept. */
    public static boolean keepExistingCape(Cape cape, boolean hasExisting) {
        return hasExisting && (cape == Cape.MOJANG || cape == Cape.OPTIFINE);
    }

    /** Returns whether the selected cape should be rendered. */
    public static boolean isEnabled(Cape cape, boolean elytra) {
        if (cape == Cape.NONE || elytra) {
            return false;
        }
        return true;
    }
}
