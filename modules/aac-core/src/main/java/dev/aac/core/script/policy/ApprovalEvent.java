package dev.aac.core.script.policy;

import java.util.Objects;

/**
 * A trusted host's decision on a specific pending audit event. The host is
 * responsible for authenticating the reviewer and retaining the original operation.
 */
public final class ApprovalEvent {
    public enum Decision {
        APPROVE, REJECT
    }

    private final AuditEvent request;
    private final Decision decision;

    public ApprovalEvent(AuditEvent request, Decision decision) {
        if (request.outcome() != AuditEvent.Outcome.APPROVAL_REQUIRED) {
            throw new IllegalArgumentException("Expected an approval request");
        }
        this.request = request;
        this.decision = Objects.requireNonNull(decision, "decision");
    }

    public AuditEvent request() {
        return request;
    }

    public Decision decision() {
        return decision;
    }
}
