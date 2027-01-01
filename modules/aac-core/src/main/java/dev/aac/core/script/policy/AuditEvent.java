package dev.aac.core.script.policy;

import java.util.Optional;

/** Immutable result of one policy check, with post-check counters and no script content. */
public final class AuditEvent {
    public enum Outcome {
        ALLOWED,
        DENIED,
        INVALID_REQUEST,
        APPROVAL_REQUIRED,
        APPROVAL_PENDING,
        APPROVAL_REJECTED,
        INVALID_APPROVAL,
        CALL_LIMIT,
        INPUT_LIMIT,
        OUTPUT_LIMIT,
        TIMED_OUT
    }

    private final ScriptPermission permission;
    private final int inputLength;
    private final int outputLength;
    private final Outcome outcome;
    private final long elapsedMillis;
    private final int callsUsed;
    private final int outputUsed;
    private final ApprovalEvent approval;

    AuditEvent(ScriptPermission permission, int inputLength, int outputLength, Outcome outcome,
               long elapsedMillis, int callsUsed, int outputUsed, ApprovalEvent approval) {
        this.permission = permission;
        this.inputLength = inputLength;
        this.outputLength = outputLength;
        this.outcome = outcome;
        this.elapsedMillis = elapsedMillis;
        this.callsUsed = callsUsed;
        this.outputUsed = outputUsed;
        this.approval = approval;
    }

    public boolean isAllowed() {
        return outcome == Outcome.ALLOWED;
    }

    public Outcome outcome() {
        return outcome;
    }

    /** Null only for a malformed request with no permission. */
    public ScriptPermission permission() {
        return permission;
    }

    public int inputLength() {
        return inputLength;
    }

    public int outputLength() {
        return outputLength;
    }

    public long elapsedMillis() {
        return elapsedMillis;
    }

    public int callsUsed() {
        return callsUsed;
    }

    public int outputUsed() {
        return outputUsed;
    }

    public Optional<ApprovalEvent> approval() {
        return Optional.ofNullable(approval);
    }
}
