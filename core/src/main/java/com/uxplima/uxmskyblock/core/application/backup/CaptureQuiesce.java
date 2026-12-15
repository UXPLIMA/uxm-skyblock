package com.uxplima.uxmskyblock.core.application.backup;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class CaptureQuiesce {

    private final Map<IslandId, Instant> quiescedUntil = new ConcurrentHashMap<>();
    private final Clock clock;

    public CaptureQuiesce(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public CaptureQuiesce() {
        this(Clock.systemUTC());
    }

    public Window enter(IslandId islandId, Duration bound) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(bound, "bound must not be null");
        if (bound.isNegative() || bound.isZero()) {
            throw new IllegalArgumentException("A quiesce window must be bounded by a positive duration: " + bound);
        }
        Instant until = clock.instant().plus(bound);
        quiescedUntil.merge(islandId, until, (held, offered) -> held.isAfter(offered) ? held : offered);
        return new Window(islandId, until);
    }

    public boolean isQuiesced(IslandId islandId) {
        Instant until = quiescedUntil.get(islandId);
        if (until == null) {
            return false;
        }
        if (!until.isAfter(clock.instant())) {
            quiescedUntil.remove(islandId, until);
            return false;
        }
        return true;
    }

    public void forgetIsland(IslandId islandId) {
        quiescedUntil.remove(islandId);
    }

    public final class Window implements AutoCloseable {

        private final IslandId islandId;
        private final Instant until;

        private Window(IslandId islandId, Instant until) {
            this.islandId = islandId;
            this.until = until;
        }

        @Override
        public void close() {
            quiescedUntil.remove(islandId, until);
        }
    }
}
