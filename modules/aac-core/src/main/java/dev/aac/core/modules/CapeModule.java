package dev.aac.core.modules;

import dev.aac.core.modules.hud.CapeModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures the cape texture source and elytra visibility. */
public final class CapeModule extends AacModule {
    private static final int MODE_NONE = 0;
    private static final int MODE_CUSTOM = 1;
    private static final int MODE_MOJANG = 2;
    private static final int MODE_OPTIFINE = 3;

    private final Setting mode = add(Setting.mode("mode", MODE_NONE,
            "NONE", "CUSTOM", "MOJANG", "OPTIFINE"));
    private final Setting url = add(Setting.text("url", ""));
    private final Setting showElytra = add(Setting.bool("show_elytra", false));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "cape";
    }

    /** Returns the selected cape texture URL, or an empty string when hidden. */
    public String textureUrl(boolean elytra) {
        if (!isEnabled() || (elytra && !showElytra.asBool())) {
            return "";
        }
        return CapeModel.textureUrl(selectedCape(), url.asText());
    }

    /** Returns whether the selected cape should be rendered. */
    public boolean isEnabled(boolean elytra) {
        if (!isEnabled() || (elytra && !showElytra.asBool())) {
            return false;
        }
        return CapeModel.isEnabled(selectedCape(), elytra);
    }

    /** Returns the texture URL for the current player name (used by OPTIFINE/player info). */
    public String textureUrlForPlayer(String playerName) {
        if (!isEnabled()) {
            return "";
        }
        return CapeModel.textureUrl(selectedCape(), url.asText(), playerName);
    }

    /** Returns the selected cape source. */
    public CapeModel.Cape capeType() {
        return selectedCape();
    }

    private CapeModel.Cape selectedCape() {
        switch (mode.asMode()) {
            case MODE_CUSTOM:
                return CapeModel.Cape.CUSTOM;
            case MODE_MOJANG:
                return CapeModel.Cape.MOJANG;
            case MODE_OPTIFINE:
                return CapeModel.Cape.OPTIFINE;
            default:
                return CapeModel.Cape.NONE;
        }
    }
}
