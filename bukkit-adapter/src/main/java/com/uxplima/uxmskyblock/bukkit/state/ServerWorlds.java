package com.uxplima.uxmskyblock.bukkit.state;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.bukkit.Location;
import org.bukkit.World;

public final class ServerWorlds implements PlayerStates.Worlds {

    public interface Islands {
        boolean islandAt(String world, int x, int z);
    }

    private final Supplier<List<String>> presetWorlds;
    private final Supplier<String> islandWorld;
    private final Supplier<? extends Collection<String>> dimensionWorlds;
    private final Supplier<List<String>> islandWorlds;
    private final Islands islands;

    public ServerWorlds(
            Supplier<List<String>> presetWorlds,
            Supplier<String> islandWorld,
            Supplier<? extends Collection<String>> dimensionWorlds,
            Supplier<List<String>> islandWorlds,
            Islands islands) {
        this.presetWorlds = Objects.requireNonNull(presetWorlds, "presetWorlds must not be null");
        this.islandWorld = Objects.requireNonNull(islandWorld, "islandWorld must not be null");
        this.dimensionWorlds = Objects.requireNonNull(dimensionWorlds, "dimensionWorlds must not be null");
        this.islandWorlds = Objects.requireNonNull(islandWorlds, "islandWorlds must not be null");
        this.islands = Objects.requireNonNull(islands, "islands must not be null");
    }

    @Override
    public List<String> presetWorlds() {
        return presetWorlds.get();
    }

    @Override
    public String islandWorld() {
        return islandWorld.get();
    }

    @Override
    public Optional<String> homeOf(Location place) {
        World world = place.getWorld();
        if (world == null || !dimensionWorlds.get().contains(world.getName())) {
            return Optional.empty();
        }
        for (String home : islandWorlds.get()) {
            if (islands.islandAt(home, place.getBlockX(), place.getBlockZ())) {
                return Optional.of(home);
            }
        }
        return Optional.empty();
    }
}
