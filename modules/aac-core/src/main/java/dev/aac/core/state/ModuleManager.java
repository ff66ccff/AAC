package dev.aac.core.state;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.ModuleHealth.Phase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Registry and event dispatcher for all modules, plus state persistence helpers. */
public final class ModuleManager {
    private final List<AacModule> modules = new ArrayList<AacModule>();
    private final Map<String, AacModule> byId = new LinkedHashMap<String, AacModule>();
    private long lastTickNanos = -1L;

    /** Registers a module; throws IllegalArgumentException when its id is already taken. */
    public void register(AacModule m) {
        if (m == null) {
            throw new IllegalArgumentException("Module must not be null");
        }
        String id = m.id();
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Module id must not be empty");
        }
        if (byId.containsKey(id)) {
            throw new IllegalArgumentException("Duplicate module id '" + id + "'");
        }
        modules.add(m);
        byId.put(id, m);
    }

    /** Removes a module by id, returning the removed module or null if not registered. */
    public AacModule unregister(String id) {
        AacModule m = id == null ? null : byId.remove(id);
        if (m != null) {
            modules.remove(m);
        }
        return m;
    }

    /** Returns the module with the given id, or null if missing. */
    public AacModule get(String id) {
        return id == null ? null : byId.get(id);
    }

    /** Returns all modules in registration order (unmodifiable). */
    public List<AacModule> all() {
        return Collections.unmodifiableList(modules);
    }

    /** Returns all modules of the given category in registration order. */
    public List<AacModule> byCategory(Category c) {
        List<AacModule> out = new ArrayList<AacModule>();
        for (AacModule m : modules) {
            if (m.category() == c) {
                out.add(m);
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** Returns all enabled modules in registration order. */
    public List<AacModule> enabled() {
        List<AacModule> out = new ArrayList<AacModule>();
        for (AacModule m : modules) {
            if (m.isEnabled()) {
                out.add(m);
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** Returns the number of caught runtime exceptions per module id. */
    public Map<String, Integer> errors() {
        Map<String, Integer> errors = new LinkedHashMap<>();
        for (AacModule module : modules) {
            if (module.health.failures() > 0) errors.put(module.id(), module.health.failures());
        }
        return Collections.unmodifiableMap(errors);
    }

    /** Returns the System.nanoTime() of the last accepted tick, or -1 before the first tick. */
    public long lastTickNanos() {
        return lastTickNanos;
    }

    /** Ticks enabled modules when the game is running and the player is in a world. */
    public void tick(GameApi game) {
        if (game == null) {
            return;
        }
        lastTickNanos = System.nanoTime();
        boolean active;
        try {
            active = game.inGame() && game.inWorld();
        } catch (RuntimeException | LinkageError | AssertionError e) {
            return;
        }
        if (!active) {
            return;
        }
        dispatch(game, Phase.TICK);
    }

    /** Dispatches an attack event to enabled modules. */
    public void dispatchAttack(GameApi game) {
        dispatch(game, Phase.ATTACK);
    }

    /** Dispatches a damage event to enabled modules. */
    public void dispatchDamage(GameApi game) {
        dispatch(game, Phase.DAMAGE);
    }

    /** Dispatches a world-join event to enabled modules. */
    public void dispatchWorldJoin(GameApi game) {
        dispatch(game, Phase.WORLD_JOIN);
    }

    /** Dispatches a world-leave event to enabled modules. */
    public void dispatchWorldLeave(GameApi game) {
        dispatch(game, Phase.WORLD_LEAVE);
    }

    private void dispatch(GameApi game, Phase phase) {
        if (game == null) return;
        for (AacModule m : snapshot()) {
            if (!m.isEnabled()) continue;
            try {
                switch (phase) {
                    case TICK: m.onTick(game); break;
                    case ATTACK: m.onAttack(game); break;
                    case DAMAGE: m.onDamage(game); break;
                    case WORLD_JOIN: m.onWorldJoin(game); break;
                    case WORLD_LEAVE: m.onWorldLeave(game); break;
                    default: throw new IllegalArgumentException("Unexpected event");
                }
                m.health.success(phase);
            } catch (RuntimeException | LinkageError | AssertionError failure) {
                m.health.failure(m, game, phase);
            }
        }
    }

    public boolean updateHud(String id, GameApi game, Runnable update) {
        return guard(id, game, Phase.HUD_MODEL, update);
    }

    public boolean drawHud(String id, GameApi game, Runnable draw) {
        return guard(id, game, Phase.HUD_DRAW, draw);
    }

    /** Isolate bad module metadata from the enabled-module list without allocating a callback per row. */
    public Category hudCategory(AacModule module, GameApi game) {
        try {
            Category category = module.category();
            if (category == null) throw new IllegalStateException("Missing category");
            module.health.success(Phase.HUD_ENTRY);
            return category;
        } catch (RuntimeException | LinkageError | AssertionError failure) {
            module.health.failure(module, game, Phase.HUD_ENTRY);
            return null;
        }
    }

    public boolean bridgeTick(String id, GameApi game, Runnable action) {
        return guard(id, game, Phase.BRIDGE, action);
    }

    // Previews and cleanup may run for disabled modules. Shared passes have no single owner.
    private boolean guard(String id, GameApi game, Phase phase, Runnable callback) {
        AacModule module = get(id);
        if (module != null && module.health.tripped() && phase != Phase.BRIDGE) return false;
        try {
            callback.run();
            if (module != null) module.health.success(phase);
            return true;
        } catch (RuntimeException | LinkageError | AssertionError failure) {
            if (module != null) module.health.failure(module, game, phase);
            return false;
        }
    }

    private List<AacModule> snapshot() {
        return new ArrayList<AacModule>(modules);
    }

    /** Builds a compact state map containing only non-default values. */
    public Map<String, Object> saveState() {
        Map<String, Object> enabledMap = new LinkedHashMap<String, Object>();
        Map<String, Object> keybinds = new LinkedHashMap<String, Object>();
        Map<String, Object> settingsMap = new LinkedHashMap<String, Object>();
        for (AacModule m : modules) {
            if (m.isEnabled()) {
                enabledMap.put(m.id(), Boolean.TRUE);
            }
            if (m.keybind() != -1) {
                keybinds.put(m.id(), Integer.valueOf(m.keybind()));
            }
            Map<String, Object> changed = new LinkedHashMap<String, Object>();
            for (Setting s : m.settings()) {
                if (!isDefault(s)) {
                    s.writeTo(changed);
                }
            }
            if (m.isEnabled() || !changed.isEmpty()) {
                settingsMap.put(m.id(), changed);
            }
        }
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("enabled", enabledMap);
        out.put("keybinds", keybinds);
        out.put("settings", settingsMap);
        return out;
    }

    /** Applies a state map produced by {@link #saveState()}; unknown ids are ignored. */
    public void loadState(Map<String, Object> state) {
        if (state == null) {
            return;
        }
        Map<String, Object> enabledMap = Json.asObject(state.get("enabled"));
        Map<String, Object> keybinds = Json.asObject(state.get("keybinds"));
        Map<String, Object> settingsMap = Json.asObject(state.get("settings"));
        Set<String> known = new LinkedHashSet<String>(byId.keySet());
        for (String id : known) {
            AacModule m = byId.get(id);
            if (m == null) {
                continue;
            }
            m.setEnabled(Json.asBool(enabledMap.get(id), false));
            Object kb = keybinds.get(id);
            m.setKeybind(kb instanceof Number ? ((Number) kb).intValue() : -1);
            if (settingsMap.get(id) instanceof Map) {
                m.resetSettings();
                Map<String, Object> sm = Json.asObject(settingsMap.get(id));
                for (Setting s : m.settings()) {
                    s.readFrom(sm);
                }
            } else {
                m.resetSettings();
            }
        }
    }

    /** Disables every enabled module and returns the ids that were disabled, in order. */
    public List<String> panic() {
        List<String> disabled = new ArrayList<String>();
        for (AacModule m : snapshot()) {
            if (m.isEnabled()) {
                m.setEnabled(false);
                disabled.add(m.id());
            }
        }
        return disabled;
    }

    private static boolean isDefault(Setting s) {
        Setting d = s.copy();
        d.reset();
        Map<String, Object> a = new LinkedHashMap<String, Object>();
        Map<String, Object> b = new LinkedHashMap<String, Object>();
        s.writeTo(a);
        d.writeTo(b);
        Object va = a.get(s.id());
        Object vb = b.get(s.id());
        if (va instanceof Number && vb instanceof Number) {
            return Double.compare(((Number) va).doubleValue(), ((Number) vb).doubleValue()) == 0;
        }
        return va == null ? vb == null : va.equals(vb);
    }
}
