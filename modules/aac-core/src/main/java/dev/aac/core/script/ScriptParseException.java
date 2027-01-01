package dev.aac.core.script;

/** Reports a safe script document parsing or validation failure. */
public final class ScriptParseException extends IllegalArgumentException {
    /** Stable categories for callers that need to handle a failure programmatically. */
    public enum Code {
        EMPTY_INPUT,
        INPUT_TOO_LONG,
        SYNTAX_ERROR,
        DUPLICATE_KEY,
        NESTING_TOO_DEEP,
        ROOT_NOT_OBJECT,
        UNKNOWN_FIELD,
        MISSING_FIELD,
        INVALID_TYPE,
        INCOMPATIBLE_VERSION,
        INVALID_NAME,
        INVALID_PARAMETER,
        INVALID_COMMAND,
        INVALID_ARGUMENT,
        INVALID_PERMISSION,
        TOO_MANY_PARAMETERS,
        TOO_MANY_PERMISSIONS,
        TOO_MANY_COMMANDS,
        TOO_MANY_ARGUMENTS,
        TOO_LONG,
        DUPLICATE_PARAMETER,
        DUPLICATE_PERMISSION
    }

    public final Code code;
    public final int position;
    public final int line;
    public final int column;
    public final String path;

    ScriptParseException(Code code, String path, int position, String source, String detail) {
        super(message(code, path, position, source, detail));
        this.code = code;
        this.path = path == null ? "$" : path;
        this.position = clamp(position, source == null ? 0 : source.length());
        int lineValue = 1;
        int columnValue = 1;
        if (source != null) {
            int end = this.position;
            for (int i = 0; i < end; i++) {
                if (source.charAt(i) == '\n') {
                    lineValue++;
                    columnValue = 1;
                } else {
                    columnValue++;
                }
            }
        }
        this.line = lineValue;
        this.column = columnValue;
    }

    public Code getCode() {
        return code;
    }

    public int getPosition() {
        return position;
    }

    public int getLine() {
        return line;
    }

    public int getColumn() {
        return column;
    }

    public String getPath() {
        return path;
    }

    private static String message(Code code, String path, int position,
                                  String source, String detail) {
        String safePath = path == null ? "$" : path;
        int safePosition = clamp(position, source == null ? 0 : source.length());
        String safeDetail = detail == null || detail.isEmpty() ? code.name().toLowerCase() : detail;
        return safeDetail + " at " + safePath + " (position " + safePosition + ")";
    }

    private static int clamp(int value, int length) {
        if (value < 0) {
            return 0;
        }
        return value > length ? length : value;
    }
}
