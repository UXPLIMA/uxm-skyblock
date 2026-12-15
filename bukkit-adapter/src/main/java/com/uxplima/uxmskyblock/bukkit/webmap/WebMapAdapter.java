package com.uxplima.uxmskyblock.bukkit.webmap;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface WebMapAdapter {

    void registerIslandMarker(IslandId islandId, String islandName, String worldName, double x, double y, double z);

    void updateIslandMarker(IslandId islandId, String islandName, String worldName, double x, double y, double z);

    void removeIslandMarker(IslandId islandId);

    String providerName();

    boolean isAvailable();
}
