package com.uxplima.uxmskyblock.core.domain.hazard;

import java.time.Duration;
import java.util.Objects;

public record AcidRules(double waterDamage, double rainDamage, boolean helmetBlocksRain, Duration checkEvery) {

    public AcidRules {
        Objects.requireNonNull(checkEvery, "checkEvery must not be null");
        if (waterDamage < 0 || rainDamage < 0) {
            throw new IllegalArgumentException("acid damage must not be negative");
        }
        if (checkEvery.toMillis() < 50) {
            throw new IllegalArgumentException("check-every must be at least one tick: " + checkEvery);
        }
    }

    public static AcidRules shipped() {
        return new AcidRules(2.0, 1.0, true, Duration.ofSeconds(1));
    }

    public double damage(AcidExposure exposure) {
        Objects.requireNonNull(exposure, "exposure must not be null");
        double taken = 0;
        if (exposure.inWater() && !exposure.waterProtected()) {
            taken += waterDamage;
        }
        if (exposure.rainedOn() && !(exposure.helmet() && helmetBlocksRain)) {
            taken += rainDamage;
        }
        return taken;
    }

    public boolean seaHurts(AcidExposure exposure) {
        return exposure.inWater() && !exposure.waterProtected();
    }
}
