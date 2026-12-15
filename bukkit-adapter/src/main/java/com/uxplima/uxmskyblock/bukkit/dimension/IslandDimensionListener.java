package com.uxplima.uxmskyblock.bukkit.dimension;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.schematic.StarterSchematicEngine;
import com.uxplima.uxmskyblock.core.application.dimension.IslandDimensionService;
import com.uxplima.uxmskyblock.core.application.island.IslandLocationService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.dimension.DimensionMode;
import com.uxplima.uxmskyblock.core.domain.dimension.IslandDimensionAccessResult;
import com.uxplima.uxmskyblock.core.domain.dimension.IslandDimensionType;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;

public final class IslandDimensionListener implements Listener {

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(IslandDimensionListener.class.getName());

    private final IslandDimensionService dimensionService;
    private final IslandLocationService islandLocationService;
    private final StarterSchematicEngine schematicEngine;
    private final SchedulerPort schedulerPort;
    private final Function<Player, Optional<ProfileId>> profileResolver;
    private final String overworldName;
    private final Messages messages;

    private static final java.time.Duration TRAVEL_DEBOUNCE = java.time.Duration.ofSeconds(5);

    private final java.util.Set<java.util.UUID> travelling = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public IslandDimensionListener(
            IslandDimensionService dimensionService,
            IslandLocationService islandLocationService,
            StarterSchematicEngine schematicEngine,
            SchedulerPort schedulerPort,
            Function<Player, Optional<ProfileId>> profileResolver,
            String overworldName,
            Messages messages) {
        this.dimensionService = Objects.requireNonNull(dimensionService, "dimensionService must not be null");
        this.islandLocationService =
                Objects.requireNonNull(islandLocationService, "islandLocationService must not be null");
        this.schematicEngine = Objects.requireNonNull(schematicEngine, "schematicEngine must not be null");
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.profileResolver = Objects.requireNonNull(profileResolver, "profileResolver must not be null");
        this.overworldName = Objects.requireNonNull(overworldName, "overworldName must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
    }

    private Function<IslandId, com.uxplima.uxmskyblock.core.domain.preset.StarterPreset> presets =
            island -> com.uxplima.uxmskyblock.core.application.preset.StarterPresetCatalog.CLASSIC;

    public void usePresets(Function<IslandId, com.uxplima.uxmskyblock.core.domain.preset.StarterPreset> presets) {
        this.presets = Objects.requireNonNull(presets, "presets must not be null");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerPortal(PlayerPortalEvent event) {
        PlayerTeleportEvent.TeleportCause cause = event.getCause();
        if (cause != PlayerTeleportEvent.TeleportCause.NETHER_PORTAL
                && cause != PlayerTeleportEvent.TeleportCause.END_PORTAL) {
            return;
        }

        Player player = event.getPlayer();
        Location from = event.getFrom();
        World currentWorld = from.getWorld();
        if (currentWorld == null) {
            return;
        }

        event.setCancelled(true);
        if (!travelling.add(player.getUniqueId())) {
            return;
        }
        schedulerPort.asyncAfter(TRAVEL_DEBOUNCE, () -> travelling.remove(player.getUniqueId()));

        boolean isInOverworld = currentWorld.getName().equalsIgnoreCase(overworldName);
        if (!isInOverworld) {
            schedulerPort.async(() -> returnToOverworld(player));
            return;
        }

        IslandDimensionType targetDimension = (cause == PlayerTeleportEvent.TeleportCause.END_PORTAL)
                ? IslandDimensionType.THE_END
                : IslandDimensionType.NETHER;

        Optional<ProfileId> optProfile = profileResolver.apply(player);
        if (optProfile.isEmpty()) {
            send(player, "dimension.no_profile");
            return;
        }
        ProfileId profileId = optProfile.get();
        schedulerPort.async(() -> travelToDimension(player, profileId, targetDimension));
    }

    private void returnToOverworld(Player player) {
        Optional<IslandLocation> optHome = profileResolver.apply(player).flatMap(islandLocationService::resolveHome);

        schedulerPort.onEntity(new PlayerUuid(player.getUniqueId()), () -> {
            if (!player.isOnline()) {
                return;
            }
            if (optHome.isPresent()) {
                IslandLocation home = optHome.get();
                World overworld = Bukkit.getWorld(home.worldName());
                if (overworld != null) {
                    var unused = player.teleportAsync(new Location(
                            overworld,
                            home.spawnX(),
                            home.spawnY(),
                            home.spawnZ(),
                            home.spawnYaw(),
                            home.spawnPitch()));
                    return;
                }
            }
            World defaultOverworld = Bukkit.getWorld(overworldName);
            if (defaultOverworld != null) {
                var unusedFallback = player.teleportAsync(defaultOverworld.getSpawnLocation());
            }
        });
    }

    public void executeDimensionTeleport(Player player, IslandDimensionType targetDimension) {
        Objects.requireNonNull(player, "player must not be null");
        Objects.requireNonNull(targetDimension, "targetDimension must not be null");

        Optional<ProfileId> optProfile = profileResolver.apply(player);
        if (optProfile.isEmpty()) {
            send(player, "dimension.no_profile");
            return;
        }
        ProfileId profileId = optProfile.get();

        schedulerPort.async(() -> travelToDimension(player, profileId, targetDimension));
    }

    private void travelToDimension(Player player, ProfileId profileId, IslandDimensionType targetDimension) {
        Optional<IslandId> optIslandId = islandLocationService.findIslandId(profileId);
        if (optIslandId.isEmpty()) {
            send(player, "dimension.no_island");
            return;
        }

        IslandId islandId = optIslandId.get();
        IslandDimensionAccessResult accessResult = dimensionService.checkAccess(islandId, targetDimension);

        switch (accessResult) {
            case IslandDimensionAccessResult.Disabled disabled ->
                send(player, "dimension.disabled", dimensionName(player, targetDimension));
            case IslandDimensionAccessResult.Locked locked ->
                send(
                        player,
                        "dimension.locked",
                        dimensionName(player, targetDimension),
                        Placeholder.unparsed("upgrade", locked.requiredUpgrade().key()));
            case IslandDimensionAccessResult.NoIsland noIsland -> send(player, "dimension.no_island");
            case IslandDimensionAccessResult.Allowed allowed -> {
                if (allowed.mode() == DimensionMode.SHARED_WORLD) {
                    schedulerPort.onEntity(new PlayerUuid(player.getUniqueId()), () -> {
                        if (!player.isOnline()) {
                            return;
                        }
                        World sharedWorld = Bukkit.getWorld(allowed.targetWorld());
                        if (sharedWorld == null) {
                            send(
                                    player,
                                    "dimension.world_unloaded",
                                    Placeholder.unparsed("world", allowed.targetWorld()));
                            return;
                        }
                        var unused = player.teleportAsync(sharedWorld.getSpawnLocation());
                        send(player, "dimension.wilderness", dimensionName(player, targetDimension));
                    });
                    return;
                }

                Optional<IslandLocation> optLocation = islandLocationService.findLocation(islandId);
                if (optLocation.isEmpty()) {
                    send(player, "dimension.no_coordinates");
                    return;
                }

                IslandLocation loc = optLocation.get();
                int centerX = loc.bounds().centerX();
                int centerZ = loc.bounds().centerZ();
                com.uxplima.uxmskyblock.core.domain.preset.StarterPreset preset = presets.apply(islandId);
                Optional<com.uxplima.uxmskyblock.core.domain.preset.StartTemplateBundle.Placement> placement =
                        preset.dimensions().placeIn(targetDimension.id(), loc.bounds());
                if (placement.isEmpty()) {
                    send(player, "dimension.closed_to_island", dimensionName(player, targetDimension));
                    return;
                }
                int targetY = placement
                        .map(com.uxplima.uxmskyblock.core.domain.preset.StartTemplateBundle.Placement::height)
                        .orElse(com.uxplima.uxmskyblock.core.domain.preset.StartTemplateBundle.DEFAULT_HEIGHT);
                int chunkX = centerX >> 4;
                int chunkZ = centerZ >> 4;
                String worldName = allowed.targetWorld();

                schedulerPort.onRegion(worldName, chunkX, chunkZ, () -> {
                    World w = Bukkit.getWorld(worldName);
                    if (w != null && allowed.schematicRequired() && placement.isPresent()) {
                        com.uxplima.uxmskyblock.bukkit.schematic.StarterSchematicEngine.afterBuilt(
                                schematicEngine.build(
                                        new com.uxplima.uxmskyblock.bukkit.schematic.IslandStart(
                                                w, islandId, centerX, targetY, centerZ, preset),
                                        placement.get().template().actions()),
                                failure -> LOGGER.log(
                                        java.util.logging.Level.WARNING,
                                        failure,
                                        () -> "Building " + islandId + " in " + worldName + " failed."),
                                () -> {
                                    dimensionService.markDimensionGenerated(islandId, targetDimension);
                                    schedulerPort.onRegion(
                                            worldName,
                                            chunkX,
                                            chunkZ,
                                            () -> arriveIn(
                                                    player,
                                                    w,
                                                    worldName,
                                                    centerX,
                                                    targetY,
                                                    centerZ,
                                                    preset,
                                                    targetDimension));
                                });
                        return;
                    }
                    arriveIn(player, w, worldName, centerX, targetY, centerZ, preset, targetDimension);
                });
            }
        }
    }

    private void arriveIn(
            Player player,
            @org.jspecify.annotations.Nullable World w,
            String worldName,
            int centerX,
            int targetY,
            int centerZ,
            com.uxplima.uxmskyblock.core.domain.preset.StarterPreset preset,
            IslandDimensionType targetDimension) {
        double arrivalY = w == null ? targetY + 1.0 : arrivalHeight(w, centerX, targetY + 1, centerZ, preset);

        schedulerPort.onEntity(new PlayerUuid(player.getUniqueId()), () -> {
            if (!player.isOnline()) {
                return;
            }
            World destWorld = Bukkit.getWorld(worldName);
            if (destWorld == null) {
                send(player, "dimension.world_unloaded", Placeholder.unparsed("world", worldName));
                return;
            }
            Location pLoc = player.getLocation();
            float yaw = pLoc != null ? pLoc.getYaw() : 0.0f;
            float pitch = pLoc != null ? pLoc.getPitch() : 0.0f;
            Location targetLoc = new Location(destWorld, centerX + 0.5, arrivalY, centerZ + 0.5, yaw, pitch);
            var unused = player.teleportAsync(targetLoc);
            send(player, "dimension.arrived", dimensionName(player, targetDimension));
        });
    }

    static double arrivalHeight(
            World world, int x, int planned, int z, com.uxplima.uxmskyblock.core.domain.preset.StarterPreset preset) {
        boolean underwater = preset.mode().playedUnderwater();
        java.util.OptionalInt safe =
                com.uxplima.uxmskyblock.bukkit.world.SafeArrival.standingY(world, x, planned, z, underwater);
        if (safe.isPresent()) {
            return safe.getAsInt();
        }
        com.uxplima.uxmskyblock.bukkit.world.SafeArrival.makeRoom(world, x, planned, z, underwater);
        return planned;
    }

    private void send(Player player, String key, TagResolver... resolvers) {
        schedulerPort.onEntity(new PlayerUuid(player.getUniqueId()), () -> {
            if (player.isOnline()) {
                player.sendMessage(messages.render(player, key, resolvers));
            }
        });
    }

    private TagResolver dimensionName(Player player, IslandDimensionType dimension) {
        return Placeholder.component(
                "dimension",
                messages.renderPlain(
                        player, "dimension.name_" + dimension.name().toLowerCase(java.util.Locale.ROOT)));
    }

    public IslandDimensionService dimensionService() {
        return dimensionService;
    }
}
