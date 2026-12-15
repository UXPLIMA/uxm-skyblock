package com.uxplima.uxmskyblock.bukkit.parkour;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Location;

import com.uxplima.uxmskyblock.core.application.parkour.ParkourSplitsPort;
import com.uxplima.uxmskyblock.core.application.parkour.ParkourSplitsPort.Checkpoint;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import org.jspecify.annotations.Nullable;

public final class ParkourSplits {

    private static final Logger LOGGER = Logger.getLogger(ParkourSplits.class.getName());

    public record Split(long millis, @Nullable Long best) {}

    private static final class Splits {
        private final IslandId course;
        private final Map<Checkpoint, Long> now = new ConcurrentHashMap<>();
        private volatile Map<Checkpoint, Long> best = Map.of();

        private Splits(IslandId course) {
            this.course = course;
        }
    }

    private final ParkourSplitsPort port;
    private final SchedulerPort scheduler;
    private final boolean enabled;
    private final Map<UUID, Splits> runs = new ConcurrentHashMap<>();

    public ParkourSplits(ParkourSplitsPort port, SchedulerPort scheduler, boolean enabled) {
        this.port = Objects.requireNonNull(port, "port must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.enabled = enabled;
    }

    void started(UUID runner, IslandId course) {
        if (!enabled) {
            return;
        }
        Splits was = runs.get(runner);
        if (was != null && was.course.equals(course)) {
            was.now.clear();
            return;
        }
        Splits splits = new Splits(course);
        runs.put(runner, splits);
        PlayerUuid who = PlayerUuid.of(runner);
        scheduler.async(() -> {
            try {
                splits.best = port.best(course, who);
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, e, () -> "The split times on course " + course + " could not be read.");
            }
        });
    }

    Optional<Split> reached(UUID runner, Location plate, long millis) {
        Splits splits = runs.get(runner);
        if (splits == null) {
            return Optional.empty();
        }
        Checkpoint checkpoint = new Checkpoint(plate.getBlockX(), plate.getBlockY(), plate.getBlockZ());
        if (splits.now.putIfAbsent(checkpoint, millis) != null) {
            return Optional.empty();
        }
        return Optional.of(new Split(millis, splits.best.get(checkpoint)));
    }

    Optional<Map<Checkpoint, Long>> finished(UUID runner) {
        Splits splits = runs.remove(runner);
        return splits == null ? Optional.empty() : Optional.of(Map.copyOf(splits.now));
    }

    void ended(UUID runner) {
        runs.remove(runner);
    }

    void keep(IslandId course, PlayerUuid runner, Map<Checkpoint, Long> splits) {
        try {
            port.keep(course, runner, splits);
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, e, () -> "The split times on course " + course + " could not be kept.");
        }
    }
}
