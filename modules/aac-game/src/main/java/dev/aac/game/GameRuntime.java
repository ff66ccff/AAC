package dev.aac.game;

/**
 * Game-side runtime. One instance exists per JVM process and is registered in
 * {@code System.getProperties()} under a reconstructed key so that every class loader
 * defining hook call sites shares it. It depends on no agent class.
 */
public final class GameRuntime implements java.util.function.BiConsumer<String, Object> {
    public static final String RUNTIME_KEY = keyFromCodes(new int[]{97, 97, 99, 46, 114, 117, 110, 116, 105, 109, 101});

    private static String keyFromCodes(int[] codes) {
        char[] chars = new char[codes.length];
        for (int i = 0; i < codes.length; i++) chars[i] = (char) codes[i];
        return new String(chars);
    }

    private static final GameRuntime FALLBACK = new GameRuntime();

    private final CameraKeys.Movement cameraMovement = new CameraKeys.Movement();
    private final XrayRefresh xrayRefresh = new XrayRefresh();
    private volatile boolean started;
    private volatile int ticks;
    private volatile Object minecraft;
    private volatile long firstTickAt;
    private volatile long lastTickAt;
    private volatile long tickIntervalSum;
    private volatile int tickIntervals;
    private volatile int renders;
    private volatile int guiInputs;
    private volatile int overlays;
    private volatile boolean logging;
    private volatile boolean statsStarted;

    private GameRuntime() {}

    /** Returns the process-wide runtime registered in the system properties. */
    public static GameRuntime get() {
        Object o = System.getProperties().get(RUNTIME_KEY);
        if (o instanceof GameRuntime) return (GameRuntime) o;
        synchronized (GameRuntime.class) {
            o = System.getProperties().get(RUNTIME_KEY);
            if (o instanceof GameRuntime) return (GameRuntime) o;
            System.getProperties().put(RUNTIME_KEY, FALLBACK);
            return FALLBACK;
        }
    }

    public boolean started() { return started; }
    public int ticks() { return ticks; }
    public int renders() { return renders; }
    public int guiInputs() { return guiInputs; }
    public int overlays() { return overlays; }
    public Object minecraft() { return minecraft; }

    public double averageTickIntervalMs() {
        int n = tickIntervals;
        return n == 0 ? 0.0 : (tickIntervalSum / (double) n) / 1_000_000.0;
    }

    public long firstTickAtNanos() { return firstTickAt; }
    public long lastTickAtNanos() { return lastTickAt; }
    public void setLogging(boolean on) { logging = on; }

    /** {@link java.util.function.BiConsumer} entry used by the injected bytecode dispatcher. */
    @Override
    public void accept(String name, Object arg) {
        onHook(name, arg);
    }

    /** Hook entry point: {@code onHook(String name, Object arg)}. */
    public void onHook(String name, Object arg) {
        if ("renderBlock".equals(name)) {
            CoreBridge.renderBlock(arg);
        } else if ("renderBlockPos".equals(name)) {
            CoreBridge.renderBlockPos(arg);
        } else if ("renderEntity".equals(name)) {
            EntityTint.enter(minecraft, arg);
            CoreBridge.renderEntity(arg);
            if (arg != null) EntityTint.apply();
        } else if ("renderEntityReturn".equals(name)) {
            try {
                CoreBridge.renderEntityReturn(arg);
            } finally {
                if (arg != null) EntityTint.exit(arg);
            }
        } else if ("packetSend".equals(name)) {
            CoreBridge.packetSend(arg);
        } else if ("packetReceive".equals(name)) {
            CoreBridge.packetReceive(arg);
        } else if ("clientTick".equals(name)) {
            EntityTint.unwind();
            WorldFrame.discard();
            onClientTick(arg);
        } else if ("clientRender".equals(name)) {
            EntityTint.unwind();
            renders++;
            CoreBridge.overlay(arg);
        } else if ("guiInput".equals(name)) {
            guiInputs++;
        } else if ("guiRender".equals(name)) {
            EntityTint.unwind();
            onGuiRender(arg);
        } else if ("worldRender".equals(name)) {
            EntityTint.unwind();
            WorldFrame.prepare(arg);
        } else if ("worldGeometry".equals(name) && arg instanceof Float) {
            WorldFrame.draw(minecraft, (Float) arg);
        } else if ("mouseOverReturn".equals(name)) {
            CoreBridge.mouseOver(arg);
        } else if ("moveInputReturn".equals(name)) {
            CoreBridge.moveInput(arg);
            cameraMovement.isolate(minecraft, arg);
        }
    }

    private void onGuiRender(Object guiIngame) {
        overlays++;
        CoreBridge.overlay(guiIngame);
    }

    private void onClientTick(Object mc) {
        minecraft = mc;
        long now = System.nanoTime();
        if (!started) {
            started = true;
            firstTickAt = now;
            CoreBridge.install(mc);
        }
        if (lastTickAt != 0L) {
            long delta = now - lastTickAt;
            if (delta > 0 && delta < 5_000_000_000L) {
                tickIntervalSum += delta;
                tickIntervals++;
            }
        }
        lastTickAt = now;
        ticks++;
        CoreBridge.tick(mc);
        xrayRefresh.tick(mc);
    }

    /** Starts the daemon stats thread (idempotent). */
    public void startStats() {
        if (statsStarted) return;
        synchronized (this) {
            if (statsStarted) return;
            statsStarted = true;
        }
        new StatsThread().start();
    }

    /** One-line summary written to stdout every few seconds by the stats thread. */
    public String summary() {
        return "started=" + started + " ticks=" + ticks + " renders=" + renders + " overlays=" + overlays
                + " guiInputs=" + guiInputs
                + " avgTickMs=" + String.format(java.util.Locale.ROOT, "%.2f", averageTickIntervalMs())
                + " mc=" + (minecraft == null ? "null" : minecraft.getClass().getName());
    }
}
