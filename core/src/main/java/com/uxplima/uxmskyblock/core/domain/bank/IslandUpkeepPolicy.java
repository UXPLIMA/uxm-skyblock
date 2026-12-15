package com.uxplima.uxmskyblock.core.domain.bank;

import java.time.Duration;
import java.util.Objects;

public record IslandUpkeepPolicy(
        boolean enabled,
        Duration interval,
        long baseFeeMinorUnits,
        long perMemberFeeMinorUnits,
        Duration graceDuration,
        boolean autoRemediateOnDeposit) {

    public IslandUpkeepPolicy {
        Objects.requireNonNull(interval, "interval must not be null");
        Objects.requireNonNull(graceDuration, "graceDuration must not be null");
        if (interval.isNegative() || interval.isZero()) {
            throw new IllegalArgumentException("interval must be positive");
        }
        if (graceDuration.isNegative() || graceDuration.isZero()) {
            throw new IllegalArgumentException("graceDuration must be positive");
        }
        if (baseFeeMinorUnits < 0) {
            throw new IllegalArgumentException("baseFeeMinorUnits cannot be negative");
        }
        if (perMemberFeeMinorUnits < 0) {
            throw new IllegalArgumentException("perMemberFeeMinorUnits cannot be negative");
        }
    }

    public long periodOf(java.time.Instant now) {
        return Math.floorDiv(now.toEpochMilli(), interval.toMillis());
    }

    public long calculateUpkeepFee(int memberCount) {
        long effectiveMembers = Math.max(0, memberCount);
        return baseFeeMinorUnits + (effectiveMembers * perMemberFeeMinorUnits);
    }

    public static IslandUpkeepPolicy defaultPolicy() {
        return new IslandUpkeepPolicy(false, Duration.ofHours(24), 50_000L, 10_000L, Duration.ofHours(72), true);
    }
}
