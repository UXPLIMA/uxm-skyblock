package com.uxplima.uxmskyblock.core.domain.recycle;

import java.time.Instant;
import java.util.Objects;

public record ResetChallenge(String code, Instant expiresAt) {

    public ResetChallenge {
        Objects.requireNonNull(code, "code must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
    }

    public boolean isExpired(Instant now) {
        return now.isAfter(expiresAt);
    }
}
