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
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFFFFFFFF));
    private final Setting showSelf = add(Setting.bool("show_self", true));
    private final Setting showOthers = add(Setting.bool("show_others", true));
    private final Setting keepExisting = add(Setting.bool("keep_existing", true));
    private final Setting sway = add(Setting.bool("sway", true));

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

    /** Returns whether the cape should be rendered for a self or other entity. */
    public boolean isVisibleFor(boolean elytra, boolean self) {
        if (!isEnabled(elytra)) {
            return false;
        }
        return self ? showSelf.asBool() : showOthers.asBool();
    }

    /** Returns the texture URL for the current player name (used by OPTIFINE/player info). */
    public String textureUrlForPlayer(String playerName) {
        if (!isEnabled()) {
            return "";
        }
        if (selectedCape() == CapeModel.Cape.OPTIFINE && CapeModel.sanitizePlayerName(playerName).isEmpty()) {
            return "";
        }
        return CapeModel.textureUrl(selectedCape(), url.asText(), playerName);
    }

    /** Returns whether an existing cape from player info should be preserved. */
    public boolean keepExistingCape(boolean hasExisting) {
        return keepExisting.asBool() && CapeModel.keepExistingCape(selectedCape(), hasExisting);
    }

    /** Returns the selected cape source. */
    public CapeModel.Cape capeType() {
        return selectedCape();
    }

    /** Returns the cape scale multiplier. */
    public float scale() {
        return (float) scale.asNumber();
    }

    /** Returns the cape ARGB tint color. */
    public int color() {
        return color.asColor();
    }

    /** Returns whether the cape renders in the local player's view. */
    public boolean showSelf() {
        return showSelf.asBool();
    }

    /** Returns whether the cape renders on other players. */
    public boolean showOthers() {
        return showOthers.asBool();
    }

    /** Returns whether cape sway physics is enabled. */
    public boolean sway() {
        return sway.asBool();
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
