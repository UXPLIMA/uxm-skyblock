package com.uxplima.uxmskyblock.core.domain.durability;

import java.time.Duration;
import java.util.Objects;

public record PlayerStateDurabilityConfig(DurabilityMode durabilityMode, Duration ambientCheckpointInterval) {

    public static final Duration DEFAULT_AMBIENT_CHECKPOINT_INTERVAL = Duration.ofSeconds(60);

    public static final DurabilityMode DEFAULT_DURABILITY_MODE = DurabilityMode.HYBRID;

    public PlayerStateDurabilityConfig {
        Objects.requireNonNull(durabilityMode, "durabilityMode must not be null");
        Objects.requireNonNull(ambientCheckpointInterval, "ambientCheckpointInterval must not be null");
        if (ambientCheckpointInterval.isNegative() || ambientCheckpointInterval.isZero()) {
            throw new IllegalArgumentException(
                    "ambientCheckpointInterval must be positive, but was: " + ambientCheckpointInterval);
        }
    }

    public static PlayerStateDurabilityConfig defaultPolicy() {
        return new PlayerStateDurabilityConfig(DEFAULT_DURABILITY_MODE, DEFAULT_AMBIENT_CHECKPOINT_INTERVAL);
    }

    public static PlayerStateDurabilityConfig of(Duration ambientCheckpointInterval) {
        return new PlayerStateDurabilityConfig(DEFAULT_DURABILITY_MODE, ambientCheckpointInterval);
    }

    public static PlayerStateDurabilityConfig of(DurabilityMode durabilityMode, Duration ambientCheckpointInterval) {
        return new PlayerStateDurabilityConfig(durabilityMode, ambientCheckpointInterval);
    }
}
