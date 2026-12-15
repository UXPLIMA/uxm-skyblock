package com.uxplima.uxmskyblock.core.domain.hazard;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public record Stillness(double x, double y, double z, Instant since) {

    public Stillness {
        Objects.requireNonNull(since, "since must not be null");
    }

    public static Stillness at(double x, double y, double z, Instant now) {
        return new Stillness(x, y, z, now);
    }

    public Stillness seenAt(double atX, double atY, double atZ, Instant now, double reach) {
        double dx = atX - x;
        double dy = atY - y;
        double dz = atZ - z;
        if (dx * dx + dy * dy + dz * dz <= reach * reach) {
            return this;
        }
        return new Stillness(atX, atY, atZ, now);
    }

    public Duration heldFor(Instant now) {
        Duration held = Duration.between(since, now);
        return held.isNegative() ? Duration.ZERO : held;
    }
}
