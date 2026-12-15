package com.uxplima.uxmskyblock.core.domain.social;

public class GuestbookMessageTooLongException extends IllegalArgumentException {

    private final int maxLength;

    public GuestbookMessageTooLongException(int length, int maxLength) {
        super("Guestbook message length (" + length + ") exceeds maximum limit (" + maxLength + ")");
        this.maxLength = maxLength;
    }

    public int maxLength() {
        return maxLength;
    }
}
