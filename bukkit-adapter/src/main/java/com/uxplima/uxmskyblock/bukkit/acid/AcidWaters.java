package com.uxplima.uxmskyblock.bukkit.acid;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import org.bukkit.Location;
import org.bukkit.World;

import com.uxplima.uxmskyblock.bukkit.config.AcidIslandConfiguration;
import com.uxplima.uxmskyblock.bukkit.listener.IslandProtectionListener;
import com.uxplima.uxmskyblock.core.application.acid.AcidIslandService;
import com.uxplima.uxmskyblock.core.domain.island.Island;

final class AcidWaters {

    private final AcidIslandService service;
    private final IslandProtectionListener islands;
    private final AcidIslandConfiguration.Between between;

    AcidWaters(AcidIslandService service, IslandProtectionListener islands, AcidIslandConfiguration.Between between) {
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.islands = Objects.requireNonNull(islands, "islands must not be null");
        this.between = Objects.requireNonNull(between, "between must not be null");
    }

    OptionalInt surface(Location at) {
        Optional<Island> island = islands.findIslandAt(at);
        if (island.isPresent()) {
            OptionalInt level = service.seaLevel(island.get().id());
            if (level.isPresent()) {
                return level;
            }
        }
        World world = at.getWorld();
        return world != null && between.runsThrough(world.getName())
                ? OptionalInt.of(between.surface())
                : OptionalInt.empty();
    }

    boolean acid(Location at) {
        return surface(at).isPresent();
    }

    boolean openSea(World world) {
        return between.runsThrough(world.getName());
    }

    AcidIslandConfiguration.Between between() {
        return between;
    }
}
