package com.uxplima.uxmskyblock.core.domain.social;

import java.time.Duration;
import java.util.Objects;

public class DwellTimeNotMetException extends IllegalStateException {

    private final Duration remaining;

    public DwellTimeNotMetException(Duration required, Duration remaining) {
        super("Visitor has not met the minimum dwell time requirement of " + required);
        this.remaining = Objects.requireNonNull(remaining, "remaining must not be null");
    }

    public Duration remaining() {
        return remaining;
    }
}
