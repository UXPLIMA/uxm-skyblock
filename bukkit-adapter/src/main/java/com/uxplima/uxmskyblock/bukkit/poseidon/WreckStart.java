package com.uxplima.uxmskyblock.bukkit.poseidon;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;

import com.uxplima.uxmskyblock.bukkit.config.PoseidonConfiguration;
import com.uxplima.uxmskyblock.bukkit.schematic.IslandStart;
import com.uxplima.uxmskyblock.core.application.gamemode.CreationActionProvider;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import org.jspecify.annotations.Nullable;

public final class WreckStart implements CreationActionProvider<IslandStart> {

    private static final String CHEST_MARKER = "chest";

    private final String actionId;
    private final PoseidonConfiguration.Wreck wreck;
    private final WreckTemplates templates;
    private final ChestLoot loot;
    private final SchedulerPort scheduler;
    private final Seabed seabed;

    public record Seabed(int waterBelowStart, int sink, int thickness, java.util.Set<Material> floor) {

        public Seabed {
            floor = java.util.Set.copyOf(floor);
            if (sink < 0 || thickness < 1) {
                throw new IllegalArgumentException("a sink of at least 0 into a floor of at least 1");
            }
        }

        public static Seabed over(int waterBelowStart) {
            return new Seabed(waterBelowStart, 0, 1, java.util.Set.of());
        }
    }

    public WreckStart(
            String actionId,
            PoseidonConfiguration.Wreck wreck,
            PoseidonConfiguration.Ocean ocean,
            WreckTemplates templates,
            ChestLoot loot,
            SchedulerPort scheduler) {
        this(actionId, wreck, Seabed.over(ocean.depth()), templates, loot, scheduler);
    }

    public WreckStart(
            String actionId,
            PoseidonConfiguration.Wreck wreck,
            Seabed seabed,
            WreckTemplates templates,
            ChestLoot loot,
            SchedulerPort scheduler) {
        this.seabed = Objects.requireNonNull(seabed, "seabed must not be null");
        this.actionId = Objects.requireNonNull(actionId, "actionId must not be null");
        this.wreck = Objects.requireNonNull(wreck, "wreck must not be null");
        this.templates = Objects.requireNonNull(templates, "templates must not be null");
        this.loot = Objects.requireNonNull(loot, "loot must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
    }

    @Override
    public String actionId() {
        return actionId;
    }

    @Override
    public java.util.List<com.uxplima.uxmskyblock.core.application.gamemode.CreationReach> reach(IslandStart start) {
        int widest = 0;
        for (String key : wreck.templates()) {
            widest = Math.max(
                    widest,
                    templates
                            .load(key)
                            .map(template -> Math.max(template.sizeX(), template.sizeZ()))
                            .orElse(0));
        }
        return java.util.List.of(new com.uxplima.uxmskyblock.core.application.gamemode.CreationReach(
                start.world().getName(), wreck.distance() + widest));
    }

    @Override
    public void apply(IslandStart start) {
        if (wreck.templates().isEmpty() || wreck.count() < 1) {
            return;
        }
        Random random = new Random(start.islandId().value().getLeastSignificantBits() ^ actionId.hashCode());
        double turn = random.nextDouble() * Math.PI * 2;
        int floorY = start.y() - seabed.waterBelowStart() - seabed.sink();
        for (int laid = 0; laid < wreck.count(); laid++) {
            String key = wreck.templates().get(random.nextInt(wreck.templates().size()));
            long seed = random.nextLong();
            Optional<WreckTemplate> template = templates.load(key);
            if (template.isEmpty()) {
                continue;
            }
            double angle = turn + laid * Math.PI * 2 / wreck.count();
            int x = start.centerX()
                    + (int) Math.round(Math.cos(angle) * wreck.distance())
                    - template.get().sizeX() / 2;
            int z = start.centerZ()
                    + (int) Math.round(Math.sin(angle) * wreck.distance())
                    - template.get().sizeZ() / 2;
            lay(start, template.get(), x, floorY, z, seed);
        }
    }

    private void lay(IslandStart start, WreckTemplate template, int originX, int originY, int originZ, long seed) {
        World world = start.world();
        List<WreckTemplate.Piece> pieces = new ArrayList<>(template.pieces());
        pieces.sort(Comparator.comparingInt(WreckTemplate.Piece::y)
                .thenComparingInt(WreckTemplate.Piece::x)
                .thenComparingInt(WreckTemplate.Piece::z));
        Map<Long, List<Runnable>> byChunk = new HashMap<>();
        int chests = 0;
        int lowest = start.y() - seabed.waterBelowStart() - seabed.thickness();
        for (WreckTemplate.Piece piece : pieces) {
            if (originY + piece.y() < lowest) {
                continue;
            }
            BlockData data = blockOf(piece);
            if (data == null) {
                continue;
            }
            String loot = null;
            if (isContainer(data.getMaterial()) && !wreck.loot().isEmpty()) {
                loot = wreck.loot().get(chests % wreck.loot().size());
                chests++;
            }
            int x = originX + piece.x();
            int y = originY + piece.y();
            int z = originZ + piece.z();
            String lootKey = loot;
            long chestSeed = seed + chests;
            byChunk.computeIfAbsent(chunkKey(x >> 4, z >> 4), key -> new ArrayList<>())
                    .add(() -> place(world.getBlockAt(x, y, z), data, lootKey, chestSeed));
        }
        int centreX = start.centerX() >> 4;
        int centreZ = start.centerZ() >> 4;
        for (Map.Entry<Long, List<Runnable>> chunk : byChunk.entrySet()) {
            int chunkX = (int) (chunk.getKey() >> 32);
            int chunkZ = (int) (long) chunk.getKey();
            Runnable all = () -> chunk.getValue().forEach(Runnable::run);
            if (chunkX == centreX && chunkZ == centreZ) {
                all.run();
            } else {
                scheduler.onRegion(world.getName(), chunkX, chunkZ, all);
            }
        }
    }

    private static @Nullable BlockData blockOf(WreckTemplate.Piece piece) {
        if (piece.marker() != null) {
            return CHEST_MARKER.equals(piece.marker().trim()) ? Material.CHEST.createBlockData() : null;
        }
        Material type = piece.data().getMaterial();
        if (type.isAir()
                || type == Material.STRUCTURE_BLOCK
                || type == Material.STRUCTURE_VOID
                || type == Material.JIGSAW) {
            return null;
        }
        return piece.data();
    }

    private void place(Block block, BlockData data, @Nullable String lootKey, long seed) {
        Material there = block.getType();
        boolean water = there == Material.WATER;
        if (!there.isAir() && !water && !seabed.floor().contains(there)) {
            return;
        }
        BlockData laid = data.clone();
        if (laid instanceof Waterlogged waterlogged) {
            waterlogged.setWaterlogged(water);
        }
        block.setBlockData(laid, false);
        if (lootKey != null) {
            loot.give(block, lootKey, seed);
        }
    }

    private static boolean isContainer(Material type) {
        return type == Material.CHEST || type == Material.TRAPPED_CHEST || type == Material.BARREL;
    }

    private static long chunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
    }
}
