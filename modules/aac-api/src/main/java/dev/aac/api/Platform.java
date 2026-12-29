package dev.aac.api;

/**
 * Platform hook implemented by every version / client adapter.
 *
 * <p>One adapter is created per running game. The adapter knows how to read and write
 * state of the Minecraft classes for its environment and forwards game callbacks to the
 * AAC runtime (which lives in {@code aac-core}).</p>
 */
public interface Platform {
    /** Environment this adapter serves. */
    Environment environment();

    /** Minecraft version. */
    McVersion version();

    /** Name of the namespace used to locate Minecraft members. */
    Namespace namespace();

    /** Called once from the injected hook as early as possible. */
    void install();

    /** Called every client tick (20/s) before game logic runs. */
    void onTick();

    /** Called every rendered frame; {@code partialTicks} blends simulation state. */
    void onRender(float partialTicks);

    /** Called when a world is loaded. */
    void onWorldJoin();

    /** Called when the player disconnects. */
    void onWorldLeave();
}
