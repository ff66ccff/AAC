package dev.aac.core.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** Stores commands and dispatches parsed chat input. */
public final class CommandRegistry {
    /** A command with a canonical name, aliases, and an execution handler. */
    public interface Command {
        String name();

        List<String> aliases();

        /** Returns feedback text, or null when no feedback is needed. */
        String execute(String[] args);
    }

    private final Map<String, Command> byLabel = new LinkedHashMap<String, Command>();
    private final List<String> names = new ArrayList<String>();

    /** Registers a command and all of its aliases. */
    public void register(Command command) {
        if (command == null) {
            throw new IllegalArgumentException("Command must not be null");
        }
        String name = normalizeRequired(command.name());
        List<String> aliases = command.aliases();
        List<String> labels = new ArrayList<String>();
        labels.add(name);
        if (aliases != null) {
            for (String alias : aliases) {
                labels.add(normalizeRequired(alias));
            }
        }
        Map<String, Boolean> seen = new LinkedHashMap<String, Boolean>();
        for (String label : labels) {
            if (byLabel.containsKey(label) || seen.containsKey(label)) {
                throw new IllegalArgumentException("Duplicate command label '" + label + "'");
            }
            seen.put(label, Boolean.TRUE);
        }
        for (String label : labels) {
            byLabel.put(label, command);
        }
        names.add(name);
    }

    /** Registers a command from a name, aliases, and handler. */
    public void register(final String name, final String[] aliases,
                         final Function<String[], String> handler) {
        if (handler == null) {
            throw new IllegalArgumentException("Command handler must not be null");
        }
        final List<String> aliasList = new ArrayList<String>();
        if (aliases != null) {
            Collections.addAll(aliasList, aliases);
        }
        register(new Command() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public List<String> aliases() {
                return aliasList;
            }

            @Override
            public String execute(String[] args) {
                return handler.apply(args);
            }
        });
    }

    /** Finds a command by canonical name or alias, ignoring case. */
    public Command find(String label) {
        return label == null ? null : byLabel.get(label.toLowerCase(Locale.ROOT));
    }

    /** Returns canonical command names in registration order. */
    public List<String> names() {
        return Collections.unmodifiableList(names);
    }

    /** Returns canonical names beginning with the given prefix, sorted alphabetically. */
    public List<String> suggestions(String prefix) {
        String normalized = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<String>();
        for (String name : names) {
            if (name.startsWith(normalized)) {
                matches.add(name);
            }
        }
        Collections.sort(matches, new Comparator<String>() {
            @Override
            public int compare(String left, String right) {
                return left.compareTo(right);
            }
        });
        return Collections.unmodifiableList(matches);
    }

    /** Parses and dispatches a command input, returning feedback or null. */
    public String dispatch(String input, char prefix) {
        CommandParser.Parsed parsed = CommandParser.parse(input, prefix);
        if (parsed.isEmpty()) {
            return null;
        }
        Command command = find(parsed.label);
        if (command == null) {
            return "Unknown command: " + parsed.label;
        }
        try {
            return command.execute(parsed.args.clone());
        } catch (RuntimeException exception) {
            return "Command failed: " + parsed.label;
        }
    }

    private static String normalizeRequired(String label) {
        if (label == null || label.isEmpty()) {
            throw new IllegalArgumentException("Command name and aliases must not be empty");
        }
        return label.toLowerCase(Locale.ROOT);
    }
}
