package dev.aac.core.state;

import dev.aac.core.game.GameApi;
import dev.aac.core.modules.PanicModule;

import java.util.function.IntPredicate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Dispatches key presses to modules with matching key bindings. */
public final class BindManager {
    private final ModuleManager modules;
    private final KeybindConflictModel conflictModel = new KeybindConflictModel();
    private final Set<Integer> downKeys = new LinkedHashSet<Integer>();

    /** Creates a dispatcher for the given module registry. */
    public BindManager(ModuleManager modules) {
        if (modules == null) {
            throw new IllegalArgumentException("Module manager must not be null");
        }
        this.modules = modules;
    }

    /** Check the armed emergency action before macros, feature keys and ordinary toggles. */
    public boolean panicPressed(PanicModule panic, int menuKey, IntPredicate pressed, GameApi game) {
        if (panic == null || !panic.isEnabled()) return false;
        return panicKey(panic, panic.keybind(), menuKey, pressed, game)
                || panicKey(panic, panic.emergencyKey(), menuKey, pressed, game);
    }

    private boolean panicKey(PanicModule panic, int key, int menuKey, IntPredicate pressed, GameApi game) {
        if (key == menuKey || !MenuKeyConfig.isValidMenuKey(key)) return false;
        boolean down = pressed.test(key);
        boolean previous = isDown(key);
        if (down) downKeys.add(key);
        else onKeyUp(key);
        return panic.shouldDisableAll(down, previous, previous, game);
    }

    /** Toggles modules bound to the given key and returns their ids in registration order. */
    public List<String> onKey(int keyCode) {
        List<String> toggled = new ArrayList<String>();
        if (keyCode < 0) {
            return toggled;
        }
        for (AacModule module : modules.all()) {
            if (module.keybind() == keyCode) {
                module.toggle();
                toggled.add(module.id());
            }
        }
        return toggled;
    }

    /** Dispatches a key-down event once until the matching key-up event. */
    public List<String> onKeyDown(int keyCode) {
        Integer key = Integer.valueOf(keyCode);
        if (downKeys.contains(key)) {
            return Collections.emptyList();
        }
        downKeys.add(key);
        return onKey(keyCode);
    }

    /** Marks the key as released. */
    public void onKeyUp(int keyCode) {
        downKeys.remove(Integer.valueOf(keyCode));
    }

    /** Clears all tracked key-down states. */
    public void releaseAll() {
        downKeys.clear();
    }

    /** Returns key bindings grouped by ascending key code and module registration order. */
    public Map<Integer, List<String>> bindings() {
        Map<Integer, List<String>> result = new LinkedHashMap<Integer, List<String>>();
        for (AacModule module : modules.all()) {
            int keyCode = module.keybind();
            if (keyCode < 0) {
                continue;
            }
            Integer key = Integer.valueOf(keyCode);
            List<String> ids = result.get(key);
            if (ids == null) {
                ids = new ArrayList<String>();
                result.put(key, ids);
            }
            ids.add(module.id());
        }
        Map<Integer, List<String>> sorted = new LinkedHashMap<Integer, List<String>>();
        List<Integer> keys = new ArrayList<Integer>(result.keySet());
        Collections.sort(keys);
        for (Integer key : keys) {
            sorted.put(key, Collections.unmodifiableList(result.get(key)));
        }
        return Collections.unmodifiableMap(sorted);
    }

    /** Returns current keybind conflicts in ascending key code order. */
    public List<KeybindConflictModel.Conflict> conflicts() {
        return conflictModel.conflicts(keybindsByModule());
    }

    /** Checks whether another module uses the proposed key without changing any bindings. */
    public boolean wouldConflict(String moduleId, int keyCode) {
        return conflictModel.hasConflict(keybindsByModule(), moduleId, keyCode);
    }

    private Map<String, Integer> keybindsByModule() {
        Map<String, Integer> keybinds = new LinkedHashMap<String, Integer>();
        for (AacModule module : modules.all()) {
            keybinds.put(module.id(), Integer.valueOf(module.keybind()));
        }
        return keybinds;
    }

    /** Returns whether the key is currently tracked as down. */
    public boolean isDown(int keyCode) {
        return downKeys.contains(Integer.valueOf(keyCode));
    }
}
