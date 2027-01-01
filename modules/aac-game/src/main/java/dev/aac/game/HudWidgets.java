package dev.aac.game;

import dev.aac.core.game.GameApi;
import dev.aac.core.hud.KeystrokesLayout.KeyBox;
import dev.aac.core.i18n.I18n;
import dev.aac.core.modules.ArmorStatusModule;
import dev.aac.core.modules.ClockModule;
import dev.aac.core.modules.CompassModule;
import dev.aac.core.modules.CoordsFpsModule;
import dev.aac.core.modules.DuelInfoModule;
import dev.aac.core.modules.FriendsModule;
import dev.aac.core.modules.KeystrokesModule;
import dev.aac.core.modules.NameProtectModule;
import dev.aac.core.modules.PotionStatusModule;
import dev.aac.core.modules.RadarModule;
import dev.aac.core.modules.ReachDisplayModule;
import dev.aac.core.modules.ScoreboardModule;
import dev.aac.core.modules.TargetIndicatorModule;
import dev.aac.core.modules.TextGuiModule;
import dev.aac.core.modules.WatermarkModule;
import dev.aac.core.modules.hud.ArmorStatusModel;
import dev.aac.core.modules.hud.CompassModel;
import dev.aac.core.modules.hud.HudLayout.Anchor;
import dev.aac.core.modules.hud.KeystrokesModel;
import dev.aac.core.modules.hud.PotionStatusModel;
import dev.aac.core.modules.hud.RadarModel;
import dev.aac.core.modules.hud.ScoreboardModel;
import dev.aac.core.modules.hud.TargetInfoModel;
import dev.aac.core.modules.hud.TextGuiModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.ModuleManager;
import dev.aac.core.ui.HudStyle.Key;
import dev.aac.core.ui.HudVisibilityModel;
import dev.aac.core.ui.HudWidgetRegistry;
import dev.aac.game.HudCanvas.Widget;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static dev.aac.core.ui.HudEditorState.*;
import static dev.aac.game.HudCanvas.ACCENT;
import static dev.aac.game.HudCanvas.INK;

/** HUD-only rendering. Optional data never needs an active game or module for an editor preview. */
final class HudWidgets {
    final ArmorStatusModel armor = new ArmorStatusModel();
    final PotionStatusModel potions = new PotionStatusModel();
    final ScoreboardModel scoreboard = new ScoreboardModel();
    final KeystrokesModel keys = new KeystrokesModel();
    final TargetInfoModel targetInfo = new TargetInfoModel();
    private final Map<String, Long> appeared = new HashMap<>();
    private final long[] lastPress = new long[KeystrokesModel.Key.values().length];

    void draw(HudCanvas c, ModuleManager modules, GameApi game, HudSource source, Runnable esp) {
        Predicate<String> enabled = OverlayRenderer.visibleWidgets(modules, false);
        // Live widgets keep their in-game positions when the editor adds disabled previews.
        pass(c, modules, game, source, esp, id -> enabled.test(id) && !c.state.style(id).hidden(), false);
        if (c.editor != null) {
            pass(c, modules, game, source, esp, id -> !c.drawn(id), true);
        }
    }

