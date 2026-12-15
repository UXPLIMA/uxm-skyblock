package com.uxplima.uxmskyblock.core.application.brix;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.domain.brix.PlotSky;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class BrixSkies {

    private final BrixSkiesPort port;
    private final Map<IslandId, PlotSky> skies = new ConcurrentHashMap<>();

    public BrixSkies(BrixSkiesPort port) {
        this.port = Objects.requireNonNull(port, "port must not be null");
    }

    public int prime() {
        Map<IslandId, PlotSky> all = port.findAll();
        skies.putAll(all);
        return all.size();
    }

    public PlotSky of(IslandId islandId) {
        return skies.getOrDefault(islandId, PlotSky.WORLD);
    }

    public void set(IslandId islandId, PlotSky sky) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(sky, "sky must not be null");
        port.save(islandId, sky);
        if (sky.isWorld()) {
            skies.remove(islandId);
        } else {
            skies.put(islandId, sky);
        }
    }
}
