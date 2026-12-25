package com.uxplima.uxmskyblock.bukkit.world;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.World;
import org.bukkit.generator.ChunkGenerator;

import org.jspecify.annotations.Nullable;

public final class IslandWorldCheck {

    public enum State {
        FINE,
        MISSING,
        TERRAIN
    }

    private IslandWorldCheck() {}

    public static State of(@Nullable World world) {
        if (world == null) {
            return State.MISSING;
        }
        ChunkGenerator generator = world.getGenerator();
        return generator instanceof VoidIslandGenerator ? State.FINE : State.TERRAIN;
    }

    public static Optional<String> warningFor(String worldName, @Nullable World world, String pluginName) {
        Objects.requireNonNull(worldName, "worldName must not be null");
        Objects.requireNonNull(pluginName, "pluginName must not be null");
        if (world == null) {
            return Optional.of("The island world '" + worldName + "' is not loaded, so no island can be made."
                    + " Name a loaded world as network.world-name in config.conf.");
        }
        ChunkGenerator generator = world.getGenerator();
        if (!(generator instanceof VoidIslandGenerator)) {
            return Optional.of("The island world '" + worldName + "' is generated terrain, so islands will be"
                    + " placed into hills and caves. Give it the island generator in bukkit.yml before the world"
                    + " is first made:\nworlds:\n  " + worldName + ":\n    generator: " + pluginName);
        }
        return Optional.empty();
    }
}
