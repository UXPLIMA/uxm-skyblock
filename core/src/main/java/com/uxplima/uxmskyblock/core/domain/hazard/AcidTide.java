package com.uxplima.uxmskyblock.core.domain.hazard;

import java.time.Duration;
import java.util.Objects;

public record AcidTide(int rise, Duration period) {

    public static final AcidTide STILL = new AcidTide(0, Duration.ofMinutes(20));

    public AcidTide {
        Objects.requireNonNull(period, "period must not be null");
        if (rise < 0 || rise > 16) {
            throw new IllegalArgumentException("the tide rises 0 to 16 blocks: " + rise);
        }
        if (period.toSeconds() < 60) {
            throw new IllegalArgumentException("a tide takes at least a minute: " + period);
        }
    }

    public boolean moves() {
        return rise > 0;
    }

    public int level(long epochMillis) {
        double phase = Math.floorMod(epochMillis, period.toMillis()) / (double) period.toMillis();
        return (int) Math.round(rise * (1 - Math.cos(2 * Math.PI * phase)) / 2);
    }
}
