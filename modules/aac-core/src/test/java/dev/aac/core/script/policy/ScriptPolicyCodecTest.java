package dev.aac.core.script.policy;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.EnumMap;

import static org.junit.jupiter.api.Assertions.*;

class ScriptPolicyCodecTest {
    private static final String V1 = "script-policy/1\nmaxCalls=2\nmaxInputLength=10\n"
            + "timeoutMillis=500\nmaxOutputLength=8\nREAD_INPUT=ALLOW\nREAD_STATE=DENY\n"
            + "WRITE_STATE=REQUIRE_APPROVAL\nEMIT_OUTPUT=DENY\nFILE_READ=DENY\nFILE_WRITE=DENY\n"
            + "NETWORK=DENY\nEXECUTE_COMMAND=DENY\nREFLECTION=DENY";

    @Test
    void versionOneHasStableNamesAndExplicitDefaults() {
        EnumMap<ScriptPermission, ScriptPolicy.Rule> rules = new EnumMap<>(ScriptPermission.class);
        rules.put(ScriptPermission.READ_INPUT, ScriptPolicy.Rule.ALLOW);
        rules.put(ScriptPermission.WRITE_STATE, ScriptPolicy.Rule.REQUIRE_APPROVAL);
        ScriptPolicy policy = new ScriptPolicy(new ScriptLimits(2, 10, 500, 8), rules);
        assertEquals(V1, ScriptPolicyCodec.encode(policy));
        assertEquals(policy, ScriptPolicyCodec.decode(V1));
        assertEquals(policy.hashCode(), ScriptPolicyCodec.decode(V1).hashCode());
    }

    @Test
    void roundTripsZeroAndMaximumLimits() {
        ScriptLimits max = new ScriptLimits(Integer.MAX_VALUE, Integer.MAX_VALUE,
                Long.MAX_VALUE, Integer.MAX_VALUE);
        assertRoundTrip(new ScriptPolicy(max, Collections.emptyMap()));
        assertRoundTrip(ScriptPolicy.denyAll());
    }

    @Test
    void rejectsUnknownDuplicateIncompleteOrExtendedSchemas() {
        invalid(null);
        invalid("");
        invalid(V1.replace("policy/1", "policy/2"));
        invalid(V1.replace("maxCalls", "calls"));
        invalid(V1.replace("maxInputLength", "maxCalls"));
        invalid(V1.replace("READ_STATE", "READ_INPUT"));
        invalid(V1.replace("NETWORK", "UNKNOWN"));
        invalid(V1.replace("ALLOW", "PERMIT"));
        invalid(V1.replace("ALLOW", "allow"));
        invalid(V1.replace("=ALLOW", "="));
        invalid(V1.replace("\nREFLECTION=DENY", ""));
        invalid(V1 + "\nNETWORK=ALLOW");
        invalid(V1 + "\n");
        invalid(V1.replace("\n", "\r\n"));
        invalid(String.join("", Collections.nCopies(1025, "x")));
    }

    @Test
    void rejectsMalformedAndOverflowingLimits() {
        for (String value : new String[]{"", " ", "1 ", "+2", "-1", "01", "2.0", "\u0662",
                "2147483648", "9223372036854775808", "10000000000000000000"}) {
            invalid(V1.replace("maxCalls=2", "maxCalls=" + value));
        }
        invalid(V1.replace("maxInputLength=10", "maxInputLength=2147483648"));
        invalid(V1.replace("timeoutMillis=500", "timeoutMillis=9223372036854775808"));
        invalid(V1.replace("maxOutputLength=8", "maxOutputLength=-8"));
    }

    private static void invalid(String encoded) {
        assertThrows(IllegalArgumentException.class, () -> ScriptPolicyCodec.decode(encoded));
    }

    private static void assertRoundTrip(ScriptPolicy policy) {
        assertEquals(policy, ScriptPolicyCodec.decode(ScriptPolicyCodec.encode(policy)));
    }
}
