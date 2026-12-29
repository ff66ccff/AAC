package dev.aac.core.hud;

import dev.aac.core.modules.hud.ScoreboardModel;

import java.util.ArrayList;
import java.util.List;

/** Parses raw scoreboard lines into a display model. */
public final class ScoreboardParser {
    private static final int MAX_LINES = 15;

    private ScoreboardParser() {
    }

    /** Parses nonblank lines, keeping at most fifteen entries. */
    public static ScoreboardModel parse(List<String> rawLines, boolean stripColors) {
        ScoreboardModel model = new ScoreboardModel();
        if (rawLines == null) {
            return model;
        }

        List<String> lines = new ArrayList<String>();
        for (String rawLine : rawLines) {
            if (rawLine == null || rawLine.trim().length() == 0) {
                continue;
            }
            String line = stripFormatting(rawLine, stripColors);
            if (line.trim().length() == 0) {
                continue;
            }
            lines.add(line);
            if (lines.size() >= MAX_LINES) {
                break;
            }
        }
        model.setLines(lines);
        return model;
    }

    /** Returns the numeric suffix after the final colon, or null when absent. */
    public static String sideNumber(String line) {
        if (line == null) {
            return null;
        }
        int colon = line.lastIndexOf(':');
        if (colon < 0) {
            return null;
        }
        String suffix = line.substring(colon + 1).trim();
        if (suffix.length() == 0) {
            return null;
        }
        for (int index = 0; index < suffix.length(); index++) {
            if (suffix.charAt(index) < '0' || suffix.charAt(index) > '9') {
                return null;
            }
        }
        return suffix;
    }

    private static String stripFormatting(String line, boolean stripColors) {
        if (!stripColors) {
            return line;
        }
        StringBuilder result = new StringBuilder(line.length());
        for (int index = 0; index < line.length(); index++) {
            char current = line.charAt(index);
            if (current == '\u00a7' && index + 1 < line.length()) {
                index++;
            } else {
                result.append(current);
            }
        }
        return result.toString();
    }
}
