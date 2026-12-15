package com.uxplima.uxmskyblock.bukkit.grid;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import com.uxplima.uxmskyblock.bukkit.config.SkyGridConfiguration;
import com.uxplima.uxmskyblock.bukkit.poseidon.WreckTemplate;
import com.uxplima.uxmskyblock.bukkit.poseidon.WreckTemplates;
import com.uxplima.uxmskyblock.bukkit.schematic.IslandStart;
import com.uxplima.uxmskyblock.core.application.gamemode.CreationActionProvider;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.grid.GridLayout;
import com.uxplima.uxmskyblock.core.domain.grid.GridPalette;

public final class SkyGridStart implements CreationActionProvider<IslandStart> {

    public static final String ACTION = "uxm:skygrid";

    private static final long STRUCTURES = 0x6A1DL;

    private static final Logger LOGGER = Logger.getLogger(SkyGridStart.class.getName());

    private final SchedulerPort scheduler;
    private final SkyGridConfiguration config;
    private final Map<String, Optional<Material>> known = new ConcurrentHashMap<>();
    private final Set<String> warned = ConcurrentHashMap.newKeySet();
    private final WreckTemplates templates;
    private final ChestTable loot;

    @FunctionalInterface
    public interface ChestTable {
        boolean fill(Inventory inventory, String table, java.util.Random random, Location at);
    }

    public SkyGridStart(SchedulerPort scheduler, SkyGridConfiguration config) {
        this(scheduler, config, key -> Optional.empty(), (inventory, table, random, at) -> false);
    }

