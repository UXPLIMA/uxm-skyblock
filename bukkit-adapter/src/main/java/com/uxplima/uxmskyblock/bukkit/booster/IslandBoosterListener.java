package com.uxplima.uxmskyblock.bukkit.booster;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import com.uxplima.uxmskyblock.bukkit.config.BoosterConfiguration;
import com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator;
import com.uxplima.uxmskyblock.core.application.booster.IslandBoosterService;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.booster.BoosterCategory;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandMember;
import org.jspecify.annotations.Nullable;

public final class IslandBoosterListener implements Listener {

    private final IslandStoragePort islandStoragePort;
    private final IslandBoosterService boosterService;
    private final BoosterConfiguration configuration;
    private final @Nullable PlayerSessionCoordinator sessionCoordinator;
    private final SchedulerPort schedulerPort;

    private final Clock clock;
    private final Map<UUID, CachedIsland> playerIslandCache = new ConcurrentHashMap<>();

    private final Set<UUID> resolving = ConcurrentHashMap.newKeySet();

    private record CachedIsland(IslandId islandId, Instant readAt) {
        boolean isFreshAt(Instant now, Duration ttl) {
            return fresh(readAt, now, ttl);
        }
    }

    private static boolean fresh(Instant readAt, Instant now, Duration ttl) {
        return !ttl.isZero() && !readAt.plus(ttl).isBefore(now);
    }

    private final Map<MultiplierKey, CachedMultiplier> multiplierCache = new ConcurrentHashMap<>();

    private final Set<MultiplierKey> refreshing = ConcurrentHashMap.newKeySet();

    private record MultiplierKey(IslandId islandId, BoosterCategory category) {}

    private record CachedMultiplier(double value, Instant readAt) {
        boolean isFreshAt(Instant now, Duration ttl) {
            return fresh(readAt, now, ttl);
        }
    }

