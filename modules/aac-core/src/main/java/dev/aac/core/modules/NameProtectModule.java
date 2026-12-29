package dev.aac.core.modules;

import dev.aac.core.modules.hud.NameProtectModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures name replacement for chat and tab text. */
public final class NameProtectModule extends AacModule {
    private final Setting alias = add(Setting.text("alias", "You"));
    private final Setting protectChat = add(Setting.bool("protect_chat", true));
    private final Setting protectTab = add(Setting.bool("protect_tab", true));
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
}
