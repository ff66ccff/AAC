package dev.aac.core.share;

/** A stable failure category without any untrusted input in the message or cause. */
public final class ShareFormatException extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;

    public enum Reason {
        TOO_LARGE,
        INVALID_BASE64URL,
        INVALID_UTF8,
        INVALID_JSON,
        INVALID_FIELD,
        UNSUPPORTED_VERSION,
        CHECKSUM_MISMATCH
    }

    public final Reason reason;

    ShareFormatException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }
}
