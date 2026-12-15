package com.uxplima.uxmskyblock.bukkit.parkour;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.uxplima.uxmskyblock.bukkit.config.ParkourConfiguration;
import com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer;
import com.uxplima.uxmskyblock.bukkit.effect.InteractionEffects;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.core.application.parkour.GhostPath;
import com.uxplima.uxmskyblock.core.application.parkour.ParkourGhostsPort;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import org.jspecify.annotations.Nullable;

public final class ParkourGhosts {

    private static final Logger LOGGER = Logger.getLogger(ParkourGhosts.class.getName());

    private static final int MOST_SAMPLES = 100_000;

    public interface Stage {

        Optional<Shown> show(Player runner, Location at, PlayerUuid whose, Runnable tick);
    }

    public interface Shown {

        void moveTo(Location at);

        void remove();
    }

    private static final class Watch {
        private final IslandId course;
        private final Location start;
        private final GhostPath.Recorder recorder;
        private volatile Instant started;
        private volatile @Nullable GhostPath path;
        private volatile @Nullable Shown shown;

        private Watch(IslandId course, Location start, Instant started, GhostPath.Recorder recorder) {
            this.course = course;
            this.start = start;
            this.started = started;
            this.recorder = recorder;
        }
    }

    private final ParkourGhostsPort port;
    private final SchedulerPort scheduler;
    private final ParkourConfiguration.Ghost config;
    private final int mostSamples;
    private final Messages messages;
    private final InteractionEffects effects;
    private final InteractionEffectPlayer effectPlayer;
    private final Clock clock;
    private final Stage stage;
    private final Map<UUID, Watch> watches = new ConcurrentHashMap<>();

    public ParkourGhosts(
            ParkourGhostsPort port,
            SchedulerPort scheduler,
            ParkourConfiguration.Ghost config,
            Duration timeLimit,
            Messages messages,
            InteractionEffects effects,
            InteractionEffectPlayer effectPlayer,
            Clock clock,
            Stage stage) {
        this.port = Objects.requireNonNull(port, "port must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.mostSamples =
                Math.clamp(timeLimit.toMillis() / config.sampleEvery().toMillis() + 1, 2, MOST_SAMPLES);
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.effects = Objects.requireNonNull(effects, "effects must not be null");
        this.effectPlayer = Objects.requireNonNull(effectPlayer, "effectPlayer must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.stage = Objects.requireNonNull(stage, "stage must not be null");
    }

    void started(Player runner, IslandId course, Location plate, Instant now) {
        if (!config.enabled()) {
            return;
        }
        Watch was = watches.get(runner.getUniqueId());
        if (was != null && was.course.equals(course)) {
            was.started = now;
            was.recorder.clear();
            was.recorder.at(0, 0, 0, 0, plate.getYaw());
            return;
        }
        if (was != null) {
            hide(was);
        }
        Watch watch = new Watch(
                course,
                plate.clone(),
                now,
                new GhostPath.Recorder(config.sampleEvery().toMillis(), mostSamples));
        watch.recorder.at(0, 0, 0, 0, plate.getYaw());
        watches.put(runner.getUniqueId(), watch);
        race(runner, watch);
    }

    private void race(Player runner, Watch watch) {
        PlayerUuid who = PlayerUuid.of(runner.getUniqueId());
        scheduler.async(() -> {
            Optional<ParkourGhostsPort.Ghost> ghost;
            try {
                ghost = config.against() == ParkourConfiguration.Ghost.Against.OWN
                        ? port.of(watch.course, who).or(() -> port.fastest(watch.course))
                        : port.fastest(watch.course);
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, e, () -> "The ghost on course " + watch.course + " could not be read.");
                return;
            }
            ghost.filter(found -> !found.path().poses().isEmpty())
                    .ifPresent(found -> scheduler.onEntity(who, () -> show(runner, watch, found)));
        });
    }

    private void show(Player runner, Watch watch, ParkourGhostsPort.Ghost ghost) {
        if (watches.get(runner.getUniqueId()) != watch || watch.shown != null) {
            return;
        }
        watch.path = ghost.path();
        Optional<Shown> shown = stage.show(runner, place(watch, ghost.path().at(0)), ghost.runner(), () -> tick(watch));
        if (shown.isEmpty()) {
            return;
        }
        watch.shown = shown.get();
        Duration time = Duration.ofMillis(ghost.millis());
        messages.send(runner, "parkour.ghost", Placeholder.unparsed("time", ParkourRuns.format(time)));
        effectPlayer.fire(
                effects,
                "parkour-ghost",
                runner,
                Map.of("time", ParkourRuns.format(time), "millis", Long.toString(time.toMillis())));
    }

    private void tick(Watch watch) {
        Shown shown = watch.shown;
        GhostPath path = watch.path;
        if (shown == null || path == null) {
            return;
        }
        long millis =
                Math.max(0, Duration.between(watch.started, clock.instant()).toMillis());
        shown.moveTo(place(watch, path.at(millis)));
    }

    private Location place(Watch watch, GhostPath.Pose pose) {
        return new Location(
                watch.start.getWorld(),
                watch.start.getX() + pose.x(),
                watch.start.getY() + pose.y() + config.height(),
                watch.start.getZ() + pose.z(),
                pose.yaw(),
                0);
    }

    void moved(Player runner, Location to) {
        Watch watch = watches.get(runner.getUniqueId());
        if (watch == null || !Objects.equals(to.getWorld(), watch.start.getWorld())) {
            return;
        }
        long millis = Duration.between(watch.started, clock.instant()).toMillis();
        watch.recorder.at(
                millis,
                to.getX() - watch.start.getX(),
                to.getY() - watch.start.getY(),
                to.getZ() - watch.start.getZ(),
                to.getYaw());
    }

    @Nullable GhostPath finished(Player runner, Duration time, Location at) {
        Watch watch = watches.remove(runner.getUniqueId());
        if (watch == null) {
            return null;
        }
        hide(watch);
        return watch.recorder.until(
                time.toMillis(),
                at.getX() - watch.start.getX(),
                at.getY() - watch.start.getY(),
                at.getZ() - watch.start.getZ(),
                at.getYaw());
    }

    void ended(UUID runner) {
        Watch watch = watches.remove(runner);
        if (watch != null) {
            hide(watch);
        }
    }

    void keep(IslandId course, PlayerUuid runner, Duration time, GhostPath path) {
        try {
            port.keep(course, runner, time.toMillis(), path);
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, e, () -> "A ghost on course " + course + " could not be kept.");
        }
    }

    boolean racing(UUID runner) {
        Watch watch = watches.get(runner);
        return watch != null && watch.shown != null;
    }

    private static void hide(Watch watch) {
        Shown shown = watch.shown;
        watch.shown = null;
        if (shown != null) {
            shown.remove();
        }
    }
}