    private void pass(HudCanvas c, ModuleManager modules, GameApi game, HudSource source, Runnable esp,
                      Predicate<String> visible, boolean previewing) {
        long millis = System.currentTimeMillis();
        long now = System.nanoTime();
        NameProtectModule protect = module(modules, "name_protect", NameProtectModule.class);
        FriendsModule friends = module(modules, FRIENDS, FriendsModule.class);
        int ping = -1, fps = 0;
        try {
            boolean metrics = visible.test(WATERMARK) || visible.test(COORDS);
            if (metrics && game != null && game.inWorld()) fps = game.fps();
            if (metrics && source != null) ping = source.ping();
        } catch (RuntimeException ignored) {
            // Optional metrics are not available on every bridge.
        }
        WatermarkModule wm = module(modules, WATERMARK, WatermarkModule.class);
        if (visible.test(WATERMARK) && wm != null) {
            String zone = ZoneId.systemDefault().getId();
            c.widget(WATERMARK, wm.anchor(), 0, 0)
                    .paint(10, 1, wm.color(), wm.showBackground(), wm.showShadow(), wm.opacity())
                    .rows(wm.isEnabled() ? wm.lines(fps, ping, millis, zone) : wm.preview(fps, ping, millis, zone), 46);
        }
        CoordsFpsModule coords = module(modules, COORDS, CoordsFpsModule.class);
        if (visible.test(COORDS) && coords != null) {
            List<String> lines = Collections.emptyList();
            try {
                if (game != null && game.inWorld()) {
                    lines = coords.lines(game.playerX(), game.playerY(), game.playerZ(), game.yaw(), fps, ping);
                }
            } catch (RuntimeException unavailable) {
                // World may have changed since the last tick.
            }
            c.widget(COORDS, coords.anchor(), coords.offsetX(), coords.offsetY())
                    .paint(coords.fontSize(), coords.scale(), coords.color(), coords.showBackground(), coords.showShadow(), 1)
                    .rows(preview(lines, previewing, "XYZ / FPS"), 64);
        }
        ClockModule clock = module(modules, CLOCK, ClockModule.class);
        if (visible.test(CLOCK) && clock != null) {
            c.widget(CLOCK, clock.anchor(), 0, 0)
                    .paint(clock.fontSize(), clock.scale(), clock.color(), clock.showBackground(), clock.showShadow(), 1)
                    .rows(Collections.singletonList(clock.isEnabled() ? clock.line(millis) : clock.preview(millis)), 60);
        }
        CompassModule compass = module(modules, COMPASS, CompassModule.class);
        if (visible.test(COMPASS) && compass != null) compass(c, compass, game, source);

        ReachDisplayModule reach = module(modules, REACH_DISPLAY, ReachDisplayModule.class);
        if (visible.test(REACH_DISPLAY) && reach != null) {
            String line = reach.line(now);
            Widget widget = c.widget(REACH_DISPLAY, reach.anchor(), reach.offsetX(), reach.offsetY())
                    .paint(reach.fontSize(), reach.scale(), reach.currentColor(), reach.showBackground(), reach.showShadow(), 1);
            widget.opacity *= reach.opacity(now);
            widget.rows(Collections.singletonList(line.isEmpty() ? "Reach --" : line), 72);
        }
        DuelInfoModule duel = module(modules, DUEL_INFO, DuelInfoModule.class);
        if (visible.test(DUEL_INFO) && duel != null && (duel.staticMode() || duel.inDuel() || previewing)) {
            List<String> lines = new ArrayList<>(duel.lines());
            if (!lines.isEmpty() && duel.showTitle()) lines.set(0, OverlayRenderer.protectHeading(protect, lines.get(0)));
            c.widget(DUEL_INFO, duel.anchor(), duel.offsetX(), duel.offsetY())
                    .paint(duel.fontSize(), duel.scale(), duel.color(), duel.showBackground(), duel.showShadow(), duel.opacity())
                    .rows(preview(lines, previewing, "No duel"), 120);
        }
        if (visible.test(FRIENDS) && friends != null && (friends.showTab() || previewing)) {
            List<String> lines = new ArrayList<>();
            for (String name : friends.friends()) {
                if (lines.size() >= 8) break;
                lines.add(OverlayRenderer.protectText(protect, name));
            }
            c.widget(FRIENDS, Anchor.TOP_LEFT, 0, 0)
                    .paint(10, 1, friends.shouldHighlight() ? friends.color() : INK, true, true, 1)
                    .rows(preview(lines, previewing, "Friends: --"), 100);
        }
        ScoreboardModule board = module(modules, SCOREBOARD, ScoreboardModule.class);
        if (visible.test(SCOREBOARD) && board != null) {
            c.widget(SCOREBOARD, board.anchor(), board.offsetX(), board.offsetY())
                    .paint(board.fontSize(), board.scale(), board.textColor(), board.showBackground(), board.showShadow(), board.opacity())
                    .rows(preview(scoreboard.lines(), previewing, "Scoreboard"), 100);
        }
        TextGuiModule list = module(modules, ARRAYLIST, TextGuiModule.class);
        if (visible.test(ARRAYLIST) && list != null) arrayList(c, modules, list, millis, now);
        else if (!previewing) appeared.clear();
        PotionStatusModule potion = module(modules, POTIONS, PotionStatusModule.class);
        if (visible.test(POTIONS) && potion != null) {
            List<String> lines = preview(potion.lines(potions), previewing, I18n.get().tr(potion.nameKey()));
            List<Integer> colors = "POTION".equals(potion.colorMode())
                    ? potions.lineColors(potion.showDuration(), potion.showAmbient()) : Collections.emptyList();
            boolean rainbow = "RAINBOW".equals(potion.colorMode());
            c.widget(POTIONS, potion.anchor(), potion.offsetX(), potion.offsetY())
                    .paint(potion.fontSize(), potion.scale(), potion.color(), potion.showBackground(), potion.showShadow(), 1)
                    .rows(lines, 60, i -> rainbow ? OverlayRenderer.rainbowColor(millis, i)
                            : i < colors.size() ? colors.get(i) : potion.color(), "ICON".equals(potion.iconMode()));
        }
        ArmorStatusModule gear = module(modules, ARMOR, ArmorStatusModule.class);
        if (visible.test(ARMOR) && gear != null) {
            List<String> lines = preview(gear.lines(armor), previewing, I18n.get().tr(gear.nameKey()));
            List<ArmorStatusModel.Slot> slots = armor.equippedSlots();
            c.widget(ARMOR, gear.anchor(), gear.offsetX(), gear.offsetY())
                    .paint(gear.fontSize(), gear.scale(), gear.textColor(), gear.showBackground(), gear.showShadow(), 1)
                    .rows(lines, 60, i -> gear.useDurabilityColor() && i < slots.size()
                            ? armor.colorArgb(slots.get(i)) : gear.textColor(), false);
        }
        TargetIndicatorModule indicator = module(modules, TARGET_INFO, TargetIndicatorModule.class);
        if (visible.test(TARGET_INFO) && indicator != null) target(c, source, indicator, protect, now, previewing);

        if (c.editor == null) esp.run();
        RadarModule radar = module(modules, RADAR, RadarModule.class);
        if (visible.test(RADAR) && radar != null) radar(c, radar, source, friends, protect);
        KeystrokesModule strokes = module(modules, KEYSTROKES, KeystrokesModule.class);
        if (visible.test(KEYSTROKES) && strokes != null) keys(c, strokes, now);
        if (previewing) {
            for (HudWidgetRegistry.Widget meta : HudWidgetRegistry.all()) {
                if (c.drawn(meta.id)) continue;
                String label = I18n.get().tr("module." + HudVisibilityModel.moduleFor(meta.id) + ".name");
                c.widget(meta.id, meta.anchor, 0, 0).paint(10, 1, INK, true, true, 1)
                        .rows(Collections.singletonList(label), meta.defaultWidth);
            }
        }
    }

