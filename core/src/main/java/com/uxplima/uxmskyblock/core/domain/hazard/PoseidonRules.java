package com.uxplima.uxmskyblock.core.domain.hazard;

import java.time.Duration;
import java.util.Objects;

public record PoseidonRules(
        double dryDamage,
        double sunDamage,
        double stillDamage,
        Duration stillAfter,
        double stillReach,
        boolean rainIsWet,
        Duration checkEvery) {

    public enum Harm {
        NONE,
        STILL,
        DRY,
        SUN
    }

    public PoseidonRules {
        Objects.requireNonNull(stillAfter, "stillAfter must not be null");
        Objects.requireNonNull(checkEvery, "checkEvery must not be null");
        if (dryDamage < 0 || sunDamage < 0 || stillDamage < 0) {
            throw new IllegalArgumentException("damage must not be negative");
        }
        if (stillAfter.isNegative() || !(stillReach > 0)) {
            throw new IllegalArgumentException("still-after must not be negative and still-reach must be above 0");
        }
        if (checkEvery.toMillis() < 50) {
            throw new IllegalArgumentException("check-every must be at least one tick: " + checkEvery);
        }
    }

    public static PoseidonRules shipped() {
        return new PoseidonRules(1.0, 2.0, 2.0, Duration.ofSeconds(5), 1.0, true, Duration.ofSeconds(1));
    }

    public Harm harm(PoseidonExposure exposure) {
        Objects.requireNonNull(exposure, "exposure must not be null");
        if (exposure.inWater()) {
            return exposure.stillFor().compareTo(stillAfter) >= 0 && stillDamage > 0 ? Harm.STILL : Harm.NONE;
        }
        if (exposure.rainedOn() && rainIsWet) {
            return Harm.NONE;
        }
        if (exposure.inSun() && sunDamage > 0) {
            return Harm.SUN;
        }
        return dryDamage > 0 ? Harm.DRY : Harm.NONE;
    }

    public double damage(PoseidonExposure exposure) {
        return switch (harm(exposure)) {
            case NONE -> 0;
            case STILL -> stillDamage;
            case DRY -> dryDamage;
            case SUN -> dryDamage + sunDamage;
        };
    }
}
