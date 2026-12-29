package dev.aac.core;

import dev.aac.api.Environment;
import dev.aac.api.McVersion;
import dev.aac.core.game.GameApi;
import dev.aac.core.i18n.I18n;
import dev.aac.core.i18n.Language;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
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
    private boolean wasInWorld;
    private int lastHurtTime;
    private boolean lastAttackDown;

    private RootState() {}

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
        boolean inWorld = false;
        try {
            inWorld = api.inGame() && api.inWorld();
        } catch (RuntimeException ignored) {
        }
        if (inWorld != wasInWorld) {
            wasInWorld = inWorld;
            AacLog.info("world " + (inWorld ? "joined" : "left") + " at tick " + ticks);
            if (inWorld) {
                modules.dispatchWorldJoin(api);
            } else {
                modules.dispatchWorldLeave(api);
            }
        }
        if (inWorld) {
            try {
                int hurt = api.playerHurtTime();
                if (hurt > lastHurtTime) modules.dispatchDamage(api);
                lastHurtTime = hurt;
                boolean attack = api.attackKeyDown();
                if (attack && !lastAttackDown) modules.dispatchAttack(api);
                lastAttackDown = attack;
            } catch (RuntimeException ignored) {
            }
        } else {
            lastHurtTime = 0;
            lastAttackDown = false;
        }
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
