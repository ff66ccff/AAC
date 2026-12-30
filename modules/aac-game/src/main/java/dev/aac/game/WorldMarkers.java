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
        if (shots != null) {
            batch(sink, source.projectileTargets(), x, y, z, null, null, shots);
        }
        if (storage != null) {
            batch(sink, source.storageTargets(), x, y, z, null, storage, null);
        }
        if (items != null) {
            batch(sink, source.itemTargets(), x, y, z, items, null, null);
        }
    }

    static void hitboxes(WorldGl gl, List<EspTarget> targets, double x, double y, double z, HitboxesModule module) {
        float expand = module.expandAmount();
        boolean depth = !module.throughWalls();
        if (depth) gl.depthTest(true);
        try {
            for (EspTarget t : targets) {
                if (t == null || t.self || !t.finite() || !module.shouldDraw(t.player, t.lineOfSight, t.invisible)) continue;
                double half = t.width * 0.5 + expand;
                gl.box(t.x - x - half, t.y - y - expand, t.z - z - half,
                        t.x - x + half, t.y - y + t.height + expand, t.z - z + half,
                        module.color(), module.fillColor(), module.outline(), module.fill(), module.lineWidth());
            }
        } finally {
            if (depth) gl.depthTest(false);
        }
    }

    static boolean showStorage(StorageEspModule storage, EspTarget target, double distance) {
        return !(target.opened && storage.ignoreOpened())
                && storage.shouldDrawAt(target.identifier(), distance, target.x, target.y, target.z);
    }

    private static void batch(Sink sink, List<EspTarget> targets, double x, double y, double z,
                              ItemEspModule items, StorageEspModule storage, ProjectilesModule shots) {
        if (targets == null || targets.isEmpty()) return;
        int limit = items != null ? items.limit() : storage != null ? storage.maxBlocks() : shots.limit();
        boolean depth = (items != null && !items.throughWalls()) || (shots != null && !shots.throughWalls());
        if (depth) sink.depthTest(true);
        try {
            for (EspTarget target : targets) {
                if (limit <= 0) break;
                if (target == null || !target.finite()) continue;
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
                double half = Math.max(0.15, target.boxWidth(storage != null)) * 0.5;
                double height = Math.max(0.15, target.boxHeight(storage != null));
                if (outline || fill) {
                    sink.box(dx - half, bottom, dz - half, dx + half, bottom + height, dz + half,
                            color, outline, fill, 2f);
                }
                if (tracer) sink.line(0, 0, 0, dx, bottom + height * 0.5, dz, color, 2f);
                limit--;
            }
        } finally {
            if (depth) sink.depthTest(false);
        }
    }
}
