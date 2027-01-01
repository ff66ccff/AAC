package dev.aac.core.modules;

import dev.aac.core.hud.WatermarkModel;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Configures and builds the client watermark lines. */
public final class WatermarkModule extends AacModule {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting mode = add(Setting.mode("mode", 0, "FULL", "MINIMAL"));
    private final Setting showFps = add(Setting.bool("show_fps", true));
    private final Setting showPing = add(Setting.bool("show_ping", true));
    private final Setting showTime = add(Setting.bool("show_time", true));
    private final Setting name = add(Setting.text("name", "AAC"));
    private final Setting version = add(Setting.text("version", ""));
    private final Setting showVersion = add(Setting.bool("show_version", false));
    private final Setting layout = add(Setting.mode("layout", 0, "STACKED", "SINGLE_LINE"));
    private final Setting separator = add(Setting.text("separator", " | ")
            .visibleWhen(() -> "SINGLE_LINE".equals(layout.asModeName())));
    private final Setting color = add(Setting.color("color", 0xFF7C8CFF));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting shadow = add(Setting.bool("shadow", true));
    private final Setting opacity = add(Setting.number("opacity", 1.0, 0.1, 1.0, 0.05));
    private final Setting anchor = add(Setting.mode("anchor", 0, ANCHORS));
    private final WatermarkModel model = new WatermarkModel();

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "watermark";
    }

    /** Returns the watermark lines for the current settings when enabled. */
    public List<String> lines(int fps, int ping, long epochMillis, String timeZoneId) {
        if (!isEnabled()) {
            return Collections.emptyList();
        }
        return preview(fps, ping, epochMillis, timeZoneId);
    }

    public List<String> preview(int fps, int ping, long epochMillis, String timeZoneId) {
        String clientName = name.asText();
        List<String> lines;
        if ("MINIMAL".equals(mode.asModeName())) {
            lines = new ArrayList<String>(1);
            lines.add(clientName == null || clientName.trim().isEmpty() ? "AAC" : clientName);
        } else {
            model.setShowFps(showFps.asBool());
            model.setShowPing(showPing.asBool());
            model.setShowTime(showTime.asBool());
            lines = new ArrayList<String>(model.lines(clientName, fps, ping, epochMillis, timeZoneId));
        }
        if (showVersion.asBool() && !lines.isEmpty()) {
            String ver = version.asText();
            if (ver != null && !ver.trim().isEmpty()) {
                lines.set(0, lines.get(0) + " " + ver.trim());
            }
        }
        if ("SINGLE_LINE".equals(layout.asModeName()) && lines.size() > 1) {
            String sep = separator.asText();
            StringBuilder joined = new StringBuilder();
            for (int i = 0; i < lines.size(); i++) {
                if (i > 0) {
                    joined.append(sep == null ? " " : sep);
                }
                joined.append(lines.get(i));
            }
            return Collections.singletonList(joined.toString());
        }
        return Collections.unmodifiableList(lines);
    }

    public String clientName() {
        return name.asText();
    }

    public String version() {
        return version.asText();
    }

    public boolean showVersion() {
        return showVersion.asBool();
    }

    public boolean singleLine() {
        return "SINGLE_LINE".equals(layout.asModeName());
    }

    public String separator() {
        return separator.asText();
    }

    public int color() {
        return color.asColor();
    }

    public boolean showBackground() {
        return background.asBool();
    }

    public boolean showShadow() {
        return shadow.asBool();
    }

    public double opacity() {
        return opacity.asNumber();
    }

    public HudLayout.Anchor anchor() {
        return HudLayout.Anchor.valueOf(anchor.asModeName());
    }
}
