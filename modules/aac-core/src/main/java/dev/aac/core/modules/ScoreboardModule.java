package dev.aac.core.modules;

import dev.aac.core.hud.ScoreboardParser;
import dev.aac.core.modules.hud.ScoreboardModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.List;

/** Provides configurable scoreboard parsing for the HUD. */
public final class ScoreboardModule extends AacModule {
    public ScoreboardModule() {
        add(Setting.mode("mode", 0, "NORMAL", "CLEAN"));
        add(Setting.bool("strip_colors", false));
        add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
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
        ScoreboardModel model = ScoreboardParser.parse(rawLines, setting("strip_colors").asBool());
        if (!"CLEAN".equals(setting("mode").asModeName())) {
            return model;
        }
        List<String> cleaned = new ArrayList<String>();
        for (String line : model.lines()) {
            cleaned.add(cleanLine(line));
        }
        model.setLines(cleaned);
        return model;
    }

    /** Returns the configured HUD scale factor. */
    public float scale() {
        return (float) setting("scale").asNumber();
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
