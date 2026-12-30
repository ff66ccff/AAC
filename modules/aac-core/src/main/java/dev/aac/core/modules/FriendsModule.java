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
    private final Setting alertSound = add(Setting.bool("alert_sound", true));
    private final Setting alertChat = add(Setting.bool("alert_chat", true));
    private final Setting alertCooldown = add(Setting.number("alert_cooldown", 3, 0, 60, 1));
    private final Setting showTab = add(Setting.bool("show_tab", true));
    private final Setting showEsp = add(Setting.bool("show_esp", true));
    private final Setting showRadar = add(Setting.bool("show_radar", true));
    private final Setting onlyVisible = add(Setting.bool("only_visible", false));
    private final Setting list = add(Setting.text("list", ""));
    private final Setting priority = add(Setting.number("priority", 0, 0, 100, 1));
    private String syncedList = "";

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "friends";
    }

    @Override
    protected void onEnable() {
        syncList();
    }

    /** Returns true only when a new friend was added. */
    public boolean addFriend(String name) {
        syncList();
        int before = model.size();
        model.add(name);
        boolean added = model.size() > before;
        if (added) {
            saveList();
        }
        return added;
    }

    /** Returns true only when an existing friend was removed. */
    public boolean removeFriend(String name) {
        syncList();
        int before = model.size();
        model.remove(name);
        boolean removed = model.size() < before;
        if (removed) {
            saveList();
        }
        return removed;
    }

    /** Checks membership ignoring case and surrounding whitespace. */
    public boolean isFriend(String name) {
        syncList();
        return model.isFriend(name);
    }

    /** Returns an immutable snapshot of friend names in insertion order. */
    public List<String> friends() {
        syncList();
        return Collections.unmodifiableList(new ArrayList<String>(model.all()));
    }

    /** Reloads the friend list from the configured comma/newline separated text setting. */
    public void loadFriendsList() {
        syncedList = null;
        syncList();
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

    public boolean alertSound() {
        return alertSound.asBool();
    }

    public boolean alertChat() {
        return alertChat.asBool();
    }

    public double alertCooldown() {
        return alertCooldown.asNumber();
    }

    public boolean showTab() {
        return showTab.asBool();
    }

    public boolean showEsp() {
        return showEsp.asBool();
    }

    public boolean showRadar() {
        return showRadar.asBool();
    }

    public boolean onlyVisible() {
        return onlyVisible.asBool();
    }

    public String listText() {
        return list.asText();
    }

    public int priority() {
        return priority.asInt();
    }

    /** Returns whether an alert should fire for a newly seen friend. */
    public boolean shouldAlert(boolean visible) {
        String selected = mode.asModeName();
        if (!alert.asBool() || !("ALERT".equals(selected) || "BOTH".equals(selected))) {
            return false;
        }
        return !onlyVisible.asBool() || visible;
    }

    /** Returns whether friend coloring should be applied. */
    public boolean shouldHighlight() {
        String selected = mode.asModeName();
        return highlight.asBool() && ("COLOR".equals(selected) || "BOTH".equals(selected));
    }

    private void syncList() {
        String text = list.asText();
        if (text == null) {
            text = "";
        }
        if (text.equals(syncedList)) {
            return;
        }
        syncedList = text;
        model.clear();
        for (String part : text.split("[,\\r\\n]")) {
            model.add(part);
        }
    }

    private void saveList() {
        StringBuilder joined = new StringBuilder();
        for (String name : model.all()) {
            if (joined.length() > 0) {
                joined.append(',');
            }
            joined.append(name);
        }
        String text = joined.toString();
        syncedList = text;
        list.setText(text);
    }
}
