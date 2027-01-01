package dev.aac.core.script.policy;

/** Symbolic capabilities only. No permission provides an implementation. */
public enum ScriptPermission {
    READ_INPUT,
    READ_STATE,
    WRITE_STATE,
    EMIT_OUTPUT,
    FILE_READ,
    FILE_WRITE,
    NETWORK,
    EXECUTE_COMMAND,
    REFLECTION
}
