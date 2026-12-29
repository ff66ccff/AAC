package dev.aac.core.command;

import java.util.ArrayList;
import java.util.List;

/** Provides command-name suggestions for chat input. */
public final class CommandSuggestionModel {
    private static final int MAX_SUGGESTIONS = 8;

    private final CommandRegistry registry;

    /** Creates a suggestion model backed by the given command registry. */
    public CommandSuggestionModel(CommandRegistry registry) {
        if (registry == null) {
            throw new IllegalArgumentException("Command registry must not be null");
        }
        this.registry = registry;
    }

    /** Returns matching command labels with a dot prefix. */
    public List<String> suggest(String input) {
        List<String> result = new ArrayList<String>();
        if (input == null || input.trim().isEmpty() || containsWhitespace(input)) {
            return result;
        }
        String prefix = input.trim();
        if (prefix.charAt(0) == '.') {
            prefix = prefix.substring(1);
        }
        List<String> matches = registry.suggestions(prefix);
        int count = Math.min(matches.size(), MAX_SUGGESTIONS);
        for (int i = 0; i < count; i++) {
            result.add("." + matches.get(i));
        }
        return result;
    }

    /** Returns whether the input exactly names its single matching command. */
    public boolean isComplete(String input) {
        List<String> matches = suggest(input);
        if (matches.size() != 1) {
            return false;
        }
        String token = input.trim();
        if (token.charAt(0) == '.') {
            token = token.substring(1);
        }
        return token.equalsIgnoreCase(matches.get(0).substring(1));
    }

    /** Applies the sole matching suggestion, or returns the original input. */
    public String apply(String input) {
        if (input == null) {
            return "";
        }
        List<String> matches = suggest(input);
        if (matches.size() == 1) {
            return matches.get(0) + " ";
        }
        return input;
    }

    /** Returns the longest prefix shared by all values. */
    public String commonPrefix(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        String prefix = values.get(0);
        if (prefix == null) {
            return "";
        }
        for (int i = 1; i < values.size() && !prefix.isEmpty(); i++) {
            String value = values.get(i);
            if (value == null) {
                return "";
            }
            int length = Math.min(prefix.length(), value.length());
            int shared = 0;
            while (shared < length && prefix.charAt(shared) == value.charAt(shared)) {
                shared++;
            }
            prefix = prefix.substring(0, shared);
        }
        return prefix;
    }

    private static boolean containsWhitespace(String input) {
        for (int i = 0; i < input.length(); i++) {
            if (Character.isWhitespace(input.charAt(i))) {
                return true;
            }
        }
        return false;
    }
}
