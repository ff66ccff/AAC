package dev.aac.core.command;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Parses prefixed chat command input into a label and arguments. */
public final class CommandParser {
    private CommandParser() {
    }

    /** Parsed command label and its arguments. */
    public static final class Parsed {
        public final String label;
        public final String[] args;

        public Parsed(String label, String[] args) {
            this.label = label == null ? "" : label;
            this.args = args == null ? new String[0] : args.clone();
        }

        /** Returns whether the parsed input has no command label. */
        public boolean isEmpty() {
            return label.isEmpty();
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Parsed)) {
                return false;
            }
            Parsed parsed = (Parsed) other;
            return label.equals(parsed.label) && Arrays.equals(args, parsed.args);
        }

        @Override
        public int hashCode() {
            return 31 * label.hashCode() + Arrays.hashCode(args);
        }

        @Override
        public String toString() {
            return "Parsed{" + label + ", args=" + Arrays.toString(args) + "}";
        }
    }

    /** Parses input using the given command prefix. */
    public static Parsed parse(String input, char prefix) {
        if (input == null) {
            return new Parsed("", new String[0]);
        }
        String value = trimWhitespace(input);
        if (value.isEmpty()) {
            return new Parsed("", new String[0]);
        }
        if (value.charAt(0) == prefix) {
            value = trimWhitespace(value.substring(1));
        }
        if (value.isEmpty()) {
            return new Parsed("", new String[0]);
        }

        List<String> parts = new ArrayList<String>();
        int tokenStart = -1;
        for (int i = 0; i < value.length(); i++) {
            if (Character.isWhitespace(value.charAt(i))) {
                if (tokenStart >= 0) {
                    parts.add(value.substring(tokenStart, i));
                    tokenStart = -1;
                }
            } else if (tokenStart < 0) {
                tokenStart = i;
            }
        }
        if (tokenStart >= 0) {
            parts.add(value.substring(tokenStart));
        }
        String[] tokens = parts.toArray(new String[parts.size()]);
        tokens[0] = tokens[0].toLowerCase(Locale.ROOT);
        if (tokens.length == 1) {
            return new Parsed(tokens[0], new String[0]);
        }
        return new Parsed(tokens[0], Arrays.copyOfRange(tokens, 1, tokens.length));
    }

    /** Parses input using a dot prefix. */
    public static Parsed parse(String input) {
        return parse(input, '.');
    }

    /** Returns whether input starts with the given prefix. */
    public static boolean hasPrefix(String input, char prefix) {
        return input != null && !input.isEmpty() && input.charAt(0) == prefix;
    }

    private static String trimWhitespace(String value) {
        int start = 0;
        int end = value.length();
        while (start < end && Character.isWhitespace(value.charAt(start))) {
            start++;
        }
        while (end > start && Character.isWhitespace(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(start, end);
    }
}
