package com.uxplima.uxmskyblock.core.application.brix;

import java.util.Map;

import com.uxplima.uxmskyblock.core.domain.brix.PlotSky;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface BrixSkiesPort {

    Map<IslandId, PlotSky> findAll();

    void save(IslandId islandId, PlotSky sky);
}
