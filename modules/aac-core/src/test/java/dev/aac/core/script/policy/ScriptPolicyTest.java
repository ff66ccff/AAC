package dev.aac.core.script.policy;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;

import static dev.aac.core.script.policy.ScriptPermission.EMIT_OUTPUT;
import static dev.aac.core.script.policy.ScriptPermission.NETWORK;
import static dev.aac.core.script.policy.ScriptPermission.READ_INPUT;
import static dev.aac.core.script.policy.ScriptPermission.WRITE_STATE;
import static dev.aac.core.script.policy.ScriptPolicy.Rule.ALLOW;
import static dev.aac.core.script.policy.ScriptPolicy.Rule.DENY;
import static dev.aac.core.script.policy.ScriptPolicy.Rule.REQUIRE_APPROVAL;
import static org.junit.jupiter.api.Assertions.*;

class ScriptPolicyTest {
    private static final ScriptLimits LIMITS = new ScriptLimits(3, 20, 1000, 8);

    @Test
    void emptyAndDefaultPoliciesDenyEveryPermission() {
        ScriptPolicy empty = new ScriptPolicy(LIMITS, Collections.emptyMap());
        ScriptPolicy closed = ScriptPolicy.denyAll();
        for (ScriptPermission permission : ScriptPermission.values()) {
            assertEquals(DENY, closed.ruleFor(permission));
            assertEquals(DENY, empty.ruleFor(permission));
        }
        assertEquals(new ScriptLimits(0, 0, 0, 0), closed.limits());
    }

    @Test
    void capturesRulesWithoutSharingMutableState() {
        Map<ScriptPermission, ScriptPolicy.Rule> rules = new EnumMap<>(ScriptPermission.class);
        rules.put(READ_INPUT, ALLOW);
        ScriptPolicy policy = new ScriptPolicy(LIMITS, rules);
        rules.clear();
        rules.put(NETWORK, ALLOW);
        assertEquals(ALLOW, policy.ruleFor(READ_INPUT));
        assertEquals(DENY, policy.ruleFor(NETWORK));
        assertEquals(policy, new ScriptPolicy(LIMITS, Collections.singletonMap(READ_INPUT, ALLOW)));
    }

    @Test
    void invalidLimitsAndMissingRulesFailAtConstruction() {
        assertThrows(IllegalArgumentException.class, () -> new ScriptLimits(-1, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new ScriptLimits(1, -1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new ScriptLimits(1, 1, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new ScriptLimits(1, 1, 1, -1));
        assertThrows(NullPointerException.class, () -> new ScriptPolicy(null, Collections.emptyMap()));
        assertThrows(NullPointerException.class, () -> new ScriptPolicy(LIMITS, null));
        assertThrows(NullPointerException.class,
                () -> new ScriptPolicy(LIMITS, Collections.singletonMap(null, ALLOW)));
        assertThrows(NullPointerException.class,
                () -> new ScriptPolicy(LIMITS, Collections.singletonMap(READ_INPUT, null)));
    }

    @Test
    void mergeIntersectsEveryQuotaAndReportsImplicitDenials() {
        Map<ScriptPermission, ScriptPolicy.Rule> a = new EnumMap<>(ScriptPermission.class);
        a.put(READ_INPUT, ALLOW);
        a.put(WRITE_STATE, REQUIRE_APPROVAL);
        a.put(EMIT_OUTPUT, ALLOW);
        ScriptPolicy left = new ScriptPolicy(LIMITS, a);
        Map<ScriptPermission, ScriptPolicy.Rule> b = new EnumMap<>(ScriptPermission.class);
        b.put(READ_INPUT, ALLOW);
        b.put(WRITE_STATE, ALLOW);
        b.put(NETWORK, REQUIRE_APPROVAL);
        ScriptPolicy right = new ScriptPolicy(new ScriptLimits(5, 10, 500, 12), b);

        ScriptPolicy.MergeResult result = left.merge(right);
        assertEquals(new ScriptLimits(3, 10, 500, 8), result.policy().limits());
        assertEquals(ALLOW, result.policy().ruleFor(READ_INPUT));
        assertEquals(REQUIRE_APPROVAL, result.policy().ruleFor(WRITE_STATE));
        assertEquals(DENY, result.policy().ruleFor(EMIT_OUTPUT));
        assertEquals(DENY, result.policy().ruleFor(NETWORK));
        assertEquals(EnumSet.of(WRITE_STATE, EMIT_OUTPUT, NETWORK), result.conflicts());
        assertThrows(UnsupportedOperationException.class, () -> result.conflicts().clear());
        assertEquals(result.policy(), right.merge(left).policy());
        assertEquals(result.conflicts(), right.merge(left).conflicts());
        assertEquals(left, left.merge(left).policy());
        assertTrue(left.merge(left).conflicts().isEmpty());
        assertEquals(ScriptPolicy.denyAll(), left.merge(ScriptPolicy.denyAll()).policy());
    }

    @Test
    void mergedPolicyStillRestrictsRequestsAfterSerialization() {
        Map<ScriptPermission, ScriptPolicy.Rule> requested = new EnumMap<>(ScriptPermission.class);
        requested.put(WRITE_STATE, ALLOW);
        requested.put(NETWORK, ALLOW);
        ScriptPolicy local = new ScriptPolicy(LIMITS, requested);
        ScriptPolicy ceiling = new ScriptPolicy(new ScriptLimits(1, 30, 5000, 1),
                Collections.singletonMap(WRITE_STATE, REQUIRE_APPROVAL));
        String encoded = ScriptPolicyCodec.encode(local.merge(ceiling).policy());
        ScriptSession session = new ScriptSession(ScriptPolicyCodec.decode(encoded), () -> 0L);

        assertEquals(AuditEvent.Outcome.DENIED, session.request(NETWORK, 0, 0).outcome());
        assertEquals(AuditEvent.Outcome.INPUT_LIMIT, session.request(WRITE_STATE, 21, 1).outcome());
        assertEquals(AuditEvent.Outcome.OUTPUT_LIMIT, session.request(WRITE_STATE, 20, 2).outcome());
        AuditEvent request = session.request(WRITE_STATE, 20, 1);
        assertEquals(AuditEvent.Outcome.APPROVAL_REQUIRED, request.outcome());
        assertTrue(session.review(new ApprovalEvent(request, ApprovalEvent.Decision.APPROVE)).isAllowed());
        assertEquals(AuditEvent.Outcome.CALL_LIMIT, session.request(WRITE_STATE, 0, 0).outcome());
    }

    @Test
    void everyRulePairUsesTheStricterDecision() {
        ScriptPolicy.Rule[] ordered = { DENY, REQUIRE_APPROVAL, ALLOW };
        for (int i = 0; i < ordered.length; i++) {
            for (int j = 0; j < ordered.length; j++) {
                ScriptPolicy left = new ScriptPolicy(LIMITS, Collections.singletonMap(READ_INPUT, ordered[i]));
                ScriptPolicy right = new ScriptPolicy(LIMITS, Collections.singletonMap(READ_INPUT, ordered[j]));
                ScriptPolicy.MergeResult merged = left.merge(right);
                assertEquals(ordered[Math.min(i, j)], merged.policy().ruleFor(READ_INPUT));
                assertEquals(i != j, merged.conflicts().contains(READ_INPUT));
            }
        }
    }
}
