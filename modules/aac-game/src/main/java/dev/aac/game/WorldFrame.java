package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.BlockOverlayModule;
import dev.aac.core.state.ModuleManager;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** Per-render-thread data shared by world geometry and the following HUD. */
final class WorldFrame {
    private static final ThreadLocal<WorldFrame> CURRENT = ThreadLocal.withInitial(WorldFrame::new);
    private static final String[] OVERLAYS = {"block_esp", "search", "spawner_finder", "bed_plates",
            "item_esp", "storage_esp", "projectiles", "player_esp", "tracers", "nametags"};

    final float[] view = new float[16], projection = new float[16];
    double x, y, z;
    List<EspTarget> items, storage, shots;
    private HudSource source;
    private final List<Runnable> commands = new ArrayList<>();
    private boolean collecting, pending;
    private WorldGl gl;
    private Origin origin;

    static WorldFrame forSource(HudSource source) {
        WorldFrame frame = CURRENT.get();
        return source != null && source == frame.source ? frame : null;
    }

    static void prepare(Object renderer) {
        WorldFrame frame = CURRENT.get();
        frame.reset();
        frame.collecting = true;
        try {
            CoreBridge.worldRender(renderer);
        } finally {
            frame.collecting = false;
            frame.pending = true;
        }
    }

    static void discard() {
        CURRENT.get().reset();
    }

    private void reset() {
        source = null;
        items = storage = shots = null;
        commands.clear();
        pending = false;
    }

    static boolean collect(WorldGl gl) {
        WorldFrame frame = CURRENT.get();
        if (!frame.collecting) return false;
        frame.gl = gl;
        // CB does not explicitly select depth for its initial block overlay.
        Object block = RootState.get().modules().get("block_overlay");
        if (block instanceof BlockOverlayModule && ((BlockOverlayModule) block).isEnabled()) {
            gl.depthTest(!((BlockOverlayModule) block).throughWalls());
        }
        return true;
    }

    static boolean defer(Runnable command) {
        WorldFrame frame = CURRENT.get();
        if (!frame.collecting) return false;
        frame.commands.add(command);
        return true;
    }

    private boolean needsCamera() {
        if (!commands.isEmpty()) return true;
        ModuleManager modules = RootState.get().modules();
        for (String id : OVERLAYS) {
            if (modules.get(id) != null && modules.get(id).isEnabled()) return true;
        }
        return false;
    }

    static void draw(Object client, float partial) {
        WorldFrame frame = CURRENT.get();
        if (!frame.pending) return;
        frame.pending = false;
        try {
            Object game = RootState.get().game();
            if (!(game instanceof HudSource) || client == null || !frame.needsCamera()) return;
            if (frame.gl == null) frame.gl = new WorldGl(client.getClass().getClassLoader());
            if (frame.origin == null || frame.origin.type != client.getClass()) {
                frame.origin = new Origin(client.getClass(), NameResolver.forClass(client.getClass()));
            }
            double[] pos = frame.origin.read(client, partial);
            if (pos != null) submit((HudSource) game, pos);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Without a known render origin leave the HUD on the analytic camera.
        } finally {
            frame.commands.clear();
        }
    }

    static void submit(HudSource hud, double[] pos) throws ReflectiveOperationException {
        CURRENT.get().render(hud, pos);
    }

    private void render(HudSource hud, double[] pos) throws ReflectiveOperationException {
        gl.matrix(0x0BA6, view);
        gl.matrix(0x0BA7, projection);
        if (projection[11] == 0 || projection[15] != 0) return; // Already orthographic.
        for (int i = 0; i < 16; i++) {
            if (!Float.isFinite(view[i]) || !Float.isFinite(projection[i])) return;
        }
        x = hud.eyeX();
        y = hud.eyeY();
        z = hud.eyeZ();
        double dx = x - pos[0], dy = y - pos[1], dz = z - pos[2];
        if (!Double.isFinite(dx) || !Double.isFinite(dy) || !Double.isFinite(dz)) return;
        // The host modelview already includes eye height, bobbing and third person.
        // Convert bridge eye-relative vertices to interpolated render-origin space once.
        for (int row = 0; row < 4; row++) {
            view[12 + row] += view[row] * dx + view[4 + row] * dy + view[8 + row] * dz;
        }
        source = hud;
        if (commands.isEmpty() || !gl.begin()) return;
        try {
            gl.offset(dx, dy, dz);
            for (Runnable command : commands) command.run();
        } finally {
            gl.end();
        }
    }

    /** Cache field bindings, never world or view-entity instances. */
    static final class Origin {
        final Class<?> type;
        private final Field camera;
        private final Field[] current = new Field[3], previous = new Field[3];

        Origin(Class<?> type, NameResolver names) throws ReflectiveOperationException {
            this.type = type;
            CbNames cb = names.mode() == NameResolver.Mode.CB ? CbNames.forMinecraftClass(type.getName()) : null;
            camera = field(type, cb == null ? names.fieldName("net/minecraft/client/Minecraft",
                    "renderViewEntity") : cb.fieldRenderViewEntity);
            String entity = "net/minecraft/entity/Entity";
            String[] positions = cb == null ? null : new String[]{cb.fieldPosX, cb.fieldPosY, cb.fieldPosZ};
            String[] prev = cb == null ? null : new String[]{cb.fieldPrevPosX, cb.fieldPrevPosY, cb.fieldPrevPosZ};
            for (int i = 0; i < 3; i++) {
                char axis = "XYZ".charAt(i);
                current[i] = field(camera.getType(), cb == null
                        ? names.fieldName(entity, "pos" + axis) : positions[i]);
                previous[i] = field(camera.getType(), cb == null
                        ? names.fieldName(entity, "lastTickPos" + axis) : prev[i]);
            }
        }

        private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
            for (Class<?> c = type; name != null && c != null; c = c.getSuperclass()) {
                try {
                    Field field = c.getDeclaredField(name);
                    field.setAccessible(true);
                    return field;
                } catch (NoSuchFieldException ignored) {
                }
            }
            throw new NoSuchFieldException(name);
        }

        double[] read(Object client, float partial) throws IllegalAccessException {
            Object entity = camera.get(client);
            if (entity == null || !Float.isFinite(partial)) return null;
            double[] result = new double[3];
            double t = Math.min(1, Math.max(0, partial));
            for (int i = 0; i < 3; i++) {
                double last = previous[i].getDouble(entity);
                result[i] = last + (current[i].getDouble(entity) - last) * t;
            }
            return result;
        }
    }
}
