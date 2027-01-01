package dev.aac.game;

import dev.aac.core.modules.HitboxesModule;
import dev.aac.core.modules.ItemEspModule;
import dev.aac.core.modules.ProjectilesModule;
import dev.aac.core.modules.StorageEspModule;

import java.util.List;

/** Shared world pass. Scope depth testing to one batch, including early returns. */
final class WorldMarkers {
    interface Sink {
        void depthTest(boolean enabled);
        void box(double x0, double y0, double z0, double x1, double y1, double z1,
                 int color, boolean outline, boolean fill, float width);
        void line(double x0, double y0, double z0, double x1, double y1, double z1, int color, float width);
    }

    private WorldMarkers() { }

    static void draw(Sink sink, HudSource source, double x, double y, double z,
                     ItemEspModule items, StorageEspModule storage, ProjectilesModule shots) {
        if (sink instanceof WorldGl && WorldFrame.defer(() -> draw(sink, source, x, y, z, items, storage, shots))) {
            return;
        }
        WorldFrame frame = WorldFrame.forSource(source);
        OverlayRenderer.EspCamera camera = frame == null ? null : OverlayRenderer.EspCamera.read(source, 1, 1);
        if (shots != null) {
            List<EspTarget> targets = source.projectileTargets(!shots.throughWalls());
            if (frame != null) frame.shots = targets;
            batch(sink, targets, x, y, z, null, null, shots, camera);
        }
        if (storage != null) {
            List<EspTarget> targets = source.storageTargets();
            if (frame != null) frame.storage = targets;
            batch(sink, targets, x, y, z, null, storage, null, camera);
        }
        if (items != null) {
            List<EspTarget> targets = source.itemTargets(!items.throughWalls());
            if (frame != null) frame.items = targets;
            batch(sink, targets, x, y, z, items, null, null, camera);
        }
        // Even a pass without ESP may be followed by Xray and trajectory primitives.
        if (shots == null && items == null && storage == null) sink.depthTest(true);
    }

    static void hitboxes(WorldGl gl, List<EspTarget> targets, double x, double y, double z, HitboxesModule module) {
        if (targets == null || WorldFrame.defer(() -> hitboxes(gl, targets, x, y, z, module))) return;
        float expand = module.expandAmount();
        boolean depth = !module.throughWalls();
        gl.depthTest(depth);
        try {
            for (EspTarget t : targets) {
                if (t == null || t.self || !t.finite() || !module.shouldDraw(t.player, t.lineOfSight, t.invisible)) continue;
                double half = t.width * 0.5 + expand;
                gl.box(t.x - x - half, t.y - y - expand, t.z - z - half,
                        t.x - x + half, t.y - y + t.height + expand, t.z - z + half,
                        module.color(), module.fillColor(), module.outline(), module.fill(), module.lineWidth());
            }
        } finally {
            gl.depthTest(true);
        }
    }

    static boolean showStorage(StorageEspModule storage, EspTarget target, double distance) {
        return !(target.opened && storage.ignoreOpened())
                && storage.shouldDrawAt(target.identifier(), distance, target.x, target.y, target.z);
    }

    private static void batch(Sink sink, List<EspTarget> targets, double x, double y, double z,
                              ItemEspModule items, StorageEspModule storage, ProjectilesModule shots,
                              OverlayRenderer.EspCamera camera) {
        if (targets == null || targets.isEmpty()) {
            sink.depthTest(true);
            return;
        }
        int limit = items != null ? items.limit() : storage != null ? storage.maxBlocks() : shots.limit();
        boolean depth = (items != null && !items.throughWalls()) || (shots != null && !shots.throughWalls());
        java.util.Set<Long> seen = storage == null ? null : new java.util.HashSet<>();
        sink.depthTest(depth);
        try {
            for (EspTarget target : targets) {
                if (limit <= 0) break;
                if (target == null || !target.finite() || (depth && !target.lineOfSight)) continue;
                double distance = target.distanceFrom(x, y, z);
                if (!Double.isFinite(distance)) continue;
                int color;
                boolean outline = true, fill = false, tracer;
                if (items != null) {
                    if (!items.shouldShow(target.identifier(), distance)) continue;
                    color = items.colorFor(target.identifier(), distance);
                    tracer = items.tracers();
                } else if (storage != null) {
                    if (!showStorage(storage, target, distance)) continue;
                    color = storage.colorFor(target.identifier(), distance);
                    outline = storage.drawOutline();
                    fill = storage.drawFill();
                    tracer = storage.tracers();
                } else {
                    if (!shots.shouldDraw(target.name, distance)) continue;
                    color = shots.colorFor(target.name, distance);
                    outline = shots.drawBox();
                    tracer = shots.drawLine();
                }
                double dx = target.x - x, bottom = target.boxBottom(storage != null) - y, dz = target.z - z;
                double half = target.boxWidth(storage != null) * 0.5;
                double height = target.boxHeight(storage != null);
                if (camera != null && (!camera.inFront(dx, target.y - y, dz)
                        || camera.box(target, target.boxBottom(storage != null), half * 2, height) == null)) continue;
                if (seen != null && !seen.add(OverlayRenderer.blockKey((int) Math.floor(target.x),
                        (int) Math.floor(target.y), (int) Math.floor(target.z)))) continue;
                if (outline || fill) {
                    sink.box(dx - half, bottom, dz - half, dx + half, bottom + height, dz + half,
                            color, outline, fill, 2f);
                }
                if (tracer) sink.line(0, 0, 0, dx, bottom + height * 0.5, dz, color, 2f);
                limit--;
            }
        } finally {
            sink.depthTest(true);
        }
    }
}
