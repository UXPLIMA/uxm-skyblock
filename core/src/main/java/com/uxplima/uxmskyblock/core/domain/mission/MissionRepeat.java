package com.uxplima.uxmskyblock.core.domain.mission;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public enum MissionRepeat {
    ONCE,

    DAILY,

    WEEKLY;

    public static Optional<MissionRepeat> named(String written) {
        Objects.requireNonNull(written, "written must not be null");
        String word = written.strip().toUpperCase(Locale.ROOT);
        for (MissionRepeat repeat : values()) {
            if (repeat.name().equals(word)) {
                return Optional.of(repeat);
            }
        }
        return Optional.empty();
    }

    public Instant periodStart(Instant now, ZoneId zone) {
        Objects.requireNonNull(now, "now must not be null");
        Objects.requireNonNull(zone, "zone must not be null");
        return switch (this) {
            case ONCE -> Instant.EPOCH;
            case DAILY -> now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant();
            case WEEKLY ->
                now.atZone(zone)
                        .toLocalDate()
                        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                        .atStartOfDay(zone)
                        .toInstant();
        };
    }
}
