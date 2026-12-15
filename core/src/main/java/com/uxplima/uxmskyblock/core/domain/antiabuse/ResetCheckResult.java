package com.uxplima.uxmskyblock.core.domain.antiabuse;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public sealed interface ResetCheckResult {

    record Allowed(int remainingResetsToday) implements ResetCheckResult {}

    record CooldownActive(Instant availableAt, Duration remaining) implements ResetCheckResult {
        public CooldownActive {
            Objects.requireNonNull(availableAt, "availableAt must not be null");
            Objects.requireNonNull(remaining, "remaining must not be null");
        }
    }

    record DailyLimitExceeded(int maxDailyResets, Instant nextWindowStart, Duration remaining)
            implements ResetCheckResult {
        public DailyLimitExceeded {
            Objects.requireNonNull(nextWindowStart, "nextWindowStart must not be null");
            Objects.requireNonNull(remaining, "remaining must not be null");
        }
    }

    record Bypassed() implements ResetCheckResult {}
}
