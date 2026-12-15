package com.uxplima.uxmskyblock.bukkit.boxed;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.bukkit.schematic.IslandStart;
import com.uxplima.uxmskyblock.core.application.boxed.BoxedService;
import com.uxplima.uxmskyblock.core.application.gamemode.CreationActionProvider;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class BoxedStart implements CreationActionProvider<IslandStart> {

    public static final String ACTION = "uxm:boxed";

    private static final Logger LOGGER = Logger.getLogger(BoxedStart.class.getName());

    private final BoxedService service;
    private final SchedulerPort scheduler;
    private final Consumer<IslandId> boxChanged;
    private final Function<IslandId, CompletableFuture<Void>> land;

    public BoxedStart(
            BoxedService service,
            SchedulerPort scheduler,
            Consumer<IslandId> boxChanged,
            Function<IslandId, CompletableFuture<Void>> land) {
        this.land = Objects.requireNonNull(land, "land must not be null");
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.boxChanged = Objects.requireNonNull(boxChanged, "boxChanged must not be null");
    }

    @Override
    public String actionId() {
        return ACTION;
    }

    @Override
    public void apply(IslandStart start) {
        var unused = applyThen(start);
    }

    @Override
    public CompletableFuture<Void> applyThen(IslandStart start) {
        IslandId islandId = start.islandId();
        CompletableFuture<Void> done = new CompletableFuture<>();
        scheduler.async(() -> {
            try {
                service.start(islandId);
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, e, () -> "Island " + islandId + " could not be made a Boxed island.");
                done.complete(null);
                return;
            }
            var unused = land.apply(islandId).whenComplete((ignored, failed) -> {
                try {
                    boxChanged.accept(islandId);
                } finally {
                    done.complete(null);
                }
            });
        });
        return done;
    }
}
