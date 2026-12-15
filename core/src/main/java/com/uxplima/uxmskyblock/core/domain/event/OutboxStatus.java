package com.uxplima.uxmskyblock.core.domain.event;

public enum OutboxStatus {
    PENDING,
    CLAIMED,
    PROCESSED,
    DEAD_LETTER;

    public boolean isTerminal() {
        return this == PROCESSED || this == DEAD_LETTER;
    }
}
