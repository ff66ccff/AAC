package dev.aac.core.modules;

import dev.aac.core.modules.hud.NameProtectModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures name replacement for chat and tab text. */
public final class NameProtectModule extends AacModule {
    private final Setting alias = add(Setting.text("alias", "You"));
    private final Setting prefix = add(Setting.text("prefix", ""));
    private final Setting suffix = add(Setting.text("suffix", ""));
    private final Setting color = add(Setting.color("color", 0xFFFFFFFF));
    private final Setting caseSensitive = add(Setting.bool("case_sensitive", false));
    private final Setting protectChat = add(Setting.bool("protect_chat", true));
    private final Setting protectTab = add(Setting.bool("protect_tab", true));
    private final Setting protectScoreboard = add(Setting.bool("protect_scoreboard", true));
    private final Setting protectSigns = add(Setting.bool("protect_signs", true));
    private final Setting protectNametags = add(Setting.bool("protect_nametags", true));
    private final Setting revealKey = add(Setting.key("reveal_key", -1));
    private final Setting onlyOthers = add(Setting.bool("only_others", false));
    private final Setting replaceSelf = add(Setting.bool("replace_self", true));
    private final NameProtectModel model = new NameProtectModel();

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "name_protect";
    }

    /** Sets the real name that should be replaced. */
    public void setRealName(String name) {
        model.setRealName(name);
    }

    /** Replaces the configured real name with the current alias. */
    public String protect(String text) {
        model.setAlias(alias.asText());
        model.setPrefix(prefix.asText());
        model.setSuffix(suffix.asText());
        model.setCaseSensitive(caseSensitive.asBool());
        model.setReplaceSelf(replaceSelf.asBool() && !onlyOthers.asBool());
        return model.protect(text);
    }

    /** Returns whether chat text protection is enabled. */
    public boolean protectChat() {
        return protectChat.asBool();
    }

    /** Returns whether tab text protection is enabled. */
    public boolean protectTab() {
        return protectTab.asBool();
    }

    public boolean protectScoreboard() {
        return protectScoreboard.asBool();
    }

    public boolean protectSigns() {
        return protectSigns.asBool();
    }

    public boolean protectNametags() {
        return protectNametags.asBool();
    }

    /** Returns whether another target name should be protected. */
    public boolean protectsTarget(boolean self) {
        return !(onlyOthers.asBool() && self);
    }

    public int color() {
        return color.asColor();
    }

    public String prefix() {
        return prefix.asText();
    }

    public String suffix() {
        return suffix.asText();
    }

    public boolean caseSensitive() {
        return caseSensitive.asBool();
    }

    public int revealKey() {
        return revealKey.asKey();
    }

    /** Returns whether protection should be temporarily revealed for the given key state. */
    public boolean isRevealed(boolean keyDown) {
        return keyDown && revealKey.asKey() != -1;
    }

    public boolean onlyOthers() {
        return onlyOthers.asBool();
    }

    public boolean replaceSelf() {
        return replaceSelf.asBool();
    }
}
