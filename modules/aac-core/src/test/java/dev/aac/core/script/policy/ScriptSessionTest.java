package dev.aac.core.script.policy;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static dev.aac.core.script.policy.ApprovalEvent.Decision.APPROVE;
import static dev.aac.core.script.policy.ApprovalEvent.Decision.REJECT;
import static dev.aac.core.script.policy.AuditEvent.Outcome.*;
import static dev.aac.core.script.policy.ScriptPermission.*;
import static org.junit.jupiter.api.Assertions.*;

class ScriptSessionTest {
    private final AtomicLong clock = new AtomicLong(123456789L);

    private ScriptSession session(int calls, int input, long millis, int output) {
        EnumMap<ScriptPermission, ScriptPolicy.Rule> rules = new EnumMap<>(ScriptPermission.class);
        rules.put(READ_INPUT, ScriptPolicy.Rule.ALLOW);
        rules.put(WRITE_STATE, ScriptPolicy.Rule.REQUIRE_APPROVAL);
        rules.put(FILE_WRITE, ScriptPolicy.Rule.DENY);
        ScriptLimits limits = new ScriptLimits(calls, input, millis, output);
        return new ScriptSession(new ScriptPolicy(limits, rules), clock::get);
    }

    @Test
    void defaultAndMissingPermissionsDenyWithoutConsumingQuota() {
        ScriptSession closed = new ScriptSession(ScriptPolicy.denyAll());
        for (ScriptPermission permission : ScriptPermission.values()) {
            assertEquals(DENIED, closed.request(permission, 0, 0).outcome());
        }
        ScriptSession session = session(1, 2, 10, 1);
        for (ScriptPermission permission : new ScriptPermission[]{FILE_WRITE, NETWORK, EXECUTE_COMMAND, REFLECTION}) {
            AuditEvent event = session.request(permission, 1, 1);
            assertEquals(DENIED, event.outcome());
            assertFalse(event.isAllowed());
            assertEquals(0, event.callsUsed());
            assertEquals(0, event.outputUsed());
            assertThrows(IllegalArgumentException.class, () -> new ApprovalEvent(event, APPROVE));
        }
        assertTrue(session.request(READ_INPUT, 2, 1).isAllowed());
    }

    @Test
    void invalidMeasurementsCannotCreateCredit() {
        ScriptSession session = session(1, 2, 10, 1);
        assertEquals(INVALID_REQUEST, session.request(null, 0, 0).outcome());
        assertEquals(INVALID_REQUEST, session.request(READ_INPUT, -1, 0).outcome());
        assertEquals(INVALID_REQUEST, session.request(READ_INPUT, 0, Integer.MIN_VALUE).outcome());
        assertEquals(OUTPUT_LIMIT, session.request(READ_INPUT, 0, 2).outcome());
        assertTrue(session.request(READ_INPUT, 2, 1).isAllowed());
    }

    @Test
    void checksInputPerCallAndReservesCumulativeOutputAtomically() {
        ScriptSession session = session(2, 4, 10, 5);
        assertEquals(INPUT_LIMIT, session.request(READ_INPUT, 5, 1).outcome());
        AuditEvent first = session.request(READ_INPUT, 4, 3);
        assertTrue(first.isAllowed());
        assertFalse(first.approval().isPresent());
        AuditEvent over = session.request(READ_INPUT, 4, 3);
        assertEquals(OUTPUT_LIMIT, over.outcome());
        assertEquals(1, over.callsUsed());
        assertEquals(3, over.outputUsed());
        AuditEvent last = session.request(READ_INPUT, 4, 2);
        assertEquals(ALLOWED, last.outcome());
        assertEquals(2, last.callsUsed());
        assertEquals(5, last.outputUsed());
        assertEquals(CALL_LIMIT, session.request(READ_INPUT, 0, 0).outcome());
        assertEquals(1, first.callsUsed());
        assertEquals(3, first.outputUsed());
    }

    @Test
    void zeroLimitsNeverMeanUnlimited() {
        assertEquals(CALL_LIMIT, session(0, 1, 1, 1).request(READ_INPUT, 0, 0).outcome());
        assertEquals(TIMED_OUT, session(1, 1, 0, 1).request(READ_INPUT, 0, 0).outcome());
        ScriptSession session = session(1, 0, 1, 0);
        assertEquals(INPUT_LIMIT, session.request(READ_INPUT, 1, 0).outcome());
        assertEquals(OUTPUT_LIMIT, session.request(READ_INPUT, 0, 1).outcome());
        assertTrue(session.request(READ_INPUT, 0, 0).isAllowed());
    }

    @Test
    void outputReservationsCannotWrapAtIntegerLimit() {
        ScriptSession session = session(3, 1, Long.MAX_VALUE, Integer.MAX_VALUE);
        assertTrue(session.request(READ_INPUT, 1, 1).isAllowed());
        assertEquals(OUTPUT_LIMIT, session.request(READ_INPUT, 1, Integer.MAX_VALUE).outcome());
        assertTrue(session.request(READ_INPUT, 1, Integer.MAX_VALUE - 1).isAllowed());
        assertEquals(OUTPUT_LIMIT, session.request(READ_INPUT, 1, 1).outcome());
    }

