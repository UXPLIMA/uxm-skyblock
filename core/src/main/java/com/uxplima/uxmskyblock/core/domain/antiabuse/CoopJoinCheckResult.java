package com.uxplima.uxmskyblock.core.domain.antiabuse;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public sealed interface CoopJoinCheckResult {

    record Allowed() implements CoopJoinCheckResult {}

    record CooldownActive(Instant availableAt, Duration remaining) implements CoopJoinCheckResult {
        public CooldownActive {
            Objects.requireNonNull(availableAt, "availableAt must not be null");
            Objects.requireNonNull(remaining, "remaining must not be null");
        }
    }

    record Bypassed() implements CoopJoinCheckResult {}
}
