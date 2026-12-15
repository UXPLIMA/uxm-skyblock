package com.uxplima.uxmskyblock.core.application.island;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.ToIntFunction;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.application.bank.IslandBankPort;
import com.uxplima.uxmskyblock.core.application.event.OutboxPort;
import com.uxplima.uxmskyblock.core.application.gamemode.GameModeHierarchyService;
import com.uxplima.uxmskyblock.core.application.lock.KeyedMutationLock;
import com.uxplima.uxmskyblock.core.application.preset.StarterPresetCatalog;
import com.uxplima.uxmskyblock.core.application.world.WorldGridAllocationPort;
import com.uxplima.uxmskyblock.core.application.world.WorldGridPort;
import com.uxplima.uxmskyblock.core.domain.event.EventId;
import com.uxplima.uxmskyblock.core.domain.event.JsonText;
import com.uxplima.uxmskyblock.core.domain.event.StagedOutboxEvent;
import com.uxplima.uxmskyblock.core.domain.gamemode.GameModeInstance;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;
import com.uxplima.uxmskyblock.core.domain.preset.StarterPreset;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import com.uxplima.uxmskyblock.core.domain.world.IslandCoordinates;
import com.uxplima.uxmskyblock.core.domain.world.WorldGridAllocation;
import org.jspecify.annotations.Nullable;

public final class CreateIslandUseCase {

    private static final Logger LOGGER = Logger.getLogger(CreateIslandUseCase.class.getName());

    public sealed interface CreateIslandResult {
        record Success(Island island, IslandLocation location, StarterPreset preset) implements CreateIslandResult {}

        record AlreadyHasIsland(IslandId existingIslandId) implements CreateIslandResult {}

        record UnknownPreset(String presetId) implements CreateIslandResult {}

        record Failure(String reason) implements CreateIslandResult {}
    }

    private final IslandStoragePort islandStoragePort;
    private final IslandAuthorityPort islandAuthorityPort;
    private final IslandBankPort islandBankPort;
    private final StarterPresetCatalog presetCatalog;
    private final WorldGridPort worldGridPort;
    private final WorldGridAllocationPort worldGridAllocationPort;
    private final @Nullable OutboxPort outboxPort;
    private final @Nullable GameModeHierarchyService gameModeHierarchy;

    private final KeyedMutationLock<ProfileId> profileLock = new KeyedMutationLock<>();

    public KeyedMutationLock<ProfileId> profileLock() {
        return profileLock;
    }

    private final ToIntFunction<IslandId> startingRadius;

    public static final int DEFAULT_STARTING_RADIUS = 25;

    public static final int DEFAULT_ISLAND_SPAWN_Y = 100;

    public static final int DEFAULT_AUTHORITY_LEASE_SECONDS = 600;

    private final int islandSpawnY;
    private final int authorityLeaseSeconds;

    public CreateIslandUseCase(
            IslandStoragePort islandStoragePort,
            IslandAuthorityPort islandAuthorityPort,
            IslandBankPort islandBankPort,
            StarterPresetCatalog presetCatalog,
            WorldGridPort worldGridPort,
            WorldGridAllocationPort worldGridAllocationPort,
            @Nullable OutboxPort outboxPort) {
        this(
                islandStoragePort,
                islandAuthorityPort,
                islandBankPort,
                presetCatalog,
                worldGridPort,
                worldGridAllocationPort,
                outboxPort,
                null);
    }

    public CreateIslandUseCase(
            IslandStoragePort islandStoragePort,
            IslandAuthorityPort islandAuthorityPort,
            IslandBankPort islandBankPort,
            StarterPresetCatalog presetCatalog,
            WorldGridPort worldGridPort,
            WorldGridAllocationPort worldGridAllocationPort,
            @Nullable OutboxPort outboxPort,
            @Nullable GameModeHierarchyService gameModeHierarchy) {
        this(
                islandStoragePort,
                islandAuthorityPort,
                islandBankPort,
                presetCatalog,
                worldGridPort,
                worldGridAllocationPort,
                outboxPort,
                gameModeHierarchy,
                ignored -> DEFAULT_STARTING_RADIUS,
                DEFAULT_ISLAND_SPAWN_Y,
                DEFAULT_AUTHORITY_LEASE_SECONDS);
    }

    public CreateIslandUseCase(
            IslandStoragePort islandStoragePort,
            IslandAuthorityPort islandAuthorityPort,
            IslandBankPort islandBankPort,
            StarterPresetCatalog presetCatalog,
            WorldGridPort worldGridPort,
            WorldGridAllocationPort worldGridAllocationPort,
            @Nullable OutboxPort outboxPort,
            @Nullable GameModeHierarchyService gameModeHierarchy,
            ToIntFunction<IslandId> startingRadius,
            int islandSpawnY) {
        this(
                islandStoragePort,
                islandAuthorityPort,
                islandBankPort,
                presetCatalog,
                worldGridPort,
                worldGridAllocationPort,
                outboxPort,
                gameModeHierarchy,
                startingRadius,
                islandSpawnY,
                DEFAULT_AUTHORITY_LEASE_SECONDS);
    }

