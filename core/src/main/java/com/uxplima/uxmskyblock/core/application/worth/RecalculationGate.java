package com.uxplima.uxmskyblock.core.application.worth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class RecalculationGate {

    public static final Duration DEFAULT_COOLDOWN = Duration.ofSeconds(60);

    public sealed interface Admission {
        record Admitted() implements Admission {}

        record AlreadyRunning() implements Admission {}

        record CoolingDown(Duration remaining) implements Admission {}
    }

    private final Duration cooldown;
    private final Clock clock;
    private final Set<IslandId> running = ConcurrentHashMap.newKeySet();
    private final Map<IslandId, Instant> lastStarted = new ConcurrentHashMap<>();

    public RecalculationGate(Duration cooldown, Clock clock) {
        Objects.requireNonNull(cooldown, "cooldown must not be null");
        this.cooldown = cooldown.isNegative() ? Duration.ZERO : cooldown;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public Admission tryEnter(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Instant now = clock.instant();
        Instant previous = lastStarted.get(islandId);
        if (previous != null) {
            Duration since = Duration.between(previous, now);
            if (since.compareTo(cooldown) < 0 && !running.contains(islandId)) {
                return new Admission.CoolingDown(cooldown.minus(since));
            }
        }
        if (!running.add(islandId)) {
            return new Admission.AlreadyRunning();
        }
        lastStarted.put(islandId, now);
        return new Admission.Admitted();
    }

    public void leave(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        running.remove(islandId);
    }

    public void forget(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        running.remove(islandId);
        lastStarted.remove(islandId);
    }

    public Duration cooldown() {
        return cooldown;
    }
}
