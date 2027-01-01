package dev.aac.core.script.policy;

import java.util.EnumMap;

/**
 * Canonical ASCII policy format. Version 1 uses LF separators, no trailing LF,
 * four fixed decimal limits and one named rule per permission in declaration order.
 * Changes to this schema require a new version. Session state is never serialized.
 */
public final class ScriptPolicyCodec {
    private static final String HEADER = "script-policy/1";
    private static final int MAX_LENGTH = 1024;

    private ScriptPolicyCodec() {
    }

    public static String encode(ScriptPolicy policy) {
        ScriptLimits limits = policy.limits();
        StringBuilder text = new StringBuilder(HEADER);
        text.append("\nmaxCalls=").append(limits.maxCalls());
        text.append("\nmaxInputLength=").append(limits.maxInputLength());
        text.append("\ntimeoutMillis=").append(limits.timeoutMillis());
        text.append("\nmaxOutputLength=").append(limits.maxOutputLength());
        for (ScriptPermission permission : ScriptPermission.values()) {
            text.append('\n').append(permission.name()).append('=').append(policy.ruleFor(permission).name());
        }
        return text.toString();
    }

    /** Rejects malformed or incomplete policies as a whole, without echoing the input. */
    public static ScriptPolicy decode(String text) {
        if (text == null || text.length() > MAX_LENGTH) {
            throw invalid();
        }
        String[] lines = text.split("\n", -1);
        ScriptPermission[] permissions = ScriptPermission.values();
        if (lines.length != 5 + permissions.length || !HEADER.equals(lines[0])) {
            throw invalid();
        }
        ScriptLimits limits = new ScriptLimits(
                (int) number(lines[1], "maxCalls=", Integer.MAX_VALUE),
                (int) number(lines[2], "maxInputLength=", Integer.MAX_VALUE),
                number(lines[3], "timeoutMillis=", Long.MAX_VALUE),
                (int) number(lines[4], "maxOutputLength=", Integer.MAX_VALUE));
        EnumMap<ScriptPermission, ScriptPolicy.Rule> rules = new EnumMap<>(ScriptPermission.class);
        for (int i = 0; i < permissions.length; i++) {
            ScriptPermission permission = permissions[i];
            String value = field(lines[5 + i], permission.name() + "=");
            try {
                rules.put(permission, ScriptPolicy.Rule.valueOf(value));
            } catch (IllegalArgumentException ex) {
                throw invalid();
            }
        }
        return new ScriptPolicy(limits, rules);
    }

    private static long number(String line, String prefix, long max) {
        String value = field(line, prefix);
        if (!value.matches("0|[1-9][0-9]{0,18}")) {
            throw invalid();
        }
        try {
            long result = Long.parseLong(value);
            if (result > max) {
                throw invalid();
            }
            return result;
        } catch (NumberFormatException ex) {
            throw invalid();
        }
    }

    private static String field(String line, String prefix) {
        if (!line.startsWith(prefix)) {
            throw invalid();
        }
        return line.substring(prefix.length());
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Invalid script policy");
    }
}
