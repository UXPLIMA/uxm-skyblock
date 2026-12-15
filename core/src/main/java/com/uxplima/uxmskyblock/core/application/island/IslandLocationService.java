package com.uxplima.uxmskyblock.core.application.island;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;
import com.uxplima.uxmskyblock.core.domain.island.IslandPermission;

public final class IslandLocationService {

    private final IslandStoragePort islandStoragePort;
    private final IslandMutationLock mutationLock;

    public IslandLocationService(IslandStoragePort islandStoragePort, IslandMutationLock mutationLock) {
        this.islandStoragePort = Objects.requireNonNull(islandStoragePort, "islandStoragePort must not be null");
        this.mutationLock = Objects.requireNonNull(mutationLock, "mutationLock must not be null");
    }

    public IslandLocationService(IslandStoragePort islandStoragePort) {
        this(islandStoragePort, new IslandMutationLock());
    }

    public Optional<IslandLocation> resolveHome(ProfileId profileId) {
        Objects.requireNonNull(profileId, "profileId must not be null");
        return islandStoragePort.findIslandIdByProfileId(profileId).flatMap(islandStoragePort::findLocationByIslandId);
    }

    public Optional<IslandId> findIslandId(ProfileId profileId) {
        Objects.requireNonNull(profileId, "profileId must not be null");
        return islandStoragePort.findIslandIdByProfileId(profileId);
    }

    public Optional<Island> findIsland(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        return islandStoragePort.findIslandById(islandId);
    }

    public Optional<ProfileId> findOwnerProfileId(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        return islandStoragePort.findIslandById(islandId).map(Island::ownerProfileId);
    }

    public Optional<IslandLocation> findLocation(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        return islandStoragePort.findLocationByIslandId(islandId);
    }

    public boolean moveSpawnHeight(IslandId islandId, double y) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        return mutationLock.inside(islandId, () -> {
            Optional<Island> island = islandStoragePort.findIslandById(islandId);
            Optional<IslandLocation> location = islandStoragePort.findLocationByIslandId(islandId);
            if (island.isEmpty() || location.isEmpty()) {
                return false;
            }
            IslandLocation current = location.get();
            islandStoragePort.saveIsland(
                    island.get(),
                    new IslandLocation(
                            islandId,
                            current.worldName(),
                            current.bounds(),
                            current.spawnX(),
                            y,
                            current.spawnZ(),
                            current.spawnYaw(),
                            current.spawnPitch()));
            return true;
        });
    }

    public boolean moveSpawn(IslandId islandId, double x, double y, double z) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        return mutationLock.inside(islandId, () -> {
            Optional<Island> island = islandStoragePort.findIslandById(islandId);
            Optional<IslandLocation> location = islandStoragePort.findLocationByIslandId(islandId);
            if (island.isEmpty() || location.isEmpty()) {
                return false;
            }
            IslandLocation current = location.get();
            if (!current.bounds().contains((int) Math.floor(x), (int) Math.floor(z))) {
                return false;
            }
            islandStoragePort.saveIsland(
                    island.get(),
                    new IslandLocation(
                            islandId,
                            current.worldName(),
                            current.bounds(),
                            x,
                            y,
                            z,
                            current.spawnYaw(),
                            current.spawnPitch()));
            return true;
        });
    }

    public boolean moveSpawnInto(IslandId islandId, IslandBounds keep, double x, double y, double z) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(keep, "keep must not be null");
        return mutationLock.inside(islandId, () -> {
            Optional<Island> island = islandStoragePort.findIslandById(islandId);
            Optional<IslandLocation> location = islandStoragePort.findLocationByIslandId(islandId);
            if (island.isEmpty() || location.isEmpty()) {
                return false;
            }
            IslandLocation current = location.get();
            if (keep.contains((int) Math.floor(current.spawnX()), (int) Math.floor(current.spawnZ()))) {
                return false;
            }
            islandStoragePort.saveIsland(
                    island.get(),
                    new IslandLocation(
                            islandId,
                            current.worldName(),
                            current.bounds(),
                            x,
                            y,
                            z,
                            current.spawnYaw(),
                            current.spawnPitch()));
            return true;
        });
    }

    public enum SpawnUpdate {
        UPDATED,
        NO_ISLAND,
        NOT_ALLOWED,
        OUTSIDE_THE_ISLAND
    }

    public SpawnUpdate updateSpawn(
            ProfileId profileId, String worldName, double x, double y, double z, float yaw, float pitch) {
        Objects.requireNonNull(profileId, "profileId must not be null");
        Objects.requireNonNull(worldName, "worldName must not be null");

        Optional<IslandId> optIslandId = islandStoragePort.findIslandIdByProfileId(profileId);
        if (optIslandId.isEmpty()) {
            return SpawnUpdate.NO_ISLAND;
        }

        IslandId islandId = optIslandId.get();
        return mutationLock.inside(islandId, () -> {
            Optional<Island> optIsland = islandStoragePort.findIslandById(islandId);
            Optional<IslandLocation> optLoc = islandStoragePort.findLocationByIslandId(islandId);
            if (optIsland.isEmpty() || optLoc.isEmpty()) {
                return SpawnUpdate.NO_ISLAND;
            }
            Island island = optIsland.get();
            if (!island.isOwner(profileId) && !island.hasPermission(profileId, IslandPermission.SETTINGS_MODIFY)) {
                return SpawnUpdate.NOT_ALLOWED;
            }
            IslandLocation current = optLoc.get();
            if (!current.worldName().equals(worldName)
                    || !current.bounds().contains((int) Math.floor(x), (int) Math.floor(z))) {
                return SpawnUpdate.OUTSIDE_THE_ISLAND;
            }

            IslandLocation updatedLocation =
                    new IslandLocation(islandId, worldName, current.bounds(), x, y, z, yaw, pitch);

            islandStoragePort.saveIsland(island, updatedLocation);
            return SpawnUpdate.UPDATED;
        });
    }
}
