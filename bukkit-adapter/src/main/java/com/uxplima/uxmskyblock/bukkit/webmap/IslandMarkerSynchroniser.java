package com.uxplima.uxmskyblock.bukkit.webmap;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.application.island.IslandLocationService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.application.webmap.MarkerLook;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;

public final class IslandMarkerSynchroniser {

    private static final Logger LOGGER = Logger.getLogger(IslandMarkerSynchroniser.class.getName());

    private final WebMapAdapter webMap;
    private final IslandLocationService islandLocationService;
    private final SchedulerPort schedulerPort;
    private final MarkerLook.Words words;

    public IslandMarkerSynchroniser(
            WebMapAdapter webMap, IslandLocationService islandLocationService, SchedulerPort schedulerPort) {
        this(webMap, islandLocationService, schedulerPort, MarkerLook.palette().words());
    }

    public IslandMarkerSynchroniser(
            WebMapAdapter webMap,
            IslandLocationService islandLocationService,
            SchedulerPort schedulerPort,
            MarkerLook.Words words) {
        this.words = Objects.requireNonNull(words, "words must not be null");
        this.webMap = Objects.requireNonNull(webMap, "webMap must not be null");
        this.islandLocationService =
                Objects.requireNonNull(islandLocationService, "islandLocationService must not be null");
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
    }

    public void onIslandCreated(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        schedulerPort.async(() -> draw(islandId, false));
    }

    public void onIslandChanged(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        schedulerPort.async(() -> draw(islandId, true));
    }

    public void onIslandRemoved(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        schedulerPort.async(() -> {
            try {
                webMap.removeIslandMarker(islandId);
            } catch (RuntimeException e) {
                LOGGER.log(Level.FINE, e, () -> "A web map refused to remove the marker for " + islandId);
            }
        });
    }

    public void drawAll(List<Island> islands) {
        Objects.requireNonNull(islands, "islands must not be null");
        if (!webMap.isAvailable()) {
            return;
        }
        schedulerPort.async(() -> {
            int drawn = 0;
            for (Island island : islands) {
                if (drawMarker(island, false)) {
                    drawn++;
                }
            }
            int total = drawn;
            LOGGER.info(() -> "Drew " + total + " island(s) on " + webMap.providerName() + ".");
        });
    }

    private void draw(IslandId islandId, boolean update) {
        if (!webMap.isAvailable()) {
            return;
        }
        Optional<Island> optIsland = islandLocationService.findIsland(islandId);
        if (optIsland.isEmpty()) {
            return;
        }
        var unused = drawMarker(optIsland.get(), update);
    }

    private boolean drawMarker(Island island, boolean update) {
        Optional<IslandLocation> optLocation = islandLocationService.findLocation(island.id());
        if (optLocation.isEmpty()) {
            return false;
        }
        IslandLocation location = optLocation.get();
        String name = words.nameOf(island.id().value().toString());
        try {
            if (update) {
                webMap.updateIslandMarker(
                        island.id(),
                        name,
                        location.worldName(),
                        location.spawnX(),
                        location.spawnY(),
                        location.spawnZ());
            } else {
                webMap.registerIslandMarker(
                        island.id(),
                        name,
                        location.worldName(),
                        location.spawnX(),
                        location.spawnY(),
                        location.spawnZ());
            }
            return true;
        } catch (RuntimeException e) {
            LOGGER.log(Level.FINE, e, () -> "A web map refused the marker for " + island.id());
            return false;
        }
    }
}
