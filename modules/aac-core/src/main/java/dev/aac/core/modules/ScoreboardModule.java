package dev.aac.core.modules;

import dev.aac.core.hud.ScoreboardParser;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.modules.hud.ScoreboardModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.List;

/** Provides configurable scoreboard parsing for the HUD. */
public final class ScoreboardModule extends AacModule {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting mode;
    private final Setting stripColors;
    private final Setting scale;
    private final Setting opacity;
    private final Setting anchor;
    private final Setting offsetX;
    private final Setting offsetY;
    private final Setting showTitle;
    private final Setting maxLines;
    private final Setting background;
    private final Setting shadow;
    private final Setting textColor;
    private final Setting fontSize;
    private final Setting customTitle;

    public ScoreboardModule() {
        mode = add(Setting.mode("mode", 0, "NORMAL", "CLEAN", "CUSTOM"));
        stripColors = add(Setting.bool("strip_colors", false));
        scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
        opacity = add(Setting.number("opacity", 1.0, 0.1, 1.0, 0.05));
        anchor = add(Setting.mode("anchor", 2, ANCHORS));
        offsetX = add(Setting.number("offset_x", 0, -500, 500, 1));
        offsetY = add(Setting.number("offset_y", 0, -500, 500, 1));
        showTitle = add(Setting.bool("show_title", true));
        maxLines = add(Setting.number("max_lines", 15, 1, 15, 1));
        background = add(Setting.bool("background", true));
        shadow = add(Setting.bool("shadow", true));
        textColor = add(Setting.color("text_color", 0xFFFFFFFF));
        fontSize = add(Setting.number("font_size", 9, 8, 18, 1));
        customTitle = add(Setting.text("custom_title", "")
                .visibleWhen(() -> "CUSTOM".equals(mode.asModeName())));
    }

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "scoreboard";
    }

    /** Parses scoreboard lines when enabled, otherwise returning an empty model. */
    public ScoreboardModel parse(List<String> rawLines) {
        if (!isEnabled()) {
            return new ScoreboardModel();
        }
        ScoreboardModel model = ScoreboardParser.parse(rawLines, stripColors.asBool());
        String selectedMode = mode.asModeName();
        List<String> lines = new ArrayList<String>(model.lines());
        if ("CLEAN".equals(selectedMode) || "CUSTOM".equals(selectedMode)) {
            List<String> cleaned = new ArrayList<String>();
            for (String line : lines) {
                cleaned.add(cleanLine(line));
            }
            lines = cleaned;
        }
        if ("CUSTOM".equals(selectedMode)) {
            String title = customTitle.asText();
            if (title != null && !title.trim().isEmpty()) {
                if (lines.isEmpty()) {
                    lines.add(title);
                } else {
                    lines.set(0, title);
                }
            }
        }
        if (!showTitle.asBool() && !lines.isEmpty()) {
            lines.remove(0);
        }
        int limit = Math.max(1, Math.min(15, maxLines.asInt()));
        if (lines.size() > limit) {
            lines = new ArrayList<String>(lines.subList(0, limit));
        }
        ScoreboardModel result = new ScoreboardModel();
        result.setLines(lines);
        return result;
    }

    /** Returns the configured HUD scale factor. */
    public float scale() {
        return (float) scale.asNumber();
    }

    public double opacity() {
        return opacity.asNumber();
    }

    public HudLayout.Anchor anchor() {
        return HudLayout.Anchor.valueOf(anchor.asModeName());
    }

    public int offsetX() {
        return offsetX.asInt();
    }

    public int offsetY() {
        return offsetY.asInt();
    }

    public boolean showTitle() {
        return showTitle.asBool();
    }

    public int maxLines() {
        return maxLines.asInt();
    }

    public boolean showBackground() {
        return background.asBool();
    }

    public boolean showShadow() {
        return shadow.asBool();
    }

    public int textColor() {
        return textColor.asColor();
    }

    public int fontSize() {
        return fontSize.asInt();
    }

    public String customTitle() {
        return customTitle.asText();
    }

    private static String cleanLine(String line) {
        if (line == null) {
            return "";
        }
        if (ScoreboardParser.sideNumber(line) == null) {
            return line;
        }
        int colon = line.lastIndexOf(':');
        int end = colon;
        while (end > 0 && Character.isWhitespace(line.charAt(end - 1))) {
            end--;
        }
        return line.substring(0, end);
    }
}
