package dev.aac.game;

/**
 * Hook registration facade. The agent's {@code Hooks} class only forwards to the runtime
 * object stored in the system properties; this class provides the public static entry so
 * the game runtime can register itself early (from the agent) or lazily (from tests).
 */
public final class GameBootstrap {
    public static final String PROP_DEBUG = "aac.debug";

    private GameBootstrap() {}

    /** Registers the process-wide runtime for the agent hook call sites. */
    public static void attachToAgent() {
        GameRuntime rt = GameRuntime.get();
        rt.setLogging(Boolean.getBoolean(PROP_DEBUG));
        System.getProperties().put(GameRuntime.RUNTIME_KEY, rt);
        rt.startStats();
    }
}