    public SkyGridStart(
            SchedulerPort scheduler, SkyGridConfiguration config, WreckTemplates templates, ChestTable loot) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.templates = Objects.requireNonNull(templates, "templates must not be null");
        this.loot = Objects.requireNonNull(loot, "loot must not be null");
    }

    public java.util.List<String> templateKeys() {
        return config.palettes().values().stream()
                .flatMap(palette -> palette.structures().stream())
                .map(SkyGridConfiguration.Mini::template)
                .distinct()
                .toList();
    }

    @Override
    public String actionId() {
        return ACTION;
    }

    @Override
    public java.util.List<com.uxplima.uxmskyblock.core.application.gamemode.CreationReach> reach(IslandStart start) {
        return java.util.List.of(new com.uxplima.uxmskyblock.core.application.gamemode.CreationReach(
                start.world().getName(), config.layout().radius()));
    }

    @Override
    public void apply(IslandStart start) {
        World world = start.world();
        SkyGridConfiguration.Palette palette = config.palette(dimensionOf(world));
        GridLayout layout = config.layout();
        long seed = start.islandId().value().getMostSignificantBits()
                ^ start.islandId().value().getLeastSignificantBits();
        setIfAir(
                world.getBlockAt(start.centerX(), start.y(), start.centerZ()),
                material(config.spawnBlock()).orElse(Material.GRASS_BLOCK));
        int minX = start.centerX() - layout.radius();
        int maxX = start.centerX() + layout.radius();
        int minZ = start.centerZ() - layout.radius();
        int maxZ = start.centerZ() + layout.radius();
        for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++) {
            for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++) {
                int fromX = Math.max(minX, chunkX << 4);
                int toX = Math.min(maxX, (chunkX << 4) + 15);
                int fromZ = Math.max(minZ, chunkZ << 4);
                int toZ = Math.min(maxZ, (chunkZ << 4) + 15);
                scheduler.onRegion(
                        world.getName(),
                        chunkX,
                        chunkZ,
                        () -> fill(world, start, palette, seed, fromX, toX, fromZ, toZ));
            }
        }
    }

    private void fill(
            World world,
            IslandStart start,
            SkyGridConfiguration.Palette palette,
            long seed,
            int fromX,
            int toX,
            int fromZ,
            int toZ) {
        GridLayout layout = config.layout();
        int cx = start.centerX();
        int cy = start.y();
        int cz = start.centerZ();
        paint(world, palette, cy, fromX, toX, fromZ, toZ);
        for (int dx = layout.alignUp(fromX - cx); dx <= toX - cx; dx += layout.spacing()) {
            for (int dz = layout.alignUp(fromZ - cz); dz <= toZ - cz; dz += layout.spacing()) {
                for (int dy = layout.alignUp(-layout.below()); dy <= layout.above(); dy += layout.spacing()) {
                    if ((dx == 0 && dy == 0 && dz == 0) || !layout.isNode(dx, dy, dz)) {
                        continue;
                    }
                    long node =
                            seed ^ (dx * 0x9E3779B97F4A7C15L) ^ (dy * 0xBF58476D1CE4E5B9L) ^ (dz * 0x94D049BB133111EBL);
                    SplittableRandom random = new SplittableRandom(node);
                    Block block = world.getBlockAt(cx + dx, cy + dy, cz + dz);
                    if (!block.getType().isAir()) {
                        continue;
                    }
                    SplittableRandom rare = new SplittableRandom(node ^ STRUCTURES);
                    if (built(block, palette, rare, fromX, toX, fromZ, toZ)) {
                        continue;
                    }
                    Material material = pick(palette.blocks(), random);
                    block.setType(material, false);
                    dress(block, material, palette, random);
                }
            }
        }
    }

    private void dress(Block block, Material material, SkyGridConfiguration.Palette palette, SplittableRandom random) {
        if (material == Material.CHEST) {
            stock(block, palette, random);
        } else if (material == Material.SPAWNER) {
            raise(block, palette.spawners(), random);
        }
    }

    private boolean built(
            Block at,
            SkyGridConfiguration.Palette palette,
            SplittableRandom rare,
            int fromX,
            int toX,
            int fromZ,
            int toZ) {
        double roll = rare.nextDouble();
        double reached = 0;
        for (SkyGridConfiguration.Mini mini : palette.structures()) {
            reached += mini.chance();
            if (roll >= reached) {
                continue;
            }
            Optional<WreckTemplate> found = templates.load(mini.template());
            if (found.isEmpty()) {
                return false;
            }
            WreckTemplate template = found.get();
            int height = template.pieces().stream()
                            .mapToInt(WreckTemplate.Piece::y)
                            .max()
                            .orElse(0)
                    + 1;
            int spacing = config.layout().spacing();
            int minX = at.getX() - template.sizeX() / 2;
            int minZ = at.getZ() - template.sizeZ() / 2;
            boolean tooBig = template.sizeX() >= spacing || template.sizeZ() >= spacing || height >= spacing;
            if (tooBig && warned.add(mini.template())) {
                LOGGER.warning(() -> "modules/skygrid.conf structure '" + mini.template()
                        + "' is as wide, as long or as high as the gap between one block of the grid and the next,"
                        + " so it is never laid.");
            }
            if (tooBig
                    || minX < fromX
                    || minX + template.sizeX() - 1 > toX
                    || minZ < fromZ
                    || minZ + template.sizeZ() - 1 > toZ) {
                return false;
            }
            for (WreckTemplate.Piece piece : template.pieces()) {
                Block block = at.getWorld().getBlockAt(minX + piece.x(), at.getY() + piece.y(), minZ + piece.z());
                if (piece.marker() != null
                        || piece.data().getMaterial().isAir()
                        || !block.getType().isAir()) {
                    continue;
                }
                Material material = piece.data().getMaterial();
                block.setType(material, false);
                if (material != Material.SPAWNER) {
                    block.setBlockData(piece.data(), false);
                }
                dress(block, material, palette, rare);
            }
            return true;
        }
        return false;
    }

    private void paint(
            World world, SkyGridConfiguration.Palette palette, int cy, int fromX, int toX, int fromZ, int toZ) {
        org.bukkit.block.Biome biome = biome(palette.biome());
        if (biome == null) {
            return;
        }
        GridLayout layout = config.layout();
        for (int x = fromX & ~3; x <= toX; x += 4) {
            for (int z = fromZ & ~3; z <= toZ; z += 4) {
                for (int y = (cy - layout.below()) & ~3; y <= cy + layout.above(); y += 4) {
                    world.setBiome(x, y, z, biome);
                }
            }
        }
    }

    private org.bukkit.block.@org.jspecify.annotations.Nullable Biome biome(String written) {
        if (written.isBlank()) {
            return null;
        }
        NamespacedKey key = NamespacedKey.fromString(written);
        org.bukkit.block.Biome biome = key == null
                ? null
                : io.papermc.paper.registry.RegistryAccess.registryAccess()
                        .getRegistry(io.papermc.paper.registry.RegistryKey.BIOME)
                        .get(key);
        if (biome == null && warned.add("biome:" + written)) {
            LOGGER.warning(() -> "modules/skygrid.conf names the biome '" + written
                    + "', which the server does not know. The world's own is kept.");
        }
        return biome;
    }

    private Material pick(GridPalette blocks, SplittableRandom random) {
        for (int tries = 0; tries < 8; tries++) {
            Optional<Material> material = material(blocks.pick(random.nextDouble()));
            if (material.isPresent()) {
                return material.get();
            }
        }
        return Material.STONE;
    }

    private void stock(Block block, SkyGridConfiguration.Palette palette, SplittableRandom random) {
        if (!(block.getState() instanceof Chest chest)) {
            return;
        }
        Inventory inventory = chest.getSnapshotInventory();
        if (!palette.loot().isBlank()
                && loot.fill(inventory, palette.loot(), new java.util.Random(random.nextLong()), block.getLocation())) {
            chest.update(true, false);
            return;
        }
        if (!palette.loot().isBlank() && warned.add("loot:" + palette.loot())) {
            LOGGER.warning(() -> "modules/skygrid.conf names the loot table '" + palette.loot()
                    + "', which loot/ has not. The chest items are used.");
        }
        List<SkyGridConfiguration.Loot> items = config.chestItems();
        if (items.isEmpty()) {
            return;
        }
        for (int roll = 0; roll < config.chestRolls(); roll++) {
            SkyGridConfiguration.Loot loot = items.get(random.nextInt(items.size()));
            Material item = Material.matchMaterial(loot.item());
            if (item == null || !item.isItem()) {
                continue;
            }
            int amount = loot.min() + random.nextInt(loot.max() - loot.min() + 1);
            inventory.setItem(random.nextInt(inventory.getSize()), new ItemStack(item, amount));
        }
        chest.update(true, false);
    }

    private static void raise(Block block, List<String> creatures, SplittableRandom random) {
        if (creatures.isEmpty()) {
            return;
        }
        String name = creatures.get(random.nextInt(creatures.size()));
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(java.util.Locale.ROOT));
        EntityType type = key == null ? null : Registry.ENTITY_TYPE.get(key);
        BlockState state = block.getState();
        if (type == null || !(state instanceof CreatureSpawner spawner)) {
            LOGGER.warning(() -> "modules/skygrid.conf names the creature '" + name + "', which is none.");
            return;
        }
        spawner.setSpawnedType(type);
        spawner.update(true, false);
    }

    private static void setIfAir(Block block, Material material) {
        if (block.getType().isAir()) {
            block.setType(material, false);
        }
    }

    private Optional<Material> material(String name) {
        return known.computeIfAbsent(name, written -> {
            Material material = Material.matchMaterial(written);
            if (material == null || !material.isBlock()) {
                LOGGER.warning(() -> "modules/skygrid.conf names '" + written + "', which is no block.");
                return Optional.empty();
            }
            return Optional.of(material);
        });
    }

    private String dimensionOf(World world) {
        String key = world.getKey().asString();
        if (config.palettes().containsKey(key)) {
            return key;
        }
        return switch (world.getEnvironment()) {
            case NETHER -> SkyGridConfiguration.NETHER;
            case THE_END -> SkyGridConfiguration.END;
            default -> SkyGridConfiguration.OVERWORLD;
        };
    }
}
