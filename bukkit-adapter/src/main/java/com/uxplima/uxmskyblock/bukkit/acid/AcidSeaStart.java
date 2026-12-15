package com.uxplima.uxmskyblock.bukkit.acid;

import java.util.Objects;
import java.util.SplittableRandom;
import java.util.logging.Logger;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.BubbleColumn;

import com.uxplima.uxmskyblock.bukkit.config.AcidIslandConfiguration;
import com.uxplima.uxmskyblock.bukkit.schematic.IslandStart;
import com.uxplima.uxmskyblock.core.application.acid.AcidIslandService;
import com.uxplima.uxmskyblock.core.application.gamemode.CreationActionProvider;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;

public final class AcidSeaStart implements CreationActionProvider<IslandStart> {

    public static final String ACTION = "uxm:acid-sea";

    public static final Material VENT = Material.MAGMA_BLOCK;

    public static final Material GEYSER = Material.SOUL_SAND;

    private static final Logger LOGGER = Logger.getLogger(AcidSeaStart.class.getName());

    @FunctionalInterface
    public interface Resend {
        void chunk(World world, int chunkX, int chunkZ);
    }

    private static final int CELL = 4;

    private final AcidIslandService service;
    private final SchedulerPort scheduler;
    private final AcidIslandConfiguration.Sea sea;
    private final @org.jspecify.annotations.Nullable Biome biome;
    private final Resend resend;
    private final java.util.List<CreationActionProvider<IslandStart>> buried;

    public AcidSeaStart(AcidIslandService service, SchedulerPort scheduler, AcidIslandConfiguration.Sea sea) {
        this(service, scheduler, sea, null, (world, chunkX, chunkZ) -> {}, java.util.List.of());
    }

    public AcidSeaStart(
            AcidIslandService service,
            SchedulerPort scheduler,
            AcidIslandConfiguration.Sea sea,
            @org.jspecify.annotations.Nullable Biome biome,
            Resend resend,
            java.util.List<CreationActionProvider<IslandStart>> buried) {
        this.buried = java.util.List.copyOf(buried);
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.sea = Objects.requireNonNull(sea, "sea must not be null");
        this.biome = biome;
        this.resend = Objects.requireNonNull(resend, "resend must not be null");
    }

    @Override
    public String actionId() {
        return ACTION;
    }

    @Override
    public java.util.List<com.uxplima.uxmskyblock.core.application.gamemode.CreationReach> reach(IslandStart start) {
        java.util.List<com.uxplima.uxmskyblock.core.application.gamemode.CreationReach> reach =
                new java.util.ArrayList<>();
        reach.add(new com.uxplima.uxmskyblock.core.application.gamemode.CreationReach(
                start.world().getName(), sea.radius()));
        buried.forEach(structure -> reach.addAll(structure.reach(start)));
        return reach;
    }

    public static java.util.List<CreationActionProvider<IslandStart>> buried(
            AcidIslandConfiguration.Sea sea,
            AcidIslandConfiguration.Buried written,
            com.uxplima.uxmskyblock.bukkit.poseidon.WreckTemplates templates,
            com.uxplima.uxmskyblock.bukkit.poseidon.ChestLoot loot,
            SchedulerPort scheduler) {
        java.util.Set<Material> floor = new java.util.HashSet<>();
        SeaBed.read(sea.bed(), floorOf(sea)).forEach(weighted -> floor.add(weighted.block()));
        floor.add(floorOf(sea));
        var seabed = new com.uxplima.uxmskyblock.bukkit.poseidon.WreckStart.Seabed(
                sea.belowIsland() + sea.depth() - 1, written.sink(), sea.bed().thickness(), floor);
        java.util.List<CreationActionProvider<IslandStart>> laid = new java.util.ArrayList<>();
        new java.util.TreeMap<>(written.groups())
                .forEach((name, group) -> laid.add(new com.uxplima.uxmskyblock.bukkit.poseidon.WreckStart(
                        ACTION + "/" + name, group, seabed, templates, loot, scheduler)));
        return laid;
    }

    public void layOpen(World world, int chunkX, int chunkZ, int surface) {
        long seed = world.getSeed();
        SeaBed bed = new SeaBed(
                SeaBed.read(sea.bed(), floorOf(sea)), Math.min(sea.bed().mounds(), sea.depth() - 1), seed);
        int fromX = chunkX << 4;
        int fromZ = chunkZ << 4;
        fill(world, fromX, fromX + 15, fromZ, fromZ + 15, surface, bed, seed);
        if (biome != null) {
            paint(world, fromX, fromX + 15, fromZ, fromZ + 15, surface, biome);
        }
    }

