package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Splits chat text into lines while keeping words together when possible. */
public final class ChatMessageSplitModel {
    public static final int MAX_LENGTH = 256;

    private ChatMessageSplitModel() {
    }

    /** Splits a message using the default maximum line length. */
    public static List<String> split(String message) {
        return split(message, MAX_LENGTH);
    }

    /** Splits a message into the fewest greedily wrapped lines of the given length. */
    public static List<String> split(String message, int maxLength) {
        if (message == null || message.trim().isEmpty() || maxLength <= 0) {
            return Collections.emptyList();
        }

        List<String> words = words(message);
        if (words.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> lines = new ArrayList<String>();
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            if (word.length() > maxLength) {
                if (current.length() > 0) {
                    lines.add(current.toString());
                    current.setLength(0);
                }
                appendLongWord(lines, current, word, maxLength);
                continue;
            }

            if (current.length() == 0) {
                current.append(word);
            } else if (current.length() + 1 + word.length() <= maxLength) {
                current.append(' ').append(word);
            } else {
                lines.add(current.toString());
                current.setLength(0);
                current.append(word);
            }
        }

        if (current.length() > 0) {
            lines.add(current.toString());
        }
        return lines;
    }

    /** Returns the number of lines produced for the given message. */
    public static int partCount(String message, int maxLength) {
        return split(message, maxLength).size();
    }

    private static void appendLongWord(List<String> lines, StringBuilder current,
                                       String word, int maxLength) {
        int start = 0;
        while (word.length() - start > maxLength) {
            lines.add(word.substring(start, start + maxLength));
            start += maxLength;
        }
        if (start < word.length()) {
            current.append(word.substring(start));
        }
    }

    private static List<String> words(String message) {
        List<String> result = new ArrayList<String>();
        int start = -1;
        for (int i = 0; i < message.length(); i++) {
            if (Character.isWhitespace(message.charAt(i))) {
                if (start >= 0) {
                    result.add(message.substring(start, i));
                    start = -1;
                }
            } else if (start < 0) {
                start = i;
            }
        }
        if (start >= 0) {
            result.add(message.substring(start));
        }
        return result;
    }
}
