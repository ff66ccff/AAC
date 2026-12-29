package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Parses and normalizes text received from a scoreboard. */
public final class ScoreboardParserModel {
    private static final int MAX_LINES = 15;

    private ScoreboardParserModel() {
    }

    /** Removes formatting codes introduced by the section sign. */
    public static String stripColor(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(text.length());
        for (int index = 0; index < text.length(); index++) {
            char current = text.charAt(index);
            if (current == '\u00a7') {
                index++;
            } else {
                result.append(current);
            }
        }
        return result.toString();
    }

    /** Splits text into trimmed, nonempty, color-free lines, keeping at most fifteen. */
    public static List<String> parseLines(String rawScoreboardText) {
        List<String> lines = new ArrayList<String>();
        if (rawScoreboardText != null) {
            String[] split = rawScoreboardText.split("\\r?\\n");
            for (String rawLine : split) {
                String line = stripColor(rawLine).trim();
                if (!line.isEmpty()) {
                    lines.add(line);
                    if (lines.size() == MAX_LINES) {
                        break;
                    }
                }
            }
        }
        return Collections.unmodifiableList(lines);
    }

    /** Parses the integer after the final colon, or returns Integer.MIN_VALUE on failure. */
    public static int parseScore(String line) {
        if (line == null) {
            return Integer.MIN_VALUE;
        }
        int separator = line.lastIndexOf(':');
        if (separator < 0) {
            return Integer.MIN_VALUE;
        }
        String value = line.substring(separator + 1).trim();
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            return Integer.MIN_VALUE;
        }
    }

    /** Truncates text to at most maxChars characters without adding an ellipsis. */
    public static String trimToWidth(String text, int maxChars) {
        if (text == null || maxChars <= 0) {
            return "";
        }
        return text.length() <= maxChars ? text : text.substring(0, maxChars);
    }
}