    private static <T> T module(ModuleManager modules, String id, Class<T> type) {
        String key = HudVisibilityModel.moduleFor(id);
        AacModule value = modules.get(key == null ? id : key);
        return type.isInstance(value) ? type.cast(value) : null;
    }

    private static List<String> preview(List<String> lines, boolean editor, String hint) {
        return editor && lines.isEmpty() ? Collections.singletonList(hint) : lines;
    }

    private void arrayList(HudCanvas c, ModuleManager modules, TextGuiModule list, long millis, long now) {
        List<TextGuiModel.ModuleView> views = new ArrayList<>();
        for (AacModule m : modules.enabled()) {
            if (!m.showInHud()) continue;
            views.add(new TextGuiModel.ModuleView(m.id(), I18n.get().tr(m.nameKey()),
                    I18n.get().tr(m.category().labelKey()), list.color()));
        }
        List<String> lines = new ArrayList<>();
        for (TextGuiModel.Entry entry : list.model().entries(views)) lines.add(entry.name);
        if (list.showCount()) lines.add(0, I18n.get().tr(list.nameKey()) + " (" + lines.size() + ")");
        if (list.compact() && !lines.isEmpty()) lines = Collections.singletonList(String.join("  ", lines));
        if (list.animate()) {
            appeared.keySet().retainAll(lines);
            for (String s : lines) appeared.putIfAbsent(s, now);
        } else appeared.clear();
        boolean rainbow = "RAINBOW".equals(list.colorMode());
        List<String> rows = preview(lines, c.editor != null, I18n.get().tr(list.nameKey()));
        c.widget(ARRAYLIST, list.anchor(), list.offsetX(), list.offsetY())
                .paint(list.fontSize(), list.scale(), list.color(), list.showBackground(), list.showShadow(), 1)
                .rows(rows, 68, i -> {
                    int color = rainbow ? OverlayRenderer.rainbowColor(millis, i) : list.color();
                    Long since = appeared.get(rows.get(i));
                    return since == null ? color : OverlayRenderer.applyOpacity(color, (now - since) / 160000000.0);
                }, false);
    }

