package dev.aac.core.state;

import dev.aac.core.game.GameApi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Base class of every assist module: identity, settings, enable state and game hooks. */
public abstract class AacModule {
    private final List<Setting> settings = new ArrayList<Setting>();
    final ModuleHealth health = new ModuleHealth();
    private boolean enabled;
    private int keybind = -1;
    private boolean showInHud = true;

    /** Returns the category this module belongs to. */
    public abstract Category category();

    /** Returns the unique identifier of this module. */
    public abstract String id();

    /** Returns the translation key for the module name. */
    public final String nameKey() {
        return "module." + id() + ".name";
    }

    /** Returns the translation key for the module description. */
    public final String descKey() {
        return "module." + id() + ".desc";
    }

    /** Registers a setting and returns it for fluent wiring. */
    protected final <T extends Setting> T add(T s) {
        if (s == null) {
            throw new IllegalArgumentException("Setting must not be null");
        }
        if (setting(s.id()) != null) {
            throw new IllegalArgumentException("Duplicate setting id '" + s.id() + "' in module " + id());
        }
        settings.add(s);
        return s;
    }

    /** Returns the setting with the given id, or null if absent. */
    public final Setting setting(String settingId) {
        if (settingId == null) {
            return null;
        }
        for (Setting s : settings) {
            if (s.id().equals(settingId)) {
                return s;
            }
        }
        return null;
    }

    /** Returns an unmodifiable view of the settings in registration order. */
    public final List<Setting> settings() {
        return Collections.unmodifiableList(settings);
    }

    /** Returns a map from setting id to setting in registration order. */
    public final Map<String, Setting> settingsById() {
        Map<String, Setting> map = new LinkedHashMap<String, Setting>();
        for (Setting s : settings) {
            map.put(s.id(), s);
        }
        return Collections.unmodifiableMap(map);
    }

    public final boolean isEnabled() {
        return enabled;
    }

    /** Enables or disables the module, firing the matching hook when the state changes. */
    public final void setEnabled(boolean value) {
        if (this.enabled == value) {
            return;
        }
        this.enabled = value;
        if (value) {
            health.reset();
            try {
                onEnable();
                return;
            } catch (RuntimeException | LinkageError | AssertionError failure) {
                health.lifecycleFailure(this, "enable");
                enabled = false;
                // Give a partially initialized module the same cleanup as an ordinary disable.
            }
        }
        try {
            onDisable();
        } catch (RuntimeException | LinkageError | AssertionError failure) {
            health.lifecycleFailure(this, "disable");
        }
    }

    /** Flips the enabled state. */
    public final void toggle() {
        setEnabled(!enabled);
    }

    public final int keybind() {
        return keybind;
    }

    public final void setKeybind(int key) {
        this.keybind = key < -1 ? -1 : key;
    }

    public final boolean showInHud() {
        return showInHud;
    }

    public final void setShowInHud(boolean show) {
        this.showInHud = show;
    }

    /** Restores every setting of this module to its default value. */
    public final void resetSettings() {
        for (Setting s : settings) {
            s.reset();
        }
    }

    /** Called when the module is switched on. */
    protected void onEnable() {
    }

    /** Called when the module is switched off. */
    protected void onDisable() {
    }

    /** Called every client tick while the module is enabled and the player is in a world. */
    public void onTick(GameApi game) {
    }

    /** Called when the player joins a world. */
    public void onWorldJoin(GameApi game) {
    }

    /** Called when the player leaves a world. */
    public void onWorldLeave(GameApi game) {
    }

    /** Called when the player attacks an entity. */
    public void onAttack(GameApi game) {
    }

    /** Called when the player takes damage. */
    public void onDamage(GameApi game) {
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AacModule)) {
            return false;
        }
        return id().equals(((AacModule) o).id());
    }

    @Override
    public final int hashCode() {
        return id().hashCode();
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{" + id() + (enabled ? " on" : " off") + "}";
    }
}
