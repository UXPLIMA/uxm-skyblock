package com.uxplima.uxmskyblock.core.domain.brix;

import java.time.Instant;
import java.util.Objects;

public record Contest(
        int number, String theme, Instant opensAt, Instant buildsUntil, Instant votesUntil, boolean settled) {

    public enum Phase {
        BUILDING,
        VOTING,
        ENDED
    }

    public Contest {
        Objects.requireNonNull(theme, "theme must not be null");
        Objects.requireNonNull(opensAt, "opensAt must not be null");
        Objects.requireNonNull(buildsUntil, "buildsUntil must not be null");
        Objects.requireNonNull(votesUntil, "votesUntil must not be null");
        if (number < 1 || theme.isBlank() || buildsUntil.isBefore(opensAt) || votesUntil.isBefore(buildsUntil)) {
            throw new IllegalArgumentException("a contest has a number, a theme, and its windows in order");
        }
    }

    public Phase phaseAt(Instant now) {
        if (now.isBefore(buildsUntil)) {
            return Phase.BUILDING;
        }
        return now.isBefore(votesUntil) ? Phase.VOTING : Phase.ENDED;
    }

    public Contest settle() {
        return new Contest(number, theme, opensAt, buildsUntil, votesUntil, true);
    }
}
