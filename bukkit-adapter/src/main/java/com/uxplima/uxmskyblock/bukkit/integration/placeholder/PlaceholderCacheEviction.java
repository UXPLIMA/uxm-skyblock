package com.uxplima.uxmskyblock.bukkit.integration.placeholder;

import java.util.Objects;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlaceholderCacheEviction implements Listener {

    private final SkyblockPlaceholderExpansion expansion;

    public PlaceholderCacheEviction(SkyblockPlaceholderExpansion expansion) {
        this.expansion = Objects.requireNonNull(expansion, "expansion must not be null");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        expansion.invalidate(event.getPlayer().getUniqueId());
    }
}
