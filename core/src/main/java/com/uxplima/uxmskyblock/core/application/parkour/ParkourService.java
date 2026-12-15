package com.uxplima.uxmskyblock.core.application.parkour;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public final class ParkourService {

    public sealed interface Finish {

        Duration time();

        record First(Duration time) implements Finish {}

        record Beaten(Duration time, Duration was) implements Finish {}

        record Slower(Duration time, Duration best) implements Finish {}
    }

    private final ParkourPort port;
    private final Set<IslandId> courses = ConcurrentHashMap.newKeySet();

    public ParkourService(ParkourPort port) {
        this.port = Objects.requireNonNull(port, "port must not be null");
    }

    public int prime() {
        Set<IslandId> all = port.findAll();
        courses.addAll(all);
        return all.size();
    }

    public void start(IslandId course) {
        Objects.requireNonNull(course, "course must not be null");
        port.add(course);
        courses.add(course);
    }

    public boolean isCourse(IslandId islandId) {
        return courses.contains(islandId);
    }

    public void forget(IslandId islandId) {
        if (port.exists(islandId)) {
            courses.add(islandId);
        } else {
            courses.remove(islandId);
        }
    }

    public Finish finish(IslandId course, PlayerUuid runner, Duration time) {
        Objects.requireNonNull(course, "course must not be null");
        Objects.requireNonNull(runner, "runner must not be null");
        Objects.requireNonNull(time, "time must not be null");
        OptionalLong best = port.best(course, runner);
        port.finish(course, runner, time.toMillis());
        if (best.isEmpty()) {
            return new Finish.First(time);
        }
        Duration was = Duration.ofMillis(best.getAsLong());
        return time.compareTo(was) < 0 ? new Finish.Beaten(time, was) : new Finish.Slower(time, was);
    }

    public OptionalLong best(IslandId course, PlayerUuid runner) {
        return port.best(course, runner);
    }

    public java.util.Optional<ParkourPort.Best> leader(IslandId course) {
        List<ParkourPort.Best> top = port.top(course, 1);
        return top.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(top.getFirst());
    }

    public List<ParkourPort.Runs> mostRun(int limit) {
        return port.mostRun(Math.max(1, limit));
    }

    public int clear(IslandId course, java.util.Optional<PlayerUuid> runner) {
        return port.clear(course, runner);
    }

    public List<ParkourPort.Best> top(IslandId course, int limit) {
        return port.top(course, Math.max(1, limit));
    }
}
