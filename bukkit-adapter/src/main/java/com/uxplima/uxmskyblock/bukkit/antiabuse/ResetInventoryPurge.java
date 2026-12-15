package com.uxplima.uxmskyblock.bukkit.antiabuse;

import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.core.application.antiabuse.IslandAntiAbuseService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public final class ResetInventoryPurge {

    private static final Logger LOGGER = Logger.getLogger(ResetInventoryPurge.class.getName());

    private final IslandAntiAbuseService antiAbuse;
    private final SchedulerPort scheduler;

    public ResetInventoryPurge(IslandAntiAbuseService antiAbuse, SchedulerPort scheduler) {
        this.antiAbuse = Objects.requireNonNull(antiAbuse, "antiAbuse must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
    }

    public void onSessionActive(Player player) {
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());
        scheduler.async(() -> {
            try {
                if (antiAbuse.isInventoryPurgeOwed(playerUuid)) {
                    scheduler.onEntity(playerUuid, () -> purgeAndSettle(antiAbuse, scheduler, player));
                }
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, "Could not read whether " + player.getName() + " owes a purge", e);
            }
        });
    }

    public static void purgeAndSettle(IslandAntiAbuseService antiAbuse, SchedulerPort scheduler, Player player) {
        if (!player.isOnline()) {
            return;
        }
        player.getInventory().clear();
        player.getEnderChest().clear();
        player.setExp(0.0f);
        player.setLevel(0);
        player.setTotalExperience(0);
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());
        scheduler.async(() -> antiAbuse.settleInventoryPurge(playerUuid));
    }
}