    private void target(HudCanvas c, HudSource source, TargetIndicatorModule indicator, NameProtectModule protection, long now, boolean previewing) {
        boolean live = source != null && source.hasTarget();
        if (!live && !previewing) return;
        List<String> lines = new ArrayList<>();
        double ratio = 1;
        if (live) {
            double health = source.targetHealth();
            ratio = Math.max(0, Math.min(1, health / 20));
            String name = OverlayRenderer.protectText(protection, source.targetName());
            String heading = indicator.model().build(name, health, source.targetDistance(),
                    CompassModel.relativeYaw(source.cameraYaw(), (float) source.targetYaw())).line;
            if (!heading.isEmpty()) {
                lines.add(heading);
                TargetInfoModel.Snapshot snap = targetInfo.snapshot(now);
                if (snap.hits > 0) lines.add("Hits " + snap.hits + "   Combo " + snap.combo);
            }
        }
        int tint = indicator.resolvedColor(ratio);
        c.widget(TARGET_INFO, indicator.anchor(), indicator.offsetX(), indicator.offsetY())
                .paint(10, indicator.scale(), tint, indicator.showBackground(), indicator.showShadow(), 1)
                .rows(preview(lines, previewing, I18n.get().tr("hud.no_target")), 120,
                        i -> i == 0 ? tint : INK, false);
    }

    private void compass(HudCanvas c, CompassModule compass, GameApi game, HudSource source) {
        float yaw = 0;
        try {
            if (game != null && game.inWorld()) yaw = game.yaw();
        } catch (RuntimeException unavailable) {
            // Retain the heading preview when the world is being unloaded.
        }
        String heading = compass.header(yaw);
        if (heading.isEmpty()) heading = compass.showDegrees() ? CompassModel.header(yaw) : CompassModel.cardinal(yaw);
        Widget bar = c.widget(COMPASS, compass.anchor(), compass.offsetX(), compass.offsetY())
                .paint(compass.fontSize(), compass.scale(), compass.color(), compass.showBackground(),
                        compass.showShadow(), compass.opacity());
        if (!compass.isBar()) {
            bar.rows(Collections.singletonList(heading), 64);
            return;
        }
        float small = bar.font * 0.75f;
        int width = (int) Math.max(84, Math.ceil(Math.max(140 * compass.scale(),
                c.host.hudWidth("360", small) * 10 + 16)));
        boolean degrees = compass.showDegrees() && compass.showTicks();
        bar.place(width, (int) Math.ceil(bar.font + (degrees ? small + 3 : 0) + 15));
        bar.plate();
        int ink = bar.ink(bar.color);
        bar.label(heading, bar.aligned(6, width - 12, c.host.hudWidth(heading, bar.font)), 2, bar.font, ink);
        int base = bar.h - 4;
        float margin = Math.max(6, c.host.hudWidth("360", small) / 2 + 3);
        float span = width - 2 * margin;
        bar.stroke(margin, base, width - margin, base, ink);
        if (compass.showTicks()) {
            for (int angle = -180; angle <= 180; angle += 15) {
                float x = margin + (angle + 180) * span / 360;
                boolean major = angle % 45 == 0;
                bar.stroke(x, base, x, base - (major ? 6 : 3), ink);
                if (major && degrees) {
                    String n = Integer.toString(Math.floorMod(Math.round(yaw + angle), 360));
                    bar.label(n, x - c.host.hudWidth(n, small) / 2, base - 8 - small, small, ink);
                }
            }
        }
        if (compass.showMarkers() && source != null && source.hasTarget() && Double.isFinite(source.targetYaw())) {
            float targetYaw = (float) source.targetYaw();
            float marker = compass.isEnabled() ? compass.marker(yaw, targetYaw, span)[0]
                    : CompassModel.markerPosition(yaw, targetYaw, span)[0];
            bar.fill(margin + marker - 1, base - 7, 2, 9, 1, compass.markerColor());
        }
    }

