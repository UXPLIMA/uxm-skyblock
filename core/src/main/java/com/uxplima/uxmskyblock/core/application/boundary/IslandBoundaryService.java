package com.uxplima.uxmskyblock.core.application.boundary;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;
import org.jspecify.annotations.Nullable;

public final class IslandBoundaryService {

    private final @Nullable WorldBorderPacketPort worldBorderPort;
    private final Set<PlayerUuid> activePerimeterViewers = ConcurrentHashMap.newKeySet();

    private final Set<PlayerUuid> hiddenBorders = ConcurrentHashMap.newKeySet();

    private final java.util.Map<PlayerUuid, IslandBounds> standingIn = new ConcurrentHashMap<>();

    public IslandBoundaryService(@Nullable WorldBorderPacketPort worldBorderPort) {
        this.worldBorderPort = worldBorderPort;
    }

    public IslandBoundaryService() {
        this(null);
    }

    public boolean togglePerimeter(PlayerUuid playerUuid) {
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        if (activePerimeterViewers.contains(playerUuid)) {
            activePerimeterViewers.remove(playerUuid);
            return false;
        } else {
            activePerimeterViewers.add(playerUuid);
            return true;
        }
    }

    public void enablePerimeter(PlayerUuid playerUuid) {
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        activePerimeterViewers.add(playerUuid);
    }

    public void disablePerimeter(PlayerUuid playerUuid) {
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        activePerimeterViewers.remove(playerUuid);
    }

    public boolean isPerimeterActive(PlayerUuid playerUuid) {
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        return activePerimeterViewers.contains(playerUuid);
    }

    public Set<PlayerUuid> activePerimeterViewers() {
        return Set.copyOf(activePerimeterViewers);
    }

    public boolean isSpillover(IslandBounds bounds, int fromX, int fromZ, int toX, int toZ) {
        Objects.requireNonNull(bounds, "bounds must not be null");
        return bounds.contains(fromX, fromZ) && !bounds.contains(toX, toZ);
    }

    public boolean isWithinBounds(IslandBounds bounds, int x, int z) {
        Objects.requireNonNull(bounds, "bounds must not be null");
        return bounds.contains(x, z);
    }

    public List<IslandBoundaryPoint> calculatePerimeterPoints(IslandBounds bounds, double y, int stepSize) {
        Objects.requireNonNull(bounds, "bounds must not be null");
        int step = Math.max(1, stepSize);
        List<IslandBoundaryPoint> points = new ArrayList<>();

        double minX = bounds.minX();
        double maxX = bounds.maxX() + 1.0;
        double minZ = bounds.minZ();
        double maxZ = bounds.maxZ() + 1.0;

        for (double x = minX; x <= maxX; x += step) {
            points.add(new IslandBoundaryPoint(x, y, minZ));
        }
        for (double z = minZ; z <= maxZ; z += step) {
            points.add(new IslandBoundaryPoint(maxX, y, z));
        }
        for (double x = maxX; x >= minX; x -= step) {
            points.add(new IslandBoundaryPoint(x, y, maxZ));
        }
        for (double z = maxZ; z >= minZ; z -= step) {
            points.add(new IslandBoundaryPoint(minX, y, z));
        }

        return points;
    }

    public boolean toggleBorder(PlayerUuid playerUuid) {
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        if (hiddenBorders.remove(playerUuid)) {
            IslandBounds bounds = standingIn.get(playerUuid);
            if (bounds != null) {
                send(playerUuid, bounds);
            }
            return true;
        }
        hiddenBorders.add(playerUuid);
        if (worldBorderPort != null && standingIn.containsKey(playerUuid)) {
            worldBorderPort.resetWorldBorder(playerUuid);
        }
        return false;
    }

    public void redrawBorder(PlayerUuid playerUuid) {
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        IslandBounds bounds = standingIn.get(playerUuid);
        if (bounds != null && !hiddenBorders.contains(playerUuid)) {
            send(playerUuid, bounds);
        }
    }

    public void hideBorder(PlayerUuid playerUuid) {
        hiddenBorders.add(Objects.requireNonNull(playerUuid, "playerUuid must not be null"));
    }

    public boolean isBorderHidden(PlayerUuid playerUuid) {
        return hiddenBorders.contains(Objects.requireNonNull(playerUuid, "playerUuid must not be null"));
    }

    public void forget(PlayerUuid playerUuid) {
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        hiddenBorders.remove(playerUuid);
        standingIn.remove(playerUuid);
        activePerimeterViewers.remove(playerUuid);
    }

    public void handlePlayerEnterIsland(PlayerUuid playerUuid, IslandBounds bounds) {
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        Objects.requireNonNull(bounds, "bounds must not be null");
        standingIn.put(playerUuid, bounds);
        if (!hiddenBorders.contains(playerUuid)) {
            send(playerUuid, bounds);
        }
    }

    public void handlePlayerExitIsland(PlayerUuid playerUuid) {
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        standingIn.remove(playerUuid);
        if (worldBorderPort != null && !hiddenBorders.contains(playerUuid)) {
            worldBorderPort.resetWorldBorder(playerUuid);
        }
    }

    private void send(PlayerUuid playerUuid, IslandBounds bounds) {
        if (worldBorderPort != null) {
            worldBorderPort.sendWorldBorder(playerUuid, bounds.centerX(), bounds.centerZ(), bounds.radius(), 0.0, 0L);
        }
    }

    public void handleIslandExpand(
            PlayerUuid playerUuid, IslandBounds oldBounds, IslandBounds newBounds, long transitionDurationMs) {
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        Objects.requireNonNull(oldBounds, "oldBounds must not be null");
        Objects.requireNonNull(newBounds, "newBounds must not be null");
        standingIn.replace(playerUuid, oldBounds, newBounds);
        if (worldBorderPort != null && !hiddenBorders.contains(playerUuid)) {
            worldBorderPort.sendWorldBorder(
                    playerUuid,
                    newBounds.centerX(),
                    newBounds.centerZ(),
                    newBounds.radius(),
                    oldBounds.radius(),
                    transitionDurationMs);
        }
    }
}