    public CreateIslandUseCase(
            IslandStoragePort islandStoragePort,
            IslandAuthorityPort islandAuthorityPort,
            IslandBankPort islandBankPort,
            StarterPresetCatalog presetCatalog,
            WorldGridPort worldGridPort,
            WorldGridAllocationPort worldGridAllocationPort,
            @Nullable OutboxPort outboxPort,
            @Nullable GameModeHierarchyService gameModeHierarchy,
            ToIntFunction<IslandId> startingRadius,
            int islandSpawnY,
            int authorityLeaseSeconds) {
        if (authorityLeaseSeconds < 1) {
            throw new IllegalArgumentException("authorityLeaseSeconds must be >= 1: " + authorityLeaseSeconds);
        }
        this.authorityLeaseSeconds = authorityLeaseSeconds;
        this.gameModeHierarchy = gameModeHierarchy;
        this.startingRadius = Objects.requireNonNull(startingRadius, "startingRadius must not be null");
        this.islandSpawnY = islandSpawnY;
        this.islandStoragePort = Objects.requireNonNull(islandStoragePort, "islandStoragePort must not be null");
        this.islandAuthorityPort = Objects.requireNonNull(islandAuthorityPort, "islandAuthorityPort must not be null");
        this.islandBankPort = Objects.requireNonNull(islandBankPort, "islandBankPort must not be null");
        this.presetCatalog = Objects.requireNonNull(presetCatalog, "presetCatalog must not be null");
        this.worldGridPort = Objects.requireNonNull(worldGridPort, "worldGridPort must not be null");
        this.worldGridAllocationPort =
                Objects.requireNonNull(worldGridAllocationPort, "worldGridAllocationPort must not be null");
        this.outboxPort = outboxPort;
    }

    public CreateIslandUseCase(
            IslandStoragePort islandStoragePort,
            IslandAuthorityPort islandAuthorityPort,
            IslandBankPort islandBankPort,
            StarterPresetCatalog presetCatalog,
            WorldGridPort worldGridPort,
            WorldGridAllocationPort worldGridAllocationPort) {
        this(
                islandStoragePort,
                islandAuthorityPort,
                islandBankPort,
                presetCatalog,
                worldGridPort,
                worldGridAllocationPort,
                null);
    }

    public CreateIslandResult execute(
            PlayerUuid playerUuid, ProfileId profileId, String presetId, ServerNodeId serverNodeId, String worldName) {
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        Objects.requireNonNull(profileId, "profileId must not be null");
        Objects.requireNonNull(presetId, "presetId must not be null");
        Objects.requireNonNull(serverNodeId, "serverNodeId must not be null");
        Objects.requireNonNull(worldName, "worldName must not be null");

        return profileLock.inside(
                profileId, () -> createOnAllocatedPlot(playerUuid, profileId, presetId, serverNodeId, worldName));
    }

    private CreateIslandResult createOnAllocatedPlot(
            PlayerUuid playerUuid, ProfileId profileId, String presetId, ServerNodeId serverNodeId, String worldName) {
        Optional<IslandId> existingIsland = islandStoragePort.findIslandIdByProfileId(profileId);
        if (existingIsland.isPresent()) {
            return new CreateIslandResult.AlreadyHasIsland(existingIsland.get());
        }

        Optional<StarterPreset> optPreset = presetCatalog.findById(presetId);
        if (optPreset.isEmpty()) {
            return new CreateIslandResult.UnknownPreset(presetId);
        }

        StarterPreset preset = optPreset.get();
        String world = preset.worldOr(worldName);
        IslandId islandId = IslandId.of(UUID.randomUUID());

        WorldGridAllocation allocation = worldGridAllocationPort.allocateNext(serverNodeId, world, islandId);
        IslandCoordinates center = new IslandCoordinates(allocation.centerX(), allocation.centerZ());
        IslandBounds bounds = worldGridPort.createBounds(center, startingRadius.applyAsInt(islandId));

        Island island = Island.create(islandId, bounds, playerUuid, profileId, Instant.now());
        IslandLocation location = new IslandLocation(
                islandId, world, bounds, center.x() + 0.5, islandSpawnY + 1.0, center.z() + 0.5, 0.0f, 0.0f);

        String payload = String.format(
                "{\"islandId\":\"%s\",\"ownerPlayerUuid\":\"%s\",\"ownerProfileId\":\"%s\",\"presetId\":\"%s\"}",
                islandId.value(), playerUuid.value(), profileId.value(), JsonText.escaped(preset.id()));
        StagedOutboxEvent outboxEvent = (outboxPort != null)
                ? new StagedOutboxEvent(
                        EventId.random(), "ISLAND_CREATED", islandId.value().toString(), payload)
                : null;

        try {
            islandStoragePort.saveIsland(island, location, outboxEvent);
            islandAuthorityPort.acquireAuthority(islandId, serverNodeId, authorityLeaseSeconds);
            islandBankPort.createBank(islandId);
            bindIntoGameModeHierarchy(profileId, islandId, preset);
            return new CreateIslandResult.Success(island, location, preset);
        } catch (Exception e) {
            Optional<IslandId> existing = islandStoragePort.findIslandIdByProfileId(profileId);
            if (!existing.equals(Optional.of(islandId))) {
                releaseUnwritten(allocation);
            }
            if (existing.isPresent()) {
                return new CreateIslandResult.AlreadyHasIsland(existing.get());
            }
            return new CreateIslandResult.Failure(e.getMessage() != null ? e.getMessage() : "Unknown storage error");
        }
    }

