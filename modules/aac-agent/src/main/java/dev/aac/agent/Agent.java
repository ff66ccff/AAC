package dev.aac.agent;

/**
 * Shared constants of the agent. The agent jar is appended to the game class path and its
 * classes are loaded by the game's own class loader, so it has to stay minimal.
 */
public final class Agent {
    public static final String AGENT_MAIN = "dev.aac.agent.AacAgent";
    public static final String LAUNCHER_MAIN = "dev.aac.launcher.AacLauncher";

    private Agent() {}
}
