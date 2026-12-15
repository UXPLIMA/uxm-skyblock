package com.uxplima.uxmskyblock.bukkit.webmap;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class NoOpWebMapAdapter implements WebMapAdapter {

    public static final NoOpWebMapAdapter INSTANCE = new NoOpWebMapAdapter();

    private NoOpWebMapAdapter() {}

    @Override
    public void registerIslandMarker(
            IslandId islandId, String islandName, String worldName, double x, double y, double z) {}

    @Override
    public void updateIslandMarker(
            IslandId islandId, String islandName, String worldName, double x, double y, double z) {}

    @Override
    public void removeIslandMarker(IslandId islandId) {}

    @Override
    public String providerName() {
        return "NONE";
    }

    @Override
    public boolean isAvailable() {
        return false;
    }
}
