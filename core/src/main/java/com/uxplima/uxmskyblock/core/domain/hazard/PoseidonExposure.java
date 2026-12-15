package com.uxplima.uxmskyblock.core.domain.hazard;

import java.time.Duration;
import java.util.Objects;

public record PoseidonExposure(boolean inWater, boolean rainedOn, boolean inSun, Duration stillFor) {

    public PoseidonExposure {
        Objects.requireNonNull(stillFor, "stillFor must not be null");
    }
}
