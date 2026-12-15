package com.uxplima.uxmskyblock.core.domain.name;

import java.util.Objects;

public final class IslandNameRefusedException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    public enum Reason {
        LENGTH,
        CHARACTERS,
        RESERVED,
        UNSAFE
    }

    private final Reason reason;

    public IslandNameRefusedException(Reason reason, String message) {
        super(message);
        this.reason = Objects.requireNonNull(reason, "reason must not be null");
    }

    public Reason reason() {
        return reason;
    }
}