    @Test
    void deadlineIsExclusiveEvenAcrossNanoTimeWrap() {
        clock.set(Long.MAX_VALUE - 50);
        ScriptSession session = session(3, 1, 10, 2);
        clock.addAndGet(TimeUnit.MILLISECONDS.toNanos(10) - 1);
        AuditEvent before = session.request(READ_INPUT, 1, 1);
        assertTrue(before.isAllowed());
        assertEquals(9, before.elapsedMillis());
        clock.incrementAndGet();
        AuditEvent deadline = session.request(READ_INPUT, 1, 1);
        assertEquals(TIMED_OUT, deadline.outcome());
        assertEquals(10, deadline.elapsedMillis());
        assertEquals(1, deadline.callsUsed());
    }

    @Test
    void aClockBeforeTheSessionStartFailsClosed() {
        ScriptSession session = session(1, 1, Long.MAX_VALUE, 1);
        clock.decrementAndGet();
        assertEquals(TIMED_OUT, session.request(READ_INPUT, 1, 1).outcome());
    }

    @Test
    void approvalBindsOriginalBoundsAndCanOnlyBeConsumedOnce() {
        ScriptSession session = session(4, 5, 10, 8);
        AuditEvent pending = session.request(WRITE_STATE, 3, 2);
        assertEquals(APPROVAL_REQUIRED, pending.outcome());
        assertFalse(pending.isAllowed());
        assertEquals(0, pending.callsUsed());
        assertEquals(0, pending.outputUsed());
        assertEquals(APPROVAL_PENDING, session.request(WRITE_STATE, 1, 1).outcome());
        assertThrows(NullPointerException.class, () -> new ApprovalEvent(pending, null));
        ApprovalEvent approval = new ApprovalEvent(pending, APPROVE);
        AuditEvent accepted = session.review(approval);
        assertSame(approval, accepted.approval().get());
        assertSame(pending, approval.request());
        assertEquals(WRITE_STATE, accepted.permission());
        assertEquals(3, accepted.inputLength());
        assertEquals(2, accepted.outputLength());
        assertTrue(accepted.isAllowed());
        assertEquals(1, accepted.callsUsed());
        assertEquals(2, accepted.outputUsed());
        assertEquals(INVALID_APPROVAL, session.review(approval).outcome());
        assertEquals(APPROVAL_REQUIRED, session.request(WRITE_STATE, 3, 2).outcome());
        assertEquals(INVALID_APPROVAL, session.review(approval).outcome());
    }

    @Test
    void foreignReviewCannotReplaceAnIdenticalRequestAndRejectionIsFinal() {
        ScriptSession first = session(1, 1, 10, 1);
        ScriptSession second = session(1, 1, 10, 1);
        AuditEvent original = first.request(WRITE_STATE, 1, 1);
        AuditEvent other = second.request(WRITE_STATE, 1, 1);
        ApprovalEvent approval = new ApprovalEvent(original, APPROVE);
        assertEquals(INVALID_APPROVAL, second.review(approval).outcome());
        assertTrue(second.review(new ApprovalEvent(other, APPROVE)).isAllowed());
        AuditEvent rejected = first.review(new ApprovalEvent(original, REJECT));
        assertEquals(APPROVAL_REJECTED, rejected.outcome());
        assertEquals(0, rejected.callsUsed());
        assertEquals(INVALID_APPROVAL, first.review(approval).outcome());
        assertTrue(first.request(READ_INPUT, 1, 1).isAllowed());
    }

    @Test
    void reviewRechecksDeadlineAndRemainingQuota() {
        ScriptSession timed = session(1, 1, 10, 1);
        ApprovalEvent expired = new ApprovalEvent(timed.request(WRITE_STATE, 1, 1), APPROVE);
        clock.addAndGet(TimeUnit.MILLISECONDS.toNanos(10));
        assertEquals(TIMED_OUT, timed.review(expired).outcome());
        assertEquals(INVALID_APPROVAL, timed.review(expired).outcome());

        ScriptSession calls = session(1, 1, 10, 1);
        ApprovalEvent lastCall = new ApprovalEvent(calls.request(WRITE_STATE, 1, 1), APPROVE);
        assertTrue(calls.request(READ_INPUT, 1, 0).isAllowed());
        assertEquals(CALL_LIMIT, calls.review(lastCall).outcome());

        ScriptSession output = session(2, 1, 10, 1);
        assertEquals(INPUT_LIMIT, output.request(WRITE_STATE, 2, 0).outcome());
        ApprovalEvent lastOutput = new ApprovalEvent(output.request(WRITE_STATE, 1, 1), APPROVE);
        assertTrue(output.request(READ_INPUT, 1, 1).isAllowed());
        assertEquals(OUTPUT_LIMIT, output.review(lastOutput).outcome());
    }

    @Test
    void concurrentRequestsCannotOverspend() throws Exception {
        ScriptSession session = session(10, 1, 10, 7);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<AuditEvent>> results = new ArrayList<>();
            for (int i = 0; i < 32; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return session.request(READ_INPUT, 1, 1);
                }));
            }
            start.countDown();
            int allowed = 0;
            for (Future<AuditEvent> result : results) {
                AuditEvent event = result.get(5, TimeUnit.SECONDS);
                if (event.isAllowed()) {
                    allowed++;
                } else {
                    assertEquals(OUTPUT_LIMIT, event.outcome());
                }
            }
            assertEquals(7, allowed);
            assertEquals(7, session.request(READ_INPUT, 0, 1).callsUsed());
        } finally {
            pool.shutdownNow();
        }
    }
}
