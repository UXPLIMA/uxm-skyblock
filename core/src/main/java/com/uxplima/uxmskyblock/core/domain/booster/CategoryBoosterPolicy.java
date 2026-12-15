package com.uxplima.uxmskyblock.core.domain.booster;

import java.time.Duration;
import java.util.Objects;

public record CategoryBoosterPolicy(
        BoosterCategory category,
        boolean enabled,
        BoosterStackMode stackMode,
        BoosterDurationPolicy durationPolicy,
        BoosterCalculation calculation,
        double maxMultiplier,
        Duration maxDuration) {

    public CategoryBoosterPolicy {
        Objects.requireNonNull(category, "category must not be null");
        Objects.requireNonNull(stackMode, "stackMode must not be null");
        Objects.requireNonNull(durationPolicy, "durationPolicy must not be null");
        Objects.requireNonNull(calculation, "calculation must not be null");
        Objects.requireNonNull(maxDuration, "maxDuration must not be null");
        if (maxMultiplier <= 0) {
            throw new IllegalArgumentException("maxMultiplier must be positive");
        }
        if (maxDuration.isNegative() || maxDuration.isZero()) {
            throw new IllegalArgumentException("maxDuration must be positive");
        }
    }

    public static CategoryBoosterPolicy defaultFor(BoosterCategory category) {
        return new CategoryBoosterPolicy(
                category,
                true,
                BoosterStackMode.DURATION,
                BoosterDurationPolicy.INDEPENDENT,
                BoosterCalculation.ADDITIVE,
                5.0,
                Duration.ofDays(7));
    }
}
