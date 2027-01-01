package dev.aac.core.script;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Immutable script or macro definition with no executable behavior. */
public final class ScriptDefinition {
    public final int version;
    public final String name;
    public final List<ScriptParameter> parameters;
    public final List<String> permissions;
    public final List<ScriptCommand> commands;

    public ScriptDefinition(int version, String name, List<ScriptParameter> parameters,
                            List<String> permissions, List<ScriptCommand> commands) {
        if (name == null) {
            throw new IllegalArgumentException("script name is null");
        }
        this.version = version;
        this.name = name;
        this.parameters = immutableCopy(parameters);
        this.permissions = immutableCopy(permissions);
        this.commands = immutableCopy(commands);
    }

    public int getVersion() {
        return version;
    }

    public String getName() {
        return name;
    }

    public List<ScriptParameter> getParameters() {
        return parameters;
    }

    public List<String> getPermissions() {
        return permissions;
    }

    public List<ScriptCommand> getCommands() {
        return commands;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ScriptDefinition)) {
            return false;
        }
        ScriptDefinition definition = (ScriptDefinition) other;
        return version == definition.version
                && name.equals(definition.name)
                && parameters.equals(definition.parameters)
                && permissions.equals(definition.permissions)
                && commands.equals(definition.commands);
    }

    @Override
    public int hashCode() {
        int result = version;
        result = 31 * result + name.hashCode();
        result = 31 * result + parameters.hashCode();
        result = 31 * result + permissions.hashCode();
        return 31 * result + commands.hashCode();
    }

    @Override
    public String toString() {
        return "ScriptDefinition{" + version + ", " + name + ", commands=" + commands.size() + "}";
    }

    private static <T> List<T> immutableCopy(List<T> values) {
        return Collections.unmodifiableList(new ArrayList<T>(
                values == null ? Collections.<T>emptyList() : values));
    }
}
