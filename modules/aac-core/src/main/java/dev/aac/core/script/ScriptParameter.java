package dev.aac.core.script;

/** A named parameter declared by a script or macro definition. */
public final class ScriptParameter {
    public final String name;

    public ScriptParameter(String name) {
        if (name == null) {
            throw new IllegalArgumentException("parameter name is null");
        }
        this.name = name;
    }

    public String getName() {
        return name;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ScriptParameter)) {
            return false;
        }
        return name.equals(((ScriptParameter) other).name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public String toString() {
        return "ScriptParameter{" + name + "}";
    }
}
