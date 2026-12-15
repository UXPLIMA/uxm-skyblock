package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.util.Objects;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.bukkit.boundary.IslandBoundaryListener;
import com.uxplima.uxmskyblock.bukkit.listener.IslandProtectionListener;
import com.uxplima.uxmskyblock.core.application.border.IslandBorderService;
import com.uxplima.uxmskyblock.core.application.border.IslandSizeAllowance;
import com.uxplima.uxmskyblock.core.application.island.IslandCacheEviction;
import com.uxplima.uxmskyblock.core.application.membership.IslandMembershipService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;
import com.uxplima.uxmskyblock.persistence.bootstrap.PersistenceBootstrap;

final class IslandEdgeWiring {

    private static final Logger LOGGER = Logger.getLogger(IslandEdgeWiring.class.getName());

    private final SchedulerPort scheduler;
    private final IslandProtectionListener protectionListener;
    private final GameplayEnvironmentWiring environment;
    private final com.uxplima.uxmskyblock.bukkit.boundary.IslandEdges islandEdges;
    private final com.uxplima.uxmskyblock.bukkit.boundary.IslandEdgeWalls islandEdgeWalls;
    private final IslandBorderService borderService;

    IslandEdgeWiring(
            ConfigurationWiring config,
            PersistenceBootstrap persistence,
            SchedulerPort scheduler,
            IslandProtectionListener protectionListener,
            GameplayEnvironmentWiring environment,
            EconomicWiring economic,
            BoxedWiring boxed,
            StrangerRealmsWiring strangerRealms,
            ChunkBlockWiring chunkBlockWiring,
            IslandMembershipService membershipService,
            IslandCacheEviction cacheEviction) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.protectionListener = Objects.requireNonNull(protectionListener, "protectionListener must not be null");
        this.environment = Objects.requireNonNull(environment, "environment must not be null");
        var chunkBlock = chunkBlockWiring.service();
        this.islandEdges = new com.uxplima.uxmskyblock.bukkit.boundary.IslandEdges(
                persistence.islandEdgePort(),
                config.wallConfig(),
                island -> chunkBlock.inMemory(island).isPresent());
        this.islandEdgeWalls = new com.uxplima.uxmskyblock.bukkit.boundary.IslandEdgeWalls(
                islandEdges,
                protectionListener,
                scheduler,
                new com.uxplima.uxmskyblock.bukkit.wall.WallPanels(config.wallConfig()),
                persistence.islandStoragePort()::findLocationByIslandId);
        var border = environment.boundaryListener();
        if (border != null) {
            border.useBorderFor(island ->
                    islandEdges.drawsBorder(island) && !boxed.service().isBoxed(island));
            border.leavePearlsOf(boxed.service()::isBoxed);
            islandEdges.whenChanged(island -> refreshTheBorderOn(island, border));
        }
        islandEdges.whenChanged(islandEdgeWalls::changed);
        cacheEviction.whenForgotten(islandEdgeWalls::forget);
        scheduler.async(() -> {
            try {
                int count = islandEdges.prime();
                LOGGER.fine(() -> count + " islands chose how their edge is drawn.");
            } catch (RuntimeException e) {
                LOGGER.log(java.util.logging.Level.WARNING, "How the islands draw their edges could not be read.", e);
            }
        });

        IslandSizeAllowance sizeAllowance = new IslandSizeAllowance(economic.upgradeService());
        this.borderService = new IslandBorderService(
                persistence.islandStoragePort(),
                islandId -> boxed.service()
                        .reach(islandId)
                        .orElseGet(() -> strangerRealms.claimRadius(islandId, sizeAllowance.applyAsInt(islandId))),
                persistence.islandMutationLock());
        boxed.whenBoxChanged(islandId -> borderService.applyAllowance(islandId).ifPresent(moved -> {
            protectionListener
                    .spatialIndex()
                    .indexIsland(moved.island(), moved.location().worldName());
            moveTheWalls(moved);
        }));
        java.util.function.Consumer<com.uxplima.uxmskyblock.core.domain.identity.IslandId> reread =
                islandId -> scheduler.async(() -> persistence
                        .islandMutationLock()
                        .inside(
                                islandId,
                                () -> persistence
                                        .islandStoragePort()
                                        .findIslandById(islandId)
                                        .ifPresent(protectionListener.spatialIndex()::refresh)));
        membershipService.whenMembersChanged(reread);
        membershipService.whenRolesChanged(reread);
        membershipService.whenMembersChanged(islandId -> {
            if (strangerRealms.service().isStranger(islandId)) {
                borderService.applyAllowance(islandId).ifPresent(moved -> {
                    protectionListener
                            .spatialIndex()
                            .indexIsland(moved.island(), moved.location().worldName());
                    redrawTheEdgeFor(moved);
                });
            }
        });
        economic.upgradeService().whenUpgraded((islandId, upgradeId, newTier) -> {
            if (!UpgradeId.SIZE.equals(upgradeId)) {
                return;
            }
            borderService.applyAllowance(islandId).ifPresent(moved -> {
                protectionListener
                        .spatialIndex()
                        .indexIsland(moved.island(), moved.location().worldName());
                redrawTheEdgeFor(moved);
            });
        });
    }

    private void redrawTheEdgeFor(IslandBorderService.Moved moved) {
        var unused = new com.uxplima.uxmskyblock.bukkit.boundary.IslandEdgeRedraw(
                        environment.boundaryService(), IslandEdgeWiring::whereTheyStand)
                .show(moved);
        moveTheWalls(moved);
    }

    private void moveTheWalls(IslandBorderService.Moved moved) {
        var after = moved.location().bounds();
        islandEdgeWalls.moved(
                moved.island().id(),
                moved.location().worldName(),
                com.uxplima.uxmskyblock.core.domain.island.IslandBounds.fromCenterAndRadius(
                        after.centerX(), after.centerZ(), moved.fromRadius()),
                after);
    }

    private void refreshTheBorderOn(
            com.uxplima.uxmskyblock.core.domain.identity.IslandId island, IslandBoundaryListener border) {
        for (org.bukkit.entity.Player online : org.bukkit.Bukkit.getOnlinePlayers()) {
            scheduler.onEntity(com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid.of(online.getUniqueId()), () -> {
                org.bukkit.Location at = online.getLocation();
                if (at != null
                        && protectionListener
                                .findIslandAt(at)
                                .map(found -> found.id().equals(island))
                                .orElse(false)) {
                    border.refresh(online);
                }
            });
        }
    }

    public com.uxplima.uxmskyblock.bukkit.boundary.IslandEdges islandEdges() {
        return islandEdges;
    }

    public com.uxplima.uxmskyblock.bukkit.boundary.IslandEdgeWalls islandEdgeWalls() {
        return islandEdgeWalls;
    }

    private static java.util.Optional<com.uxplima.uxmskyblock.bukkit.boundary.IslandEdgeRedraw.StandingAt>
            whereTheyStand(com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid playerUuid) {
        org.bukkit.entity.Player online = org.bukkit.Bukkit.getPlayer(playerUuid.value());
        if (online == null) {
            return java.util.Optional.empty();
        }
        org.bukkit.Location standing = online.getLocation();
        if (standing == null) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(new com.uxplima.uxmskyblock.bukkit.boundary.IslandEdgeRedraw.StandingAt(
                online.getWorld().getName(), standing.getBlockX(), standing.getBlockZ()));
    }
}
