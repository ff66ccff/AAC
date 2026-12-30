package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Controls how negative status effects are presented. */
public final class AntiDebuffModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "HIDE", "TINT"));
    private final Setting color = add(Setting.color("color", 0xFFAA00AA));
    private final Setting keepStrength = add(Setting.bool("keep_strength", true));
    private final Setting hideBlindness = add(Setting.bool("hide_blindness", true));
    private final Setting hideNausea = add(Setting.bool("hide_nausea", true));
    private final Setting hidePoison = add(Setting.bool("hide_poison", true));
    private final Setting hideSlowness = add(Setting.bool("hide_slowness", true));
    private final Setting alertInChat = add(Setting.bool("alert_in_chat", false));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "anti_debuff";
    }

    /** Returns whether the named effect should be hidden. */
    public boolean shouldHide(String effectName, boolean isPositive) {
        if (!isEnabled() || isPositive || effectName == null) {
            return false;
        }
        if (keepStrength.asBool() && "strength".equalsIgnoreCase(effectName)) {
            return false;
        }
        if ("blindness".equalsIgnoreCase(effectName)) {
            return hideBlindness.asBool();
        }
        if ("nausea".equalsIgnoreCase(effectName) || "confusion".equalsIgnoreCase(effectName)) {
            return hideNausea.asBool();
        }
        if ("poison".equalsIgnoreCase(effectName)) {
            return hidePoison.asBool();
        }
        if ("slowness".equalsIgnoreCase(effectName)) {
            return hideSlowness.asBool();
        }
        return true;
    }

    /** Returns the configured tint color. */
    public int tint() {
        return color.asColor();
    }

    /** Returns whether blindness removal is requested. */
    public boolean hideBlindness() {
        return hideBlindness.asBool();
    }

    /** Returns whether nausea removal is requested. */
    public boolean hideNausea() {
        return hideNausea.asBool();
    }

    /** Returns whether poison removal is requested. */
    public boolean hidePoison() {
        return hidePoison.asBool();
    }

    /** Returns whether slowness removal is requested. */
    public boolean hideSlowness() {
        return hideSlowness.asBool();
    }

    /** Returns whether debuff removal should be reported in chat. */
    public boolean alertInChat() {
        return alertInChat.asBool();
    }

    /** Returns the selected presentation mode name. */
    public String modeName() {
        return mode.asModeName();
    }
}
