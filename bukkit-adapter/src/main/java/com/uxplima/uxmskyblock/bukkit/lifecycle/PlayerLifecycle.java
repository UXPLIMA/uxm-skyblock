package com.uxplima.uxmskyblock.bukkit.lifecycle;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import com.uxplima.uxmskyblock.bukkit.arrival.Arrival;
import com.uxplima.uxmskyblock.bukkit.arrival.ArrivalCause;
import com.uxplima.uxmskyblock.bukkit.arrival.ArrivalObserver;
import com.uxplima.uxmskyblock.core.application.lifecycle.LifecycleService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.lifecycle.LifecycleEffect;
import com.uxplima.uxmskyblock.core.domain.lifecycle.LifecycleEvent;

public final class PlayerLifecycle implements Listener, ArrivalObserver {

    private static final Logger LOGGER = Logger.getLogger(PlayerLifecycle.class.getName());

    private final LifecycleService service;
    private final SchedulerPort scheduler;
    private final Function<UUID, Optional<ProfileId>> activeProfile;
    private final Set<UUID> respawnAtSpawn = ConcurrentHashMap.newKeySet();

    public PlayerLifecycle(
            LifecycleService service, SchedulerPort scheduler, Function<UUID, Optional<ProfileId>> activeProfile) {
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.activeProfile = Objects.requireNonNull(activeProfile, "activeProfile must not be null");
    }

    public void happened(LifecycleEvent event, PlayerUuid player, ProfileId profile) {
        Set<LifecycleEffect> effects;
        try {
            effects = service.owe(event, player, profile);
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, e, () -> "Could not record what a " + event + " owes " + player + ".");
            return;
        }
        Player online = Bukkit.getPlayer(player.value());
        if (!effects.isEmpty() && online != null) {
            scheduler.onEntity(player, () -> pay(online, effects));
        }
    }

    public void onSessionActive(Player player) {
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());
        Optional<ProfileId> profile = activeProfile.apply(player.getUniqueId());
        scheduler.async(() -> {
            try {
                profile.ifPresent(service::learn);
                Set<LifecycleEffect> owed = service.owed(playerUuid);
                if (!owed.isEmpty()) {
                    scheduler.onEntity(playerUuid, () -> pay(player, owed));
                }
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, e, () -> "Could not read what " + player.getName() + " is owed.");
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Optional<ProfileId> profile = activeProfile.apply(player.getUniqueId());
        if (profile.isEmpty()) {
            return;
        }
        Set<LifecycleEffect> effects = service.onDeath(profile.get());
        if (effects.contains(LifecycleEffect.KEEP_INVENTORY)) {
            event.setKeepInventory(true);
            event.getDrops().clear();
        }
        if (effects.contains(LifecycleEffect.KEEP_EXPERIENCE)) {
            event.setKeepLevel(true);
            event.setDroppedExp(0);
        }
        if (effects.contains(LifecycleEffect.CLEAR_INVENTORY)) {
            event.setKeepInventory(false);
            event.getDrops().clear();
        }
        if (effects.contains(LifecycleEffect.RESET_EXPERIENCE)) {
            event.setKeepLevel(false);
            event.setDroppedExp(0);
            event.setNewExp(0);
            event.setNewLevel(0);
            event.setNewTotalExp(0);
        }
        if (effects.contains(LifecycleEffect.CLEAR_ENDER_CHEST)) {
            player.getEnderChest().clear();
        }
        if (effects.contains(LifecycleEffect.SEND_TO_SPAWN)) {
            respawnAtSpawn.add(player.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        if (respawnAtSpawn.remove(event.getPlayer().getUniqueId())) {
            event.setRespawnLocation(spawn());
        }
    }

    @Override
    public void arrived(Arrival arrival) {
        if (arrival.cause() == ArrivalCause.RESPAWN
                && respawnAtSpawn.remove(arrival.player().getUniqueId())) {
            var unused = arrival.player().teleportAsync(spawn());
        }
    }

    void pay(Player player, Set<LifecycleEffect> effects) {
        if (!player.isOnline()) {
            return;
        }
        if (effects.contains(LifecycleEffect.CLEAR_INVENTORY)) {
            player.getInventory().clear();
        }
        if (effects.contains(LifecycleEffect.CLEAR_ENDER_CHEST)) {
            player.getEnderChest().clear();
        }
        if (effects.contains(LifecycleEffect.RESET_EXPERIENCE)) {
            player.setExp(0.0f);
            player.setLevel(0);
            player.setTotalExperience(0);
        }
        if (effects.contains(LifecycleEffect.SEND_TO_SPAWN)) {
            var unused = player.teleportAsync(spawn());
        }
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());
        scheduler.async(() -> service.settle(playerUuid, effects));
    }

    private static Location spawn() {
        return Bukkit.getWorlds().getFirst().getSpawnLocation();
    }
}