    public IslandBoosterListener(
            IslandStoragePort islandStoragePort,
            IslandBoosterService boosterService,
            BoosterConfiguration configuration,
            @Nullable PlayerSessionCoordinator sessionCoordinator,
            SchedulerPort schedulerPort,
            Clock clock) {
        this.islandStoragePort = Objects.requireNonNull(islandStoragePort, "islandStoragePort must not be null");
        this.boosterService = Objects.requireNonNull(boosterService, "boosterService must not be null");
        this.configuration = Objects.requireNonNull(configuration, "configuration must not be null");
        this.sessionCoordinator = sessionCoordinator;
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public IslandBoosterListener(
            IslandStoragePort islandStoragePort,
            IslandBoosterService boosterService,
            BoosterConfiguration configuration,
            @Nullable PlayerSessionCoordinator sessionCoordinator,
            SchedulerPort schedulerPort) {
        this(islandStoragePort, boosterService, configuration, sessionCoordinator, schedulerPort, Clock.systemUTC());
    }

    public void onSessionActive(Player player) {
        if (!configuration.pauseWhenEmpty()) {
            return;
        }

        UUID playerUuid = player.getUniqueId();
        Runnable task = () -> {
            findIslandIdForPlayer(playerUuid).ifPresent(islandId -> {
                playerIslandCache.put(playerUuid, new CachedIsland(islandId, clock.instant()));
                boosterService.followOccupancy(
                        islandId, () -> countOnlineIslandMembers(islandId, null), clock.instant());
            });
        };

        schedulerPort.async(task);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (!configuration.pauseWhenEmpty()) {
            return;
        }

        leftIsland(event.getPlayer().getUniqueId());
    }

    public void onProfileLeft(Player player, ProfileId left) {
        if (!configuration.pauseWhenEmpty()) {
            return;
        }
        leftIsland(player.getUniqueId());
    }

    private void leftIsland(UUID playerUuid) {
        Runnable task = () -> {
            CachedIsland remembered = playerIslandCache.get(playerUuid);
            IslandId islandId = remembered == null ? null : remembered.islandId();
            if (islandId == null) {
                islandId = findIslandIdForPlayer(playerUuid).orElse(null);
            }
            if (islandId != null) {
                IslandId island = islandId;
                boosterService.followOccupancy(
                        island, () -> countOnlineIslandMembers(island, playerUuid), clock.instant());
            }
            invalidatePlayer(playerUuid);
        };

        schedulerPort.async(task);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        if (event.getDroppedExp() <= 0) {
            return;
        }

        Player killer = event.getEntity().getKiller();
        if (killer == null
                && event.getDamageSource() != null
                && event.getDamageSource().getCausingEntity() instanceof Player p) {
            killer = p;
        }
        if (killer == null) {
            return;
        }

        UUID killerUuid = killer.getUniqueId();
        CachedIsland remembered = playerIslandCache.get(killerUuid);
        if (remembered == null) {
            resolveIslandLater(killerUuid);
            return;
        }
        if (!remembered.isFreshAt(clock.instant(), configuration.multiplierCacheTtl())) {
            resolveIslandLater(killerUuid);
        }
        IslandId islandId = remembered.islandId();

        double multiplier = cachedMultiplier(islandId, BoosterCategory.MOB_EXP);
        if (multiplier > 1.0) {
            int originalExp = event.getDroppedExp();
            int boostedExp = (int) Math.round(originalExp * multiplier);
            event.setDroppedExp(boostedExp);
        }
    }

    public double cachedMultiplier(IslandId islandId, BoosterCategory category) {
        MultiplierKey key = new MultiplierKey(islandId, category);
        Instant now = clock.instant();
        CachedMultiplier cached = multiplierCache.get(key);
        if (cached != null && cached.isFreshAt(now, configuration.multiplierCacheTtl())) {
            return cached.value();
        }
        refreshLater(key);
        return cached != null ? cached.value() : 1.0;
    }

    private double refreshNow(MultiplierKey key) {
        double value = boosterService.getEffectiveMultiplier(key.islandId(), key.category(), clock.instant());
        multiplierCache.put(key, new CachedMultiplier(value, clock.instant()));
        return value;
    }

    private void refreshLater(MultiplierKey key) {
        if (!refreshing.add(key)) {
            return;
        }
        schedulerPort.async(() -> {
            try {
                refreshNow(key);
            } finally {
                refreshing.remove(key);
            }
        });
    }

    private void resolveIslandLater(UUID playerUuid) {
        if (!resolving.add(playerUuid)) {
            return;
        }
        Runnable task = () -> {
            try {
                Optional<IslandId> found = findIslandIdForPlayer(playerUuid);
                if (found.isEmpty()) {
                    playerIslandCache.remove(playerUuid);
                    return;
                }
                playerIslandCache.put(playerUuid, new CachedIsland(found.get(), clock.instant()));
                refreshLater(new MultiplierKey(found.get(), BoosterCategory.MOB_EXP));
            } finally {
                resolving.remove(playerUuid);
            }
        };
        schedulerPort.async(task);
    }

    public void invalidatePlayer(UUID playerUuid) {
        CachedIsland remembered = playerIslandCache.remove(playerUuid);
        if (remembered != null) {
            multiplierCache.keySet().removeIf(key -> key.islandId().equals(remembered.islandId()));
        }
    }

    public Optional<IslandId> findIslandIdForPlayer(UUID playerUuid) {
        if (sessionCoordinator == null) {
            return Optional.empty();
        }
        Optional<ProfileId> optProfile = sessionCoordinator.activeProfile(playerUuid);
        if (optProfile.isEmpty()) {
            return Optional.empty();
        }
        return islandStoragePort.findIslandIdByProfileId(optProfile.get());
    }

    public int countOnlineIslandMembers(IslandId islandId, @Nullable UUID excludingPlayerUuid) {
        Optional<Island> optIsland = islandStoragePort.findIslandById(islandId);
        if (optIsland.isEmpty()) {
            return 0;
        }

        Island island = optIsland.get();
        int count = 0;

        UUID ownerUuid = island.ownerPlayerUuid().value();
        if (!ownerUuid.equals(excludingPlayerUuid) && Bukkit.getPlayer(ownerUuid) != null) {
            count++;
        }

        for (IslandMember member : island.members().values()) {
            UUID memberUuid = member.playerUuid().value();
            if (!memberUuid.equals(ownerUuid) && !memberUuid.equals(excludingPlayerUuid)) {
                if (Bukkit.getPlayer(memberUuid) != null) {
                    count++;
                }
            }
        }

        return count;
    }

    public Clock clock() {
        return clock;
    }
}
