package dev.aac.core;

import dev.aac.api.Environment;
import dev.aac.api.McVersion;
import dev.aac.core.command.BuiltinCommands;
import dev.aac.core.command.CommandRegistry;
import dev.aac.core.game.GameApi;
import dev.aac.core.i18n.I18n;
import dev.aac.core.i18n.Language;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.MenuKeyConfig;
import dev.aac.core.state.ModuleManager;
import dev.aac.core.state.Profile;
import dev.aac.core.state.ProfileStore;
import dev.aac.core.state.Setting;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Process-wide AAC runtime state, independent of Minecraft classes. The game bridge feeds
 * it the {@link GameApi} and calls {@link #tick()} once per client tick; the GUI/HUD read
 * from it.
 */
public final class RootState {
    private static final RootState INSTANCE = new RootState();

    private final ModuleManager modules = new ModuleManager();
    private final ModuleCatalog catalog = new ModuleCatalog();
    private volatile GameApi game;
    private volatile Environment environment = Environment.UNKNOWN;
    private volatile McVersion version = McVersion.parse("1.8.9");
    private volatile boolean running;
    private volatile long ticks;
    private ProfileStore profiles;
    private volatile String activeProfile = "default";
    private MenuKeyConfig menuKeyConfig;
    private final dev.aac.core.game.EventDetector events = new dev.aac.core.game.EventDetector();
    private CommandRegistry commands;
    private boolean chatHandling;

    private RootState() {
        commands = BuiltinCommands.create(new BuiltinCommands.Context() {
            @Override public ModuleManager modules() { return modules; }
            @Override public List<String> profiles() {
                return profiles == null ? java.util.Collections.<String>emptyList() : profiles.list();
            }
            @Override public boolean switchProfile(String name) {
                if (profiles == null || name == null || !profiles.list().contains(name)) return false;
                RootState.this.switchProfile(name);
                return true;
            }
            @Override public Language language() { return I18n.get().language(); }
            @Override public boolean setLanguage(String languageId) {
                if (languageId == null) return false;
                for (Language lang : Language.values()) {
                    if (lang.id().equalsIgnoreCase(languageId)) {
                        I18n.get().setLanguage(lang);
                        return true;
                    }
                }
                return false;
            }
        });
    }

    /**
     * Handles chat text intercepted by the agent hook. Returns true when the message was a
     * local AAC command and must not be sent to the server.
     */
    public boolean handleChatMessage(String text) {
        if (text == null || chatHandling || commands == null) return false;
        String trimmed = text.trim();
        if (trimmed.length() < 2 || trimmed.charAt(0) != '.') return false;
        chatHandling = true;
        try {
            String feedback = commands.dispatch(trimmed, '.');
            if (feedback != null && !feedback.isEmpty()) {
                GameApi api = game;
                if (api != null) api.sendChat(feedback);
                AacLog.info("command " + trimmed + " -> " + feedback);
            }
            return true;
        } catch (Throwable t) {
            AacLog.error("chat command failed", t);
            return false;
        } finally {
            chatHandling = false;
        }
    }

    public static RootState get() {
        return INSTANCE;
    }

    public ModuleManager modules() { return modules; }
    public ModuleCatalog catalog() { return catalog; }
    public GameApi game() { return game; }
    public Environment environment() { return environment; }
    public McVersion version() { return version; }
    public boolean running() { return running; }
    public long ticks() { return ticks; }
    public String activeProfile() { return activeProfile; }

    /** Disables every enabled module, preserves its bindings/settings, and saves the active profile. */
    public int disableAllModules() {
        int disabled = 0;
        for (AacModule module : modules.all()) {
            if (module.isEnabled()) {
                module.setEnabled(false);
                disabled++;
            }
        }
        saveActiveProfile();
        return disabled;
    }

    public void setGameApi(GameApi api) { this.game = api; }
    public void setEnvironment(Environment env) { if (env != null) this.environment = env; }
    public void setVersion(McVersion v) { if (v != null) this.version = v; }

    /** Called once from the bridge when the Minecraft instance is first seen. */
    public synchronized void start() {
        if (running) return;
        running = true;
        try {
            AacLog.setFile(new java.io.File(AacPaths.logsDir(), "aac.log"));
        } catch (Throwable ignored) {
        }
        I18n.get();
        if (modules.all().isEmpty()) {
            dev.aac.core.modules.Modules.register(modules);
        }
        ProfileStore store = new ProfileStore(AacPaths.profilesDir().toPath());
        this.profiles = store;
        if (!store.list().contains(activeProfile)) {
            try {
                store.save(new Profile(activeProfile, new LinkedHashMap<String, Object>()));
            } catch (java.io.IOException e) {
                AacLog.error("could not create default profile", e);
            }
        }
        Profile p = store.loadOrDefault(activeProfile);
        modules.loadState(p.state());
        AacLog.info("root started: env=" + environment + " version=" + version + " profile=" + activeProfile
                + " modules=" + modules.all().size() + " enabled=" + modules.enabled().size());
    }

    /** Driven by the bridge on every client tick. */
    public void tick() {
        ticks++;
        GameApi api = game;
        if (api == null) return;
        dev.aac.core.game.EventDetector.Events ev = events.poll(api);
        if (ev.worldJoin) {
            AacLog.info("world joined at tick " + ticks);
            modules.dispatchWorldJoin(api);
        } else if (ev.worldLeave) {
            AacLog.info("world left at tick " + ticks);
            modules.dispatchWorldLeave(api);
        }
        if (ev.damaged) modules.dispatchDamage(api);
        if (ev.attacked) modules.dispatchAttack(api);
        modules.tick(api);
    }

    // ---- profiles ---------------------------------------------------------

    public ProfileStore profiles() {
        return profiles;
    }

    public void switchProfile(String name) {
        if (profiles == null || name == null) return;
        Profile p = profiles.loadOrDefault(name);
        modules.loadState(p.state());
        activeProfile = name;
        AacLog.info("profile switched to " + name);
    }

    public void saveActiveProfile() {
        if (profiles == null) return;
        try {
            profiles.save(new Profile(activeProfile, modules.saveState()));
        } catch (Exception e) {
            AacLog.error("profile save failed", e);
        }
    }

    /** Creates a new profile from the current module state and switches to it. */
    public synchronized boolean createProfile(String name) {
        if (profiles == null || name == null) return false;
        String clean = ProfileStore.sanitizeName(name);
        if (clean.isEmpty() || profiles.list().contains(clean)) return false;
        saveActiveProfile();
        try {
            profiles.save(new Profile(clean, modules.saveState()));
            activeProfile = clean;
            AacLog.info("profile created and switched to " + clean);
            return true;
        } catch (Exception e) {
            AacLog.error("profile create failed", e);
            return false;
        }
    }

    // ---- client configuration ---------------------------------------------

    private synchronized MenuKeyConfig menuKeyConfig() {
        if (menuKeyConfig == null) {
            menuKeyConfig = MenuKeyConfig.load(
                    AacPaths.home().toPath().resolve(MenuKeyConfig.FILE_NAME));
        }
        return menuKeyConfig;
    }

    /** Key code that toggles the ClickGUI; defaults to tilde/grave (41). */
    public int menuKey() {
        return menuKeyConfig().key();
    }

    /** Sets and persists the ClickGUI toggle key; rejects Escape and invalid codes. */
    public boolean setMenuKey(int keyCode) {
        return menuKeyConfig().setKey(keyCode);
    }

    /** Restores the default tilde/grave ClickGUI toggle key. */
    public void resetMenuKey() {
        menuKeyConfig().reset();
    }

    // ---- localisation -----------------------------------------------------

    public Language language() { return I18n.get().language(); }

    public void setLanguage(Language lang) { I18n.get().setLanguage(lang); }

    public String tr(String key, Object... args) { return I18n.get().tr(key, args); }

    // ---- module catalog (what the GUI lists) ------------------------------

    /** Read-only metadata of a registered module for GUI rendering. */
    public static final class ModuleInfo {
        public final String id;
        public final Category category;
        public final List<Setting> settings = new ArrayList<Setting>();

        ModuleInfo(String id, Category category) {
            this.id = id;
            this.category = category;
        }
    }

    /**
     * Minimal registry the core exposes so the GUI can be developed against stable data
     * before the concrete module implementations land. Modules registered through
     * {@link #register(AacModule)} are merged in on demand.
     */
    public static final class ModuleCatalog {
        private final Map<String, AacModule> modules = new LinkedHashMap<String, AacModule>();

        public void add(AacModule m) {
            if (m != null && !modules.containsKey(m.id())) modules.put(m.id(), m);
        }

        public List<AacModule> all() {
            return new ArrayList<AacModule>(modules.values());
        }
    }

    public void register(AacModule module) {
        catalog.add(module);
        if (modules.get(module.id()) == null) modules.register(module);
    }
}