    private void radar(HudCanvas c, RadarModule radar, HudSource source, FriendsModule friends, NameProtectModule protect) {
        int size = OverlayRenderer.radarSize(radar);
        Widget map = c.widget(RADAR, radar.anchor(), 0, 0)
                .paint(10, radar.scale(), ACCENT, radar.showBackground(), true, 1);
        map.place(size, size);
        float center = size / 2f;
        int accent = map.ink(ACCENT);
        int rim = OverlayRenderer.applyOpacity(accent, 0.65);
        if (radar.circle()) {
            float cx = map.x(center), cy = map.y(center), r = center * map.zoom;
            if (map.background) c.host.disc(cx, cy, r, true, map.faded(HudCanvas.PANEL));
            c.host.disc(cx, cy, r - 0.5f, false, map.faded(rim));
        } else {
            map.plate();
            map.stroke(0, 0, size, 0, rim);
            map.stroke(size, 0, size, size, rim);
            map.stroke(size, size, 0, size, rim);
            map.stroke(0, size, 0, 0, rim);
        }
        if (radar.showCrosshair()) {
            map.fill(center - 2, center - 0.5f, 4, 1, 0, accent);
            map.fill(center - 0.5f, center - 2, 1, 4, 0, accent);
        }
        if (source == null) return;
        try {
            List<EspTarget> targets = source.espTargets();
            if (targets == null) return;
            double px = source.eyeX(), py = source.eyeY(), pz = source.eyeZ();
            float yaw = source.cameraYaw();
            int dot = radar.dotSize();
            for (EspTarget t : targets) {
                if (t == null || t.self) continue;
                RadarModel.Blip blip = OverlayRenderer.radarBlip(radar, c.editor != null, t, px, py, pz, yaw);
                float[] pos = RadarModel.blipPosition(blip, center, center, center - 4);
                if (pos == null) continue;
                int color = OverlayRenderer.friendColor(friends, t, map.ink(t.player ? 0xFF6FCF97 : 0xFF8A93A8),
                        friends == null || friends.showRadar());
                if (radar.showTracers()) map.stroke(center, center, pos[0], pos[1], color);
                map.fill(pos[0] - dot / 2f, pos[1] - dot / 2f, dot, dot, dot / 2f, color);
                if (radar.showNames() && t.name != null && !t.name.isEmpty()) {
                    float font = Math.min(map.font, size / 3f);
                    String label = HudCanvas.fit(c.host, OverlayRenderer.protectText(protect, t.name), font, size - 6);
                    float width = c.host.hudWidth(label, font);
                    float x = Math.max(3, Math.min(pos[0] - map.align * width / 2, size - width - 3));
                    float y = Math.max(1, Math.min(size - font - 2, pos[1] + dot / 2f));
                    map.label(label, x, y, font, color);
                }
            }
        } catch (RuntimeException unavailable) {
            // Keep the static map if the bridge has no live entity snapshot.
        }
    }

    private void keys(HudCanvas c, KeystrokesModule module, long now) {
        Widget pad = c.widget(KEYSTROKES, module.anchor(), module.offsetX(), module.offsetY())
                .paint(10, module.scale(), module.color(), module.showBackground(), module.showShadow(), 1);
        int key = Math.max(8, (int) Math.round(module.keySize() * module.scale()));
        int gap = Math.max(1, (int) Math.round(2 * module.scale()));
        List<KeyBox> boxes = module.isEnabled() ? module.boxes(0, 0, key, gap) : module.previewBoxes(0, 0, key, gap);
        int height = 0;
        for (KeyBox b : boxes) height = Math.max(height, b.y + b.height);
        pad.place(3 * key + 2 * gap, height);
        int accent = pad.ink(module.color());
        for (KeyBox b : boxes) {
            KeystrokesModel.Key k = KeystrokesModel.Key.valueOf(b.label);
            boolean mouse = k == KeystrokesModel.Key.LMB || k == KeystrokesModel.Key.RMB;
            String label = b.label;
            if (mouse && module.showCps()) {
                String cps = Long.toString(Math.round(keys.cps(k, now)));
                label = module.cpsOnly() ? cps : label + " " + cps;
            }
            boolean down = keys.isDown(k);
            if (down) lastPress[k.ordinal()] = now;
            double strength = down ? 1 : 0;
            if (!down && module.animation() && lastPress[k.ordinal()] != 0) {
                strength = Math.max(0, 1 - (now - lastPress[k.ordinal()]) / 140000000.0);
            }
            int r = pad.style.get(Key.RADIUS, 3);
            if (module.outline()) {
                int rim = OverlayRenderer.applyOpacity(accent, 0.6);
                if (pad.background) pad.fill(b.x, b.y, b.width, b.height, r, rim);
                else {
                    pad.stroke(b.x, b.y, b.x + b.width, b.y, rim);
                    pad.stroke(b.x, b.y + b.height, b.x + b.width, b.y + b.height, rim);
                    pad.stroke(b.x, b.y, b.x, b.y + b.height, rim);
                    pad.stroke(b.x + b.width, b.y, b.x + b.width, b.y + b.height, rim);
                }
            }
            int inset = module.outline() ? 1 : 0;
            if (pad.background) {
                pad.fill(b.x + inset, b.y + inset, b.width - 2 * inset, b.height - 2 * inset,
                        Math.max(0, r - inset), 0xE0121620);
            }
            if (strength > 0) pad.fill(b.x, b.y, b.width, b.height, r, OverlayRenderer.applyOpacity(accent, strength));
            float size = Math.min(pad.font, b.height - 3);
            float length = c.host.hudWidth(label, size);
            if (length > b.width - 4) size *= (b.width - 4) / length;
            float left = pad.aligned(b.x + 2, b.width - 4, c.host.hudWidth(label, size));
            pad.label(label, left, b.y + (b.height - size) / 2, size, strength > 0.55 ? 0xFF121620 : pad.ink(INK));
        }
    }
}
