package com.uxplima.uxmskyblock.bukkit.oneblock;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

import org.bukkit.World;
import org.bukkit.block.Biome;

import com.uxplima.uxmskyblock.bukkit.config.OneBlockBiome;
import com.uxplima.uxmskyblock.bukkit.config.OneBlockConfiguration;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;

public final class OneBlockBiomes {

    interface Resend {
        void chunk(World world, int chunkX, int chunkZ);
    }

    private static final int CELL = 4;

    private final Supplier<OneBlockConfiguration> config;
    private final SchedulerPort scheduler;
    private final Function<IslandId, Optional<Island>> islands;
    private final Resend resend;

    OneBlockBiomes(
            Supplier<OneBlockConfiguration> config,
            SchedulerPort scheduler,
            Function<IslandId, Optional<Island>> islands,
            Resend resend) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.islands = Objects.requireNonNull(islands, "islands must not be null");
        this.resend = Objects.requireNonNull(resend, "resend must not be null");
    }

    public OneBlockBiomes(
            Supplier<OneBlockConfiguration> config,
            SchedulerPort scheduler,
            Function<IslandId, Optional<Island>> islands) {
        this(config, scheduler, islands, OneBlockBiomes::refresh);
    }

    public void paint(IslandId islandId, World world, int x, int z, String phase) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        if (config.get().biomeOf(phase).isEmpty()) {
            return;
        }
        scheduler.async(() -> islands.apply(islandId).ifPresent(island -> began(island, world, x, z, phase)));
    }

    public void began(Island island, World world, int x, int z, String phase) {
        Objects.requireNonNull(island, "island must not be null");
        Objects.requireNonNull(world, "world must not be null");
        config.get().biomeOf(phase).ifPresent(biome -> paint(island.bounds(), world, x, z, biome));
    }

    private void paint(IslandBounds bounds, World world, int x, int z, OneBlockBiome written) {
        int minX = written.wholeIsland() ? bounds.minX() : x - written.radius();
        int maxX = written.wholeIsland() ? bounds.maxX() : x + written.radius();
        int minZ = written.wholeIsland() ? bounds.minZ() : z - written.radius();
        int maxZ = written.wholeIsland() ? bounds.maxZ() : z + written.radius();
        Biome biome = written.biome();
        for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++) {
            for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++) {
                int cx = chunkX;
                int cz = chunkZ;
                scheduler.onRegion(world.getName(), cx, cz, () -> {
                    int fromX = Math.max(minX, cx << 4);
                    int toX = Math.min(maxX, (cx << 4) + 15);
                    int fromZ = Math.max(minZ, cz << 4);
                    int toZ = Math.min(maxZ, (cz << 4) + 15);
                    for (int bx = Math.floorDiv(fromX, CELL) * CELL; bx <= toX; bx += CELL) {
                        for (int bz = Math.floorDiv(fromZ, CELL) * CELL; bz <= toZ; bz += CELL) {
                            for (int by = world.getMinHeight(); by < world.getMaxHeight(); by += CELL) {
                                world.setBiome(bx, by, bz, biome);
                            }
                        }
                    }
                    resend.chunk(world, cx, cz);
                });
            }
        }
    }

    @SuppressWarnings("deprecation")
    private static void refresh(World world, int chunkX, int chunkZ) {
        world.refreshChunk(chunkX, chunkZ);
    }
}
