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
        switch (cape) {
            case NONE:
                return "";
            case CUSTOM:
                return customUrl == null || customUrl.trim().isEmpty() ? "" : customUrl;
            case MOJANG:
                return MOJANG_URL;
            case OPTIFINE:
                return OPTIFINE_URL;
            default:
                return "";
        }
    }

    /** Returns whether the selected cape should be rendered. */
    public static boolean isEnabled(Cape cape, boolean elytra) {
        if (cape == Cape.NONE || elytra) {
            return false;
        }
        return true;
    }
}
