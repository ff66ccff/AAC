package dev.aac.core.script;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One command and its literal arguments in a safe script sequence. */
public final class ScriptCommand {
    public final String name;
    public final List<String> args;

    public ScriptCommand(String name, List<String> args) {
        if (name == null) {
            throw new IllegalArgumentException("command name is null");
        }
        this.name = name;
        this.args = Collections.unmodifiableList(
                new ArrayList<String>(args == null ? Collections.<String>emptyList() : args));
    }

    public String getName() {
        return name;
    }

    public List<String> getArgs() {
        return args;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ScriptCommand)) {
            return false;
        }
        ScriptCommand command = (ScriptCommand) other;
        return name.equals(command.name) && args.equals(command.args);
    }

    @Override
    public int hashCode() {
        return 31 * name.hashCode() + args.hashCode();
    }

    @Override
    public String toString() {
        return "ScriptCommand{" + name + ", args=" + args + "}";
    }
}
