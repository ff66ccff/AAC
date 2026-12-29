package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Stateless helpers for normalizing tab-list text and player names. */
public final class TabListModel {
    private TabListModel() {
    }

    /** Removes each section sign and the format character that follows it. */
    public static String stripColor(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00a7') {
                if (i + 1 < text.length()) {
                    i++;
                }
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }

    /** Splits tab-list text into non-empty, trimmed, color-free lines. */
    public static List<String> players(String headerAndFooterAndNames, int maxCount) {
        if (headerAndFooterAndNames == null || maxCount <= 0) {
            return Collections.emptyList();
        }
        String[] lines = headerAndFooterAndNames.split("\\n", -1);
        List<String> result = new ArrayList<String>();
        for (String line : lines) {
            String player = stripColor(line).trim();
            if (player.isEmpty()) {
                continue;
            }
            result.add(player);
            if (result.size() == maxCount) {
                break;
            }
        }
        return Collections.unmodifiableList(result);
    }

    /** Normalizes footer text by removing colors and collapsing whitespace. */
    public static String cleanFooter(String footer) {
        return stripColor(footer).trim().replaceAll("\\s+", " ");
    }

    /** Counts non-empty distinct names without considering case. */
    public static int countPlayers(String... rawNames) {
        if (rawNames == null) {
            return 0;
        }
        Set<String> names = new HashSet<String>();
        for (String rawName : rawNames) {
            if (rawName == null) {
                continue;
            }
            String name = stripColor(rawName).trim();
            if (!name.isEmpty()) {
                names.add(name.toLowerCase(Locale.ROOT));
            }
        }
        return names.size();
    }
}
