package com.uxplima.uxmskyblock.core.application.visit;

public final class VisitFeeOutOfRangeException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final long most;

    public VisitFeeOutOfRangeException(long asked, long most) {
        super("A visit fee of " + asked + " is outside 0 to " + most);
        this.most = most;
    }

    public long most() {
        return most;
    }
}
