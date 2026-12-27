package com.krikbuzz.exception;

public class ContentModeratedException extends RuntimeException {
    private final String reason;

    public ContentModeratedException(String message, String reason) {
        super(message);
        this.reason = reason;
    }

    public String getReason() {
        return reason;
    }
}