    private static Material floorOf(AcidIslandConfiguration.Sea sea) {
        Material floor = Material.matchMaterial(sea.floor());
        return floor == null || !floor.isBlock() || floor.hasGravity() ? Material.SANDSTONE : floor;
    }

    @Override
    public void apply(IslandStart start) {
        int surface = start.y() - sea.belowIsland();
        service.add(start.islandId(), surface);
        Material floor = Material.matchMaterial(sea.floor());
        if (floor == null || !floor.isBlock() || floor.hasGravity()) {
            LOGGER.warning(() -> "modules/acidisland.conf names the floor '" + sea.floor()
                    + "', which is no block or one that falls. The sea stands on sandstone.");
            floor = Material.SANDSTONE;
        }
        World world = start.world();
        int minX = start.centerX() - sea.radius();
        int maxX = start.centerX() + sea.radius();
        int minZ = start.centerZ() - sea.radius();
        int maxZ = start.centerZ() + sea.radius();
        long seed = start.islandId().value().getMostSignificantBits()
                ^ start.islandId().value().getLeastSignificantBits();
        SeaBed bed =
                new SeaBed(SeaBed.read(sea.bed(), floor), Math.min(sea.bed().mounds(), sea.depth() - 1), seed);
        for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++) {
            for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++) {
                int fromX = Math.max(minX, chunkX << 4);
                int toX = Math.min(maxX, (chunkX << 4) + 15);
                int fromZ = Math.max(minZ, chunkZ << 4);
                int toZ = Math.min(maxZ, (chunkZ << 4) + 15);
                int cx = chunkX;
                int cz = chunkZ;
                scheduler.onRegion(world.getName(), chunkX, chunkZ, () -> {
                    fill(world, fromX, toX, fromZ, toZ, surface, bed, seed);
                    if (biome != null) {
                        paint(world, fromX, toX, fromZ, toZ, surface, biome);
                        resend.chunk(world, cx, cz);
                    }
                });
            }
        }
        buried.forEach(structure -> structure.apply(start));
    }

    private void fill(World world, int fromX, int toX, int fromZ, int toZ, int surface, SeaBed bed, long seed) {
        int bottom = surface - sea.depth() + 1;
        for (int x = fromX; x <= toX; x++) {
            for (int z = fromZ; z <= toZ; z++) {
                Material block = bed.blockAt(x, z);
                int rise = bed.riseAt(x, z);
                boolean open = true;
                for (int layer = 1; layer <= sea.bed().thickness(); layer++) {
                    open &= setIfAir(world.getBlockAt(x, bottom - layer, z), block);
                }
                for (int y = bottom; y < bottom + rise; y++) {
                    open &= setIfAir(world.getBlockAt(x, y, z), block);
                }
                for (int y = bottom + rise; y <= surface; y++) {
                    open &= setIfAir(world.getBlockAt(x, y, z), Material.WATER);
                }
                if (open && rise == 0) {
                    feature(world, x, z, bottom, surface, seed);
                }
            }
        }
    }

    private void paint(World world, int fromX, int toX, int fromZ, int toZ, int surface, Biome painted) {
        int floor = surface - sea.depth();
        for (int x = Math.floorDiv(fromX + CELL - 1, CELL) * CELL; x <= toX; x += CELL) {
            for (int z = Math.floorDiv(fromZ + CELL - 1, CELL) * CELL; z <= toZ; z += CELL) {
                if (!isSea(world.getBlockAt(x, surface, z).getType())) {
                    continue;
                }
                for (int y = Math.floorDiv(floor, CELL) * CELL; y < world.getMaxHeight(); y += CELL) {
                    world.setBiome(x, y, z, painted);
                }
            }
        }
    }

    private static boolean isSea(Material type) {
        return type == Material.WATER || type == Material.BUBBLE_COLUMN;
    }

    private void feature(World world, int x, int z, int bottom, int surface, long seed) {
        double roll = new SplittableRandom(seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL)).nextDouble();
        boolean vent = roll < sea.vents().chance();
        if (!vent && roll >= sea.vents().chance() + sea.geyserChance()) {
            return;
        }
        world.getBlockAt(x, bottom - 1, z).setType(vent ? VENT : GEYSER, false);
        BubbleColumn column = (BubbleColumn) Material.BUBBLE_COLUMN.createBlockData();
        column.setDrag(vent);
        for (int y = bottom; y <= surface; y++) {
            world.getBlockAt(x, y, z).setBlockData(column, false);
        }
    }

    private static boolean setIfAir(Block block, Material material) {
        if (block.getType().isAir()) {
            block.setType(material, false);
            return true;
        }
        return false;
    }
}
