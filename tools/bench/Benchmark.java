package dev.aac.bench;

import dev.aac.core.game.GameApi;
import dev.aac.core.modules.Modules;
import dev.aac.core.modules.hud.HudFormats;
import dev.aac.core.modules.render.CameraMath;
import dev.aac.core.modules.render.EspModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.ModuleManager;

import java.util.List;

/** Standalone, dependency-free microbenchmarks for AAC core logic. */
public final class Benchmark {
    private static final int TICK_WARMUP = 10000;
    private static final int OPERATION_WARMUP = 10000;
    private static final int AUXILIARY_OPERATIONS = 1000000;
    private static volatile long blackhole;

    private Benchmark() {
    }

    public static void main(String[] args) {
        int iterations = args.length == 0 ? 20000 : Integer.parseInt(args[0]);
        if (iterations <= 0) {
            throw new IllegalArgumentException("iterations must be positive");
        }

        ModuleManager manager = new ModuleManager();
        List<AacModule> modules = Modules.createAll();
        for (AacModule module : modules) {
            manager.register(module);
            module.setEnabled(true);
        }
        FakeGame game = new FakeGame();

        for (int i = 0; i < TICK_WARMUP; i++) {
            manager.tick(game);
        }
        measure("modules.tick_all_enabled", iterations, new Operation() {
            @Override public long run(int i) {
                manager.tick(game);
                return game.tickCount() + manager.all().size();
            }
        });

        measure("hud.coords_and_direction", AUXILIARY_OPERATIONS, new Operation() {
            @Override public long run(int i) {
                String coords = HudFormats.formatCoords(i * 0.125D, 64.0D, -i * 0.25D);
                String direction = HudFormats.direction(i * 0.73F);
                return coords.hashCode() * 31L + direction.hashCode();
            }
        });

        final float[] view = CameraMath.viewMatrix(0.0D, 0.0D, 0.0D, 0.0F, 0.0F);
        final float[] projection = CameraMath.perspective(70.0F, 16.0F / 9.0F, 0.05F, 128.0F);
        measure("esp.project_box", AUXILIARY_OPERATIONS, new Operation() {
            @Override public long run(int i) {
                EspModel.ScreenRect rect = EspModel.projectBox((i % 20) * 0.01D, 0.0D,
                        5.0D + (i % 7) * 0.1D, 0.6D, 1.8D, view, projection, 1920, 1080);
                return rect.valid ? (long) rect.x * 31L + (long) rect.y * 17L
                        + (long) rect.width * 13L + (long) rect.height : -1L;
            }
        });
    }

    private static void measure(String name, int ops, Operation operation) {
        long warmupChecksum = 0L;
        for (int i = 0; i < Math.min(OPERATION_WARMUP, ops); i++) {
            warmupChecksum += operation.run(i);
        }
        blackhole ^= warmupChecksum;
        long checksum = 0L;
        long start = System.nanoTime();
        for (int i = 0; i < ops; i++) {
            checksum += operation.run(i);
        }
        long elapsed = System.nanoTime() - start;
        blackhole ^= checksum;
        double nsPerOp = (double) elapsed / (double) ops;
        System.out.println("{\"name\":\"" + name + "\",\"ops\":" + ops
                + ",\"nsPerOp\":" + nsPerOp + ",\"msPerOp\":"
                + (nsPerOp / 1000000.0D) + ",\"checksum\":" + checksum + "}");
    }

    private interface Operation {
        long run(int i);
    }

    /** Minimal in-memory client with a stable active-world state. */
    private static final class FakeGame implements GameApi {
        private long ticks;

        @Override public boolean inGame() { return true; }
        @Override public boolean inWorld() { return true; }
        @Override public double playerX() { return 0.0D; }
        @Override public double playerY() { return 64.0D; }
        @Override public double playerZ() { return 0.0D; }
        @Override public float yaw() { return 0.0F; }
        @Override public float pitch() { return 0.0F; }
        @Override public void setYaw(float yaw) { }
        @Override public void setPitch(float pitch) { }
        @Override public float playerHealth() { return 20.0F; }
        @Override public int playerHurtTime() { return 0; }
        @Override public boolean isSprinting() { return false; }
        @Override public void setSprinting(boolean sprinting) { }
        @Override public boolean attackKeyDown() { return false; }
        @Override public boolean useKeyDown() { return false; }
        @Override public boolean forwardKeyDown() { return false; }
        @Override public boolean jumpKeyDown() { return false; }
        @Override public void leftClick() { }
        @Override public void rightClick() { }
        @Override public int fps() { return 60; }
        @Override public long tickCount() { return ++ticks; }
        @Override public void chat(String text) { }
        @Override public void notify(String text) { }
    }
}
