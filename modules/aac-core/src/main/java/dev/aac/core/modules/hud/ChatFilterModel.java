package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Stores chat words and applies simple chat filtering rules. */
public final class ChatFilterModel {
    private boolean caseSensitive = false;
    private final List<String> words = new ArrayList<String>();
    private final List<String> wordsView = Collections.unmodifiableList(words);

    /** Replaces the configured words, trimming entries and ignoring blanks. */
    public void setWords(List<String> values) {
        words.clear();
        if (values == null) {
            return;
        }
        for (String value : values) {
            addWord(value);
        }
    }

    /** Returns an immutable view of the configured words. */
    public List<String> words() {
        return wordsView;
    }

    /** Adds a trimmed nonblank word unless it is already configured. */
    public void addWord(String word) {
        if (word == null) {
            return;
        }
        String trimmed = word.trim();
        if (!trimmed.isEmpty() && !words.contains(trimmed)) {
            words.add(trimmed);
        }
    }

    /** Returns whether the message contains at least one configured word. */
    public boolean matches(String message) {
        if (message == null) {
            return false;
        }
        return findWordAt(message, 0) >= 0 || containsAnyWord(message);
    }

    /** Replaces matching words with stars and returns an empty string for null input. */
    public String filter(String message) {
        if (message == null || words.isEmpty()) {
            return message == null ? "" : message;
        }

        StringBuilder result = new StringBuilder(message.length());
        int index = 0;
        while (index < message.length()) {
            int wordIndex = findWordAt(message, index);
            if (wordIndex < 0) {
                result.append(message.charAt(index));
                index++;
                continue;
            }

            String word = words.get(wordIndex);
            String matched = message.substring(index, index + word.length());
            if (!caseSensitive && !matched.equals(word)) {
                appendStars(result, matched.length());
            } else {
                result.append("***");
            }
            index += word.length();
        }
        return result.toString();
    }

    private boolean containsAnyWord(String message) {
        for (int index = 1; index < message.length(); index++) {
            if (findWordAt(message, index) >= 0) {
                return true;
            }
        }
        return false;
    }

    private int findWordAt(String message, int index) {
        for (int wordIndex = 0; wordIndex < words.size(); wordIndex++) {
            String word = words.get(wordIndex);
            if (message.length() - index >= word.length()
                    && message.regionMatches(!caseSensitive, index, word, 0, word.length())) {
                return wordIndex;
            }
        }
        return -1;
    }

    private static void appendStars(StringBuilder result, int count) {
        for (int index = 0; index < count; index++) {
            result.append('*');
        }
    }
}

