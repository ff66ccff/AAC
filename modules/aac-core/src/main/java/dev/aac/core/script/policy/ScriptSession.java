package dev.aac.core.script.policy;

import dev.aac.core.script.policy.AuditEvent.Outcome;

import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Thread-safe accounting for one session. Only ALLOWED reserves a call and the
 * declared output length. A trusted host must measure input, enforce the reserved
 * output bound and handle any running work. This model checks time only on entry.
 */
public final class ScriptSession {
    private final ScriptPolicy policy;
    private final LongSupplier nanoTime;
    private final long startNanos;
    private int callsUsed;
    private int outputUsed;
    private AuditEvent pending;

    public ScriptSession(ScriptPolicy policy) {
        this(policy, System::nanoTime);
    }

    ScriptSession(ScriptPolicy policy, LongSupplier nanoTime) {
        this.policy = Objects.requireNonNull(policy, "policy");
        this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
        this.startNanos = nanoTime.getAsLong();
    }

    /** At most one request can await review. Other direct grants may still consume quota. */
    public synchronized AuditEvent request(ScriptPermission permission, int inputLength, int outputLength) {
        return evaluate(permission, inputLength, outputLength, null);
    }

    /** Only the exact pending event can be reviewed, once, using its original bounds. */
    public synchronized AuditEvent review(ApprovalEvent approval) {
        AuditEvent request = approval.request();
        return evaluate(request.permission(), request.inputLength(), request.outputLength(), approval);
    }

    private AuditEvent evaluate(ScriptPermission permission, int inputLength, int outputLength,
                                ApprovalEvent approval) {
        long nanos = nanoTime.getAsLong() - startNanos;
        long elapsed = nanos < 0 ? Long.MAX_VALUE : TimeUnit.NANOSECONDS.toMillis(nanos);
        Outcome outcome = decide(permission, inputLength, outputLength, elapsed, approval);
        if (outcome == Outcome.ALLOWED) {
            callsUsed++;
            outputUsed += outputLength;
        }
        AuditEvent event = new AuditEvent(permission, inputLength, outputLength, outcome,
                elapsed, callsUsed, outputUsed, approval);
        if (outcome == Outcome.APPROVAL_REQUIRED) {
            pending = event;
        }
        return event;
    }

    private Outcome decide(ScriptPermission permission, int inputLength, int outputLength,
                           long elapsed, ApprovalEvent approval) {
        if (approval != null) {
            if (approval.request() != pending) {
                return Outcome.INVALID_APPROVAL;
            }
            pending = null;
            if (approval.decision() != ApprovalEvent.Decision.APPROVE) {
                return Outcome.APPROVAL_REJECTED;
            }
        }
        if (permission == null || inputLength < 0 || outputLength < 0) {
            return Outcome.INVALID_REQUEST;
        }
        ScriptPolicy.Rule rule = policy.ruleFor(permission);
        if (rule != ScriptPolicy.Rule.ALLOW && rule != ScriptPolicy.Rule.REQUIRE_APPROVAL) {
            return Outcome.DENIED;
        }
        ScriptLimits limits = policy.limits();
        if (elapsed >= limits.timeoutMillis()) {
            return Outcome.TIMED_OUT;
        }
        if (callsUsed >= limits.maxCalls()) {
            return Outcome.CALL_LIMIT;
        }
        if (inputLength > limits.maxInputLength()) {
            return Outcome.INPUT_LIMIT;
        }
        if (outputLength > limits.maxOutputLength() - outputUsed) {
            return Outcome.OUTPUT_LIMIT;
        }
        if (rule == ScriptPolicy.Rule.REQUIRE_APPROVAL && approval == null) {
            return pending == null ? Outcome.APPROVAL_REQUIRED : Outcome.APPROVAL_PENDING;
        }
        return Outcome.ALLOWED;
    }
}