    public CreateIslandResult execute(
            PlayerUuid playerUuid,
            ProfileId profileId,
            String presetId,
            ServerNodeId serverNodeId,
            String worldName,
            long sequenceIndex) {
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        Objects.requireNonNull(profileId, "profileId must not be null");
        Objects.requireNonNull(presetId, "presetId must not be null");
        Objects.requireNonNull(serverNodeId, "serverNodeId must not be null");
        Objects.requireNonNull(worldName, "worldName must not be null");

        return profileLock.inside(
                profileId,
                () -> createAtSequence(playerUuid, profileId, presetId, serverNodeId, worldName, sequenceIndex));
    }

    private CreateIslandResult createAtSequence(
            PlayerUuid playerUuid,
            ProfileId profileId,
            String presetId,
            ServerNodeId serverNodeId,
            String worldName,
            long sequenceIndex) {
        Optional<IslandId> existingIsland = islandStoragePort.findIslandIdByProfileId(profileId);
        if (existingIsland.isPresent()) {
            return new CreateIslandResult.AlreadyHasIsland(existingIsland.get());
        }

        Optional<StarterPreset> optPreset = presetCatalog.findById(presetId);
        if (optPreset.isEmpty()) {
            return new CreateIslandResult.UnknownPreset(presetId);
        }

        StarterPreset preset = optPreset.get();
        String world = preset.worldOr(worldName);
        IslandId islandId = IslandId.of(UUID.randomUUID());

        IslandCoordinates center = worldGridPort.allocateCenter(sequenceIndex);
        IslandBounds bounds = worldGridPort.createBounds(center, startingRadius.applyAsInt(islandId));

        Island island = Island.create(islandId, bounds, playerUuid, profileId, Instant.now());
        IslandLocation location = new IslandLocation(
                islandId, world, bounds, center.x() + 0.5, islandSpawnY + 1.0, center.z() + 0.5, 0.0f, 0.0f);

        String payload = String.format(
                "{\"islandId\":\"%s\",\"ownerPlayerUuid\":\"%s\",\"ownerProfileId\":\"%s\",\"presetId\":\"%s\"}",
                islandId.value(), playerUuid.value(), profileId.value(), JsonText.escaped(preset.id()));
        StagedOutboxEvent outboxEvent = (outboxPort != null)
                ? new StagedOutboxEvent(
                        EventId.random(), "ISLAND_CREATED", islandId.value().toString(), payload)
                : null;

        try {
            worldGridAllocationPort.reserveNextSequence(serverNodeId, world, center.x(), center.z(), islandId);
            islandStoragePort.saveIsland(island, location, outboxEvent);
            islandAuthorityPort.acquireAuthority(islandId, serverNodeId, authorityLeaseSeconds);
            islandBankPort.createBank(islandId);
            return new CreateIslandResult.Success(island, location, preset);
        } catch (Exception e) {
            Optional<IslandId> existing = islandStoragePort.findIslandIdByProfileId(profileId);
            if (existing.isPresent()) {
                return new CreateIslandResult.AlreadyHasIsland(existing.get());
            }
            return new CreateIslandResult.Failure(e.getMessage() != null ? e.getMessage() : "Unknown storage error");
        }
    }

    private void releaseUnwritten(WorldGridAllocation allocation) {
        try {
            worldGridAllocationPort.release(allocation);
        } catch (RuntimeException e) {
            LOGGER.log(
                    Level.WARNING,
                    e,
                    () -> "The grid slot " + allocation.sequenceIndex() + " of a failed creation could not be "
                            + "handed back. It stays empty until an operator frees it.");
        }
    }

    private void bindIntoGameModeHierarchy(ProfileId profileId, IslandId islandId, StarterPreset preset) {
        if (gameModeHierarchy == null) {
            return;
        }
        try {
            GameModeInstance instance = gameModeHierarchy.getOrCreateInstance(profileId, preset.mode(), preset.id());
            gameModeHierarchy.bindIsland(instance.id(), islandId);
        } catch (RuntimeException e) {
            LOGGER.log(
                    Level.WARNING,
                    e,
                    () -> "The island " + islandId + " was created but could not be bound into its game mode "
                            + "instance. Its backups will name a synthesised reference until it is bound.");
        }
    }
}
