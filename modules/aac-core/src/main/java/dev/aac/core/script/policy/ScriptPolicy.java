package dev.aac.core.script.policy;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** An immutable allowlist. An omitted permission is an effective denial, also during merges. */
public final class ScriptPolicy {
    public enum Rule {
        DENY, REQUIRE_APPROVAL, ALLOW;

        private Rule intersect(Rule other) {
            if (this == DENY || other == DENY) {
                return DENY;
            }
            return this == ALLOW && other == ALLOW ? ALLOW : REQUIRE_APPROVAL;
        }
    }

    private final ScriptLimits limits;
    private final EnumMap<ScriptPermission, Rule> rules = new EnumMap<>(ScriptPermission.class);

    public ScriptPolicy(ScriptLimits limits, Map<ScriptPermission, Rule> rules) {
        this.limits = Objects.requireNonNull(limits, "limits");
        for (ScriptPermission permission : ScriptPermission.values()) {
            this.rules.put(permission, Rule.DENY);
        }
        for (Map.Entry<ScriptPermission, Rule> entry : rules.entrySet()) {
            this.rules.put(entry.getKey(), Objects.requireNonNull(entry.getValue(), "rule"));
        }
    }

    public static ScriptPolicy denyAll() {
        return new ScriptPolicy(new ScriptLimits(0, 0, 0, 0), Collections.emptyMap());
    }

    public ScriptLimits limits() {
        return limits;
    }

    public Rule ruleFor(ScriptPermission permission) {
        return rules.get(Objects.requireNonNull(permission, "permission"));
    }

    /** Intersects grants and quotas. Conflicts identify every differing effective rule. */
    public MergeResult merge(ScriptPolicy other) {
        EnumSet<ScriptPermission> conflicts = EnumSet.noneOf(ScriptPermission.class);
        EnumMap<ScriptPermission, Rule> merged = new EnumMap<>(ScriptPermission.class);
        for (ScriptPermission permission : ScriptPermission.values()) {
            Rule left = ruleFor(permission);
            Rule right = other.ruleFor(permission);
            if (left != right) {
                conflicts.add(permission);
            }
            merged.put(permission, left.intersect(right));
        }
        return new MergeResult(new ScriptPolicy(limits.intersect(other.limits), merged), conflicts);
    }

    public static final class MergeResult {
        private final ScriptPolicy policy;
        private final Set<ScriptPermission> conflicts;

        private MergeResult(ScriptPolicy policy, EnumSet<ScriptPermission> conflicts) {
            this.policy = policy;
            this.conflicts = Collections.unmodifiableSet(conflicts);
        }

        public ScriptPolicy policy() {
            return policy;
        }

        public Set<ScriptPermission> conflicts() {
            return conflicts;
        }
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof ScriptPolicy)) {
            return false;
        }
        ScriptPolicy other = (ScriptPolicy) obj;
        return limits.equals(other.limits) && rules.equals(other.rules);
    }

    @Override
    public int hashCode() {
        return Objects.hash(limits, rules);
    }
}
