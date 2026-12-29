package dev.aac.core.modules;

/** Tracks chat send limits and the most recently checked message. */
public final class ChatCooldownModel {
    private long minIntervalMs = 1000L;
    private int maxMessages;
    private long lastMillis;
    private boolean hasSent;
    private int sent;
    private String lastMessage;

    /** Sets the minimum interval between sends, clamped to [0, 60000]. */
    public void setMinIntervalMs(long ms) {
        minIntervalMs = ms < 0L ? 0L : (ms > 60000L ? 60000L : ms);
    }

    /** Sets the maximum number of sends; zero means unlimited. */
    public void setMaxMessages(int n) {
        maxMessages = n < 0 ? 0 : (n > 1000 ? 1000 : n);
    }

    /**
     * Returns whether a nonblank message may be sent at the supplied time. Successful calls
     * update the send timestamp and count, but do not read or modify the duplicate-message state.
     */
    public boolean canSend(long nowMillis, String message) {
        if (message == null || message.trim().isEmpty()) {
            return false;
        }
        if (hasSent && nowMillis < lastMillis) {
            return false;
        }
        if (hasSent && nowMillis - lastMillis >= 0L
                && nowMillis - lastMillis < minIntervalMs) {
            return false;
        }
        if (maxMessages > 0 && sent >= maxMessages) {
            return false;
        }
        lastMillis = nowMillis;
        hasSent = true;
        sent++;
        return true;
    }

    /**
     * Returns true if the message exactly matches the previous non-null message checked here.
     * This check is independent of {@link #canSend(long, String)} and does not affect send state.
     */
    public boolean isDuplicate(String message) {
        if (message == null) {
            return false;
        }
        if (message.equals(lastMessage)) {
            return true;
        }
        lastMessage = message;
        return false;
    }

    /** Returns the number of successful sends since the last reset. */
    public int sent() {
        return sent;
    }

    /** Clears send and duplicate state while preserving configured limits. */
    public void reset() {
        lastMillis = 0L;
        hasSent = false;
        sent = 0;
        lastMessage = null;
    }
}
