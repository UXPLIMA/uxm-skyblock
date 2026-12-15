package com.uxplima.uxmskyblock.core.domain.booster;

import java.util.Locale;
import java.util.Optional;

public enum BoosterDurationPolicy {
    INDEPENDENT,

    REFRESH;

    public static Optional<BoosterDurationPolicy> parse(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String normalized = name.trim().toUpperCase(Locale.ROOT);
        for (BoosterDurationPolicy policy : values()) {
            if (policy.name().equals(normalized)) {
                return Optional.of(policy);
            }
        }
        return Optional.empty();
    }
}
