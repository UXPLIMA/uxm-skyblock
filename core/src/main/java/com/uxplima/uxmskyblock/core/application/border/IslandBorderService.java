package com.uxplima.uxmskyblock.core.application.border;

import java.util.Objects;
import java.util.Optional;
import java.util.function.ToIntFunction;

import com.uxplima.uxmskyblock.core.application.island.IslandMutationLock;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;

public final class IslandBorderService {

    private final IslandStoragePort islandStoragePort;
    private final ToIntFunction<IslandId> allowance;
    private final IslandMutationLock mutationLock;

    public IslandBorderService(
            IslandStoragePort islandStoragePort, ToIntFunction<IslandId> allowance, IslandMutationLock mutationLock) {
        this.islandStoragePort = Objects.requireNonNull(islandStoragePort, "islandStoragePort must not be null");
        this.allowance = Objects.requireNonNull(allowance, "allowance must not be null");
        this.mutationLock = Objects.requireNonNull(mutationLock, "mutationLock must not be null");
    }

    public Optional<Moved> applyAllowance(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        return mutationLock.inside(islandId, () -> moveInside(islandId));
    }

    public record Moved(Island island, IslandLocation location, int fromRadius, int toRadius) {}

    private Optional<Moved> moveInside(IslandId islandId) {
        Optional<Island> optIsland = islandStoragePort.findIslandById(islandId);
        Optional<IslandLocation> optLocation = islandStoragePort.findLocationByIslandId(islandId);
        if (optIsland.isEmpty() || optLocation.isEmpty()) {
            return Optional.empty();
        }
        Island island = optIsland.get();
        IslandLocation location = optLocation.get();

        int allowed = allowance.applyAsInt(islandId);
        int current = location.bounds().radius();
        if (allowed == current) {
            return Optional.empty();
        }

        IslandBounds grown = IslandBounds.fromCenterAndRadius(
                location.bounds().centerX(), location.bounds().centerZ(), allowed);
        IslandLocation movedLocation = new IslandLocation(
                location.islandId(),
                location.worldName(),
                grown,
                location.spawnX(),
                location.spawnY(),
                location.spawnZ(),
                location.spawnYaw(),
                location.spawnPitch());
        Island movedIsland = island.withBounds(grown);
        islandStoragePort.saveIsland(movedIsland, movedLocation);
        return Optional.of(new Moved(movedIsland, movedLocation, current, allowed));
    }
}
