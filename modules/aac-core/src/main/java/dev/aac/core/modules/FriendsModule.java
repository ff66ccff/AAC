package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.FriendsModel;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Manages the friend list and its HUD display settings. */
public final class FriendsModule extends AacModule {
    private final FriendsModel model = new FriendsModel();
    private final Setting mode = add(Setting.mode("mode", 2, "ALERT", "COLOR", "BOTH"));
    private final Setting color = add(Setting.color("color", 0xFF55FF55));
    private final Setting alert = add(Setting.bool("alert", true));
    private final Setting highlight = add(Setting.bool("highlight", true));

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "friends";
    }

    /** Returns true only when a new friend was added. */
    public boolean addFriend(String name) {
        int before = model.size();
        model.add(name);
        return model.size() > before;
    }

    /** Returns true only when an existing friend was removed. */
    public boolean removeFriend(String name) {
        int before = model.size();
        model.remove(name);
        return model.size() < before;
    }

    /** Checks membership ignoring case and surrounding whitespace. */
    public boolean isFriend(String name) {
        return model.isFriend(name);
    }

    /** Returns an immutable snapshot of friend names in insertion order. */
    public List<String> friends() {
        return Collections.unmodifiableList(new ArrayList<String>(model.all()));
    }

    /** Returns the configured ARGB friend color. */
    public int color() {
        return color.asColor();
    }

    /** Returns the current alert setting. */
    public boolean alert() {
        return alert.asBool();
    }

    /** Returns the current highlight setting. */
    public boolean highlight() {
        return highlight.asBool();
    }
}
